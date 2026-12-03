package planningpet.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.TourController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.TourState;
import planningpet.app.store.ErrorLog;
import planningpet.app.store.SqliteDataStore;
import planningpet.app.view.Tray;
import planningpet.common.view.Press;
import planningpet.common.view.RoundField;
import planningpet.common.view.Theme;
import planningpet.home.view.MainScreen;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.view.PetMood;
import planningpet.pet.view.PickDialog;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Task;

/** 앱 A와 B가 한 파일을 쓸 때의 둘러보기 끝내기(D-153, docs/porting/examples.md의 E-TOUR-10~22). B는 Main.start로 연 앱이고 창은 띄우지 않는다. */
class TourTwoAppsTest {
    private static final List<String> FIRST = List.of("메인 창 버림", "Cmd+Q", "트레이", "타이머", "고르기 창");
    @TempDir
    Path folder;
    private final Apps.Moving clock = new Apps.Moving("2026-11-16T10:00");
    private final List<String> calls = new ArrayList<>();
    private JComponent root;
    private PickDialog pick;
    private Runnable watch;
    private Tray tray;
    private boolean input;
    private boolean asking;
    private boolean visible = true;
    /** 세 단추 창이 떠 있는 동안 하는 일과 고르는 단추. */
    private Runnable whileAsked = () -> { };
    private int answer = -1;
    /** B가 TourState를 읽은 수. */
    private int reads;

    private final Main.Shell shell = (Main.Shell) Proxy.newProxyInstance(Main.Shell.class.getClassLoader(),
            new Class<?>[] {Main.Shell.class}, (proxy, method, args) -> switch (method.getName()) {
                case "main" -> {
                    root = (JComponent) args[0];
                    yield call("메인 창");
                }
                case "pick" -> {
                    pick = (PickDialog) args[0];
                    visible = (boolean) args[1];
                    yield call("고르기 창" + (visible ? "" : " 숨음"));
                }
                case "watch" -> {
                    watch = (Runnable) args[0];
                    yield null;
                }
                case "timer" -> {
                    tray = (Tray) args[0];
                    yield call("타이머");
                }
                case "tray" -> call("트레이") == null;
                case "closeMain" -> call("메인 창 버림");
                case "quitKey" -> call("Cmd+Q");
                case "front" -> call("앞으로");
                case "exit" -> call("끝내기");
                case "saveFailed" -> call((String) args[0]);
                case "input" -> input;
                case "asking" -> asking;
                case "closeAsks" -> {
                    asking = false;
                    yield call("물음 창 닫기");
                }
                case "visible" -> visible;
                case "endTour" -> {
                    whileAsked.run();
                    yield answer;
                }
                default -> null;
            });

    private Object call(String what) {
        calls.add(what);
        return null;
    }

    @BeforeEach
    void install() {
        Theme.install();
    }

    @AfterEach
    void undoInstall() {
        for (Object key : List.copyOf(UIManager.getLookAndFeelDefaults().keySet())) {
            UIManager.put(key, null);
        }
        UIManager.put("swing.boldMetal", null);
        Press.use(null);
        PetMood.use(null);
        assertFalse(Files.exists(folder.resolve(ErrorLog.FILE)));
    }

    /** 파일을 읽는 수를 세는 B의 저장소. */
    private DataStore counting() {
        SqliteDataStore to = new SqliteDataStore(folder, clock);
        return new DataStore() {
            public LoadResult load() { return to.load(); }
            public boolean refresh(AppData d) { return to.refresh(d); }
            public boolean refreshNow(AppData d) { return to.refreshNow(d); }
            public void change(AppData d, Runnable edit) throws IOException { to.change(d, edit); }
            public void save(AppData d) throws IOException { to.save(d); }
            public TourState tour() {
                reads++;
                return to.tour();
            }
        };
    }

    /** 앱 A. 파일에서 방금 읽었다. */
    private final class Other {
        final SqliteDataStore store = new SqliteDataStore(folder, clock);
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, text -> calls.add(text));
        final TourController tour = new TourController(data, app);
    }

    /** B가 이름을 비운 채 예시로 둘러보기를 시작했다. */
    private void touring() {
        Main.start(counting(), folder, clock, shell, false);
        pick.examples.doClick();
        calls.clear();
        reads = 0;
    }

    /** 0.5초가 한 번 지남. 뒤로 넘긴 일까지 한다. */
    private void tick() throws Exception {
        SwingUtilities.invokeAndWait(watch);
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> { });
    }

    private AppData file() {
        return new SqliteDataStore(folder, clock).load().data();
    }

    private List<String> titles() {
        return file().getBook().getTasks().stream().map(Task::getTitle).toList();
    }
}
