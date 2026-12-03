package planningpet.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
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
import planningpet.app.model.Examples;
import planningpet.app.model.LoadResult;
import planningpet.app.model.TourState;
import planningpet.app.store.ErrorLog;
import planningpet.app.store.SqliteDataStore;
import planningpet.app.view.Tray;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.RoundField;
import planningpet.common.view.ShortNotes;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.home.view.MainScreen;
import planningpet.home.view.PetCard;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.pet.view.PetMood;
import planningpet.pet.view.PickDialog;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.view.AutoPlaceDialog;
import planningpet.schedule.view.ScheduleScreen;
import planningpet.schedule.view.TaskDialog;
import planningpet.schedule.view.TaskRows;
import planningpet.settings.view.SettingsScreen;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.shop.view.ShopPanel;

/** 앱 A와 B가 한 파일을 쓸 때의 둘러보기 끝내기(D-153, docs/porting/examples.md의 E-TOUR-10~22)와 다른 앱의 저장을 따라가기(D-157). B는 Main.start로 연 앱이고 창은 띄우지 않는다. */
class TourTwoAppsTest {
    private static final List<String> FIRST = List.of("메인 창 버림", "Cmd+Q", "트레이", "타이머", "고르기 창");
    @TempDir
    Path folder;
    private final Apps.Moving clock = new Apps.Moving("2026-11-16T10:00");
    private final List<String> calls = new ArrayList<>();
    private JComponent root;
    /** 짧은 글(D-147)이 놓이는 판. */
    private JRootPane pane;
    private PickDialog pick;
    private Runnable watch;
    private Tray tray;
    private AutoPlaceDialog plan;
    private Runnable signalled;
    private boolean input;
    private boolean asking;
    private boolean busy;
    /** 움직임 시계의 시각. */
    private long nanos;
    private boolean visible = true;
    private boolean trayOn = true;
    /** 최소화된 빈 창이 남아 있는가와 그것을 닫을 때의 일. */
    private boolean minimized;
    private Runnable minimizedClose;
    /** 세 단추 창이 떠 있는 동안 하는 일과 고르는 단추. */
    private Runnable whileAsked = () -> { };
    private int answer = -1;
    /** B가 TourState를 읽은 수. */
    private int reads;

    private final Main.Shell shell = (Main.Shell) Proxy.newProxyInstance(Main.Shell.class.getClassLoader(),
            new Class<?>[] {Main.Shell.class}, (proxy, method, args) -> switch (method.getName()) {
                case "main" -> {
                    root = (JComponent) args[0];
                    pane = new JRootPane();
                    ((ShortNotes) args[1]).on(pane);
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
                case "signal" -> {
                    signalled = (Runnable) args[0];
                    yield null;
                }
                case "timer" -> {
                    tray = (Tray) args[0];
                    yield call("타이머");
                }
                case "tray" -> call("트레이") == null && trayOn;
                case "closeMain" -> call("메인 창 버림");
                case "quitKey" -> call("Cmd+Q");
                case "front" -> call("앞으로");
                case "exit" -> call("끝내기");
                case "saveFailed" -> call((String) args[0]);
                case "input" -> input;
                case "asking" -> asking;
                case "busy" -> busy;
                case "closeAsks" -> {
                    asking = false;
                    yield call("물음 창 닫기");
                }
                case "visible" -> visible;
                case "minimized" -> minimized;
                case "onMinimizedClose" -> {
                    minimizedClose = (Runnable) args[0];
                    yield null;
                }
                case "hide" -> call("숨기기");
                case "alert" -> call("알리는 창");
                case "task" -> {
                    JComponent edit = ((TaskDialog) args[0]).content();
                    parts(edit, JSpinner.class).stream().filter(x -> x.getValue() instanceof Date).findFirst().orElseThrow()
                            .setValue(Date.from(d(17).atStartOfDay(ZoneId.systemDefault()).toInstant()));
                    parts(edit, JButton.class).stream().filter(b -> "저장".equals(b.getText())).findFirst().orElseThrow().doClick();
                    yield null;
                }
                case "autoPlace" -> {
                    plan = (AutoPlaceDialog) args[0];
                    yield call("결과 창");
                }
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

    private static <T> List<T> parts(Component c, Class<T> type) {
        List<T> out = new ArrayList<>(type.isInstance(c) ? List.of(type.cast(c)) : List.of());
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                out.addAll(parts(child, type));
            }
        }
        return out;
    }

    private JButton tourEnd() {
        return parts(root, JButton.class).stream().filter(b -> b.getText().equals("둘러보기 끝내기")).findFirst().orElseThrow();
    }

    /** 홈의 빠른 추가 칸. */
    private RoundField quick() {
        return parts(parts(root, MainScreen.class).get(0), RoundField.class).get(0);
    }

    @Test
    void E_TOUR_10_followsStartOver() throws Exception {
        touring();
        tick();
        assertEquals(List.of(), calls);
        new Other().tour.startOver();
        tick();
        assertEquals(FIRST, calls);
        tick();
        assertEquals(FIRST, calls);
    }

    @Test
    void E_TOUR_11_followsClearSamples() throws Exception {
        touring();
        Other a = new Other();
        new TaskController(a.data, a.app).clearSamples(q -> true);
        tick();
        assertEquals(List.of(List.of(), false), List.of(calls, tourEnd().getParent().isVisible()));
    }

    /** 입력 창이 떠 있으면 저장이나 닫기 뒤다. 저장한 일정은 남는다(S499, S526). */
    @Test
    void E_TOUR_12_waitsForInput() throws Exception {
        touring();
        input = true;
        new Other().tour.startOver();
        tick();
        quick().setText("통계 과제");
        quick().postActionEvent();
        tick();
        assertEquals(List.of(List.of(), List.of("통계 과제"), 1), List.of(calls, titles(), parts(root, MainScreen.class).size()));
        input = false;
        tick();
        assertEquals(FIRST, calls);
        assertEquals(List.of(List.of(), List.of("통계 과제")), List.of(file().getPets(), titles()));
    }

    /** 물음 창, 결과 창, 캐릭터 창은 닫고 바로 첫 화면이다(S525, S527~S530). */
    @Test
    void E_TOUR_13_closesAsks() throws Exception {
        touring();
        asking = true;
        new Other().tour.startOver();
        tick();
        assertEquals("물음 창 닫기", calls.remove(0));
        assertEquals(FIRST, calls);
    }

    /** 숨은 앱은 아무것도 보이지 않다가 열기에 첫 화면이다(S531). */
    @Test
    void E_TOUR_14_hidden() throws Exception {
        touring();
        visible = false;
        new Other().tour.startOver();
        tick();
        assertEquals(List.of("메인 창 버림", "Cmd+Q", "트레이", "타이머", "고르기 창 숨음"), calls);
        calls.clear();
        tray.menu().get("열기").run();
        assertEquals(List.of("앞으로"), calls);
    }

    @Test
    void E_TOUR_15_keepsTyped() throws Exception {
        touring();
        quick().setText("통계 과제");
        JComponent before = root;
        new Other().tour.startOver();
        tick();
        assertSame(before, root);
        pick.start.doClick();
        assertEquals(List.of("통계 과제", List.of()), List.of(quick().getText(), titles()));
    }

    /** 다른 앱이 예시만 지운 뒤 세 단추 창의 처음부터 시작하기는 아무것도 바꾸지 않는다(S536). */
    @Test
    void E_TOUR_16_startOverAfterClear() throws Exception {
        touring();
        whileAsked = () -> {
            Other a = new Other();
            new TaskController(a.data, a.app).clearSamples(q -> true);
            asking = true;
            watch.run();
            asking = false;
        };
        answer = 0;
        tourEnd().doClick();
        tick();
        assertEquals(List.of(List.of(), List.of("나비"), false),
                List.of(calls, file().getPets().stream().map(PetState::getName).toList(), tourEnd().getParent().isVisible()));
    }

    /** 예시만 지운 것은 떠 있는 창이 닫힌 뒤에 따라간다. */
    @Test
    void E_TOUR_17_clearWaitsForWindows() throws Exception {
        touring();
        Other a = new Other();
        new TaskController(a.data, a.app).clearSamples(q -> true);
        asking = true;
        tick();
        assertEquals(true, tourEnd().getParent().isVisible());
        asking = false;
        tick();
        assertEquals(List.of(List.of(), false), List.of(calls, tourEnd().getParent().isVisible()));
    }

    /** 입력 창을 연 사이 A가 강아지로 다시 시작했으면 새 펫의 앱 창이다. */
    @Test
    void E_TOUR_18_restartedWhileInput() throws Exception {
        touring();
        input = true;
        Other a = new Other();
        a.tour.startOver();
        tick();
        new PetController(a.data, a.app).choose(PetKind.DOG, "보리", true);
        input = false;
        tick();
        assertEquals(List.of("메인 창 버림", "Cmd+Q", "트레이", "메인 창", "앞으로", "타이머"), calls);
        assertEquals(true, tourEnd().getParent().isVisible());
    }

    /** 첫 화면 둘에서 A가 시작하면 B도 홈이다. 숨은 첫 화면이면 홈도 숨은 채다(S270). */
    @Test
    void E_TOUR_19_firstScreens() throws Exception {
        Main.start(counting(), folder, clock, shell, false);
        tick();
        assertEquals(List.of("고르기 창"), calls);
        AppData first = new AppData(clock);
        new PetController(first, new AppController(first, new SqliteDataStore(folder, clock), calls::add))
                .choose(PetKind.CAT, "", true);
        calls.clear();
        asking = true;
        tick();
        assertEquals(List.of(), calls);
        asking = false;
        input = true; // 저장 실패 창은 확인을 누를 때까지 남는다(S570).
        tick();
        assertEquals(List.of(), calls);
        input = false;
        tick();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "타이머"), calls);
        Other a = new Other();
        a.tour.startOver();
        visible = false;
        tick();
        new PetController(a.data, a.app).choose(PetKind.DOG, "", false);
        PickDialog closed = pick;
        calls.clear();
        tick();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머"), calls);
        closed.start.doClick();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머"), calls);
    }

    /** 둘러보던 앱과 첫 화면에서만 읽는다. 04:00이 지나도 시작한 날이 파일에서 없어질 때까지 읽는다(S577). */
    @Test
    void E_TOUR_20_reads() throws Exception {
        touring();
        tick();
        clock.now = LocalDateTime.parse("2026-11-17T04:00");
        tick();
        tick();
        assertEquals(3, reads);
        Other a = new Other();
        new TaskController(a.data, a.app).clearSamples(q -> true);
        tick();
        tick();
        assertEquals(4, reads);
        Main.start(counting(), folder, clock, shell, false);
        tick();
        assertEquals(4, reads);
    }

    /** 03:59에 끝낸 것을 04:00 뒤에도 따라간다. */
    @Test
    void E_TOUR_21_lastLook() throws Exception {
        touring();
        clock.now = LocalDateTime.parse("2026-11-17T03:59");
        tick();
        new Other().tour.startOver();
        clock.now = LocalDateTime.parse("2026-11-17T04:00");
        tick();
        assertEquals(FIRST, calls);
    }

    /** 첫 화면이 뜬 채 04:00이 지난 뒤 시작하면 누른 때의 앱 하루다. */
    @Test
    void E_TOUR_22_startAfterFour() throws Exception {
        touring();
        new Other().tour.startOver();
        tick();
        clock.now = LocalDateTime.parse("2026-11-17T04:00");
        pick.examples.doClick();
        LocalDate day = LocalDate.of(2026, 11, 17);
        AppData file = file();
        assertEquals(List.of(day, day, day, true), List.of(file.getTourDay(), file.getLastOpenDay(), file.getBook().getTasks().stream()
                .filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow().getDate(), tourEnd().getParent().isVisible()));
    }

    /** 예시를 지운 앱 A와 B. 오늘 할 일 titles가 있고 100P다. 둘러보지 않는다. */
    private Other two(String... titles) throws Exception {
        return with(Arrays.stream(titles).map(t -> task(t, d(16)).task()).toArray(Task[]::new));
    }

    private Other with(Task... tasks) throws Exception {
        AppData first = Apps.data("2026-11-16T10:00", tasks);
        first.setPoints(100);
        first.setLastOpenDay(d(16));
        new SqliteDataStore(folder, clock).save(first);
        Main.start(counting(), folder, clock, shell, false);
        calls.clear();
        return new Other();
    }

    /** B의 홈 막대의 남은 할 일, 펫 카드의 글, 나의 방의 보유 포인트. */
    private List<String> screens() {
        List<String> labels = parts(root, JLabel.class).stream().map(JLabel::getText).filter(Objects::nonNull).toList();
        return List.of(labels.stream().filter(t -> t.startsWith("남은 할 일 ")).findFirst().orElseThrow(),
                parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription(),
                labels.stream().filter(t -> t.contains("보유 포인트")).findFirst().orElseThrow());
    }

    /** 다른 앱이 끝내고 산 것, 고른 펫(S267), 입힌 장신구(S271)가 홈과 나의 방에 0.5초 뒤 보인다. 말은 수만 바뀌고 다 끝나면 바뀐다(S247). */
    @Test
    void T_LIVE_9_follows() throws Exception {
        Other a = two("가", "나");
        RewardController reward = new RewardController(a.data, a.app);
        reward.complete(a.data.getBook().getTasks().get(0));
        tick();
        assertEquals(List.of("남은 할 일 1건", "나비 Lv. 1, 경험치 10 / 50, 오늘 끝낸 일 1 / 2, 오늘 할 일 1개 남았어.",
                "<html>보유 포인트 <b>110P</b></html>"), screens());
        new ShopController(a.data, a.app).buy(ItemId.CUSHION);
        reward.complete(a.data.getBook().getTasks().get(1));
        tick();
        assertEquals(List.of("남은 할 일 0건", "나비 Lv. 1, 경험치 20 / 50, 오늘 끝낸 일 2 / 2, 오늘 할 일은 다 끝냈어!",
                "<html>보유 포인트 <b>70P</b></html>"), screens());
        a.app.change("데려오기", () -> a.data.addPet(new PetState(PetKind.DOG, "바둑이")));
        PetController pets = new PetController(a.data, a.app);
        pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        pets.applyWear(PetKind.DOG, Map.of(), Map.of(Slot.NECK, WearId.BASIC_NECKLACE), PetEvents.WearVia.APPLY_BUTTON);
        tick();
        assertTrue(screens().get(1).startsWith("바둑이 Lv. 1"));
        List<JButton> buttons = parts(root, JButton.class);
        assertTrue(buttons.stream().anyMatch(b -> "바둑이 꾸미기".equals(b.getText())));
        assertTrue(buttons.stream().anyMatch(b -> "목걸이: 기본 목걸이".equals(b.getToolTipText())));
        assertTrue(parts(root, JLabel.class).stream().anyMatch(l -> ("" + l.getText()).startsWith("<html>배치 아이템 <b>1 /")));
    }

    /** 입력 창, 막는 창, 누르는 동안과 메뉴가 떠 있는 동안에는 그대로이고 그 뒤에 보인다. */
    @Test
    void T_LIVE_10_waits() throws Exception {
        Other a = two("가", "나", "다");
        List<Consumer<Boolean>> blocks = List.of(on -> input = on, on -> asking = on, on -> busy = on);
        for (int i = 0; i < 3; i++) {
            blocks.get(i).accept(true);
            new RewardController(a.data, a.app).complete(a.data.getBook().getTasks().get(i));
            tick();
            assertEquals("남은 할 일 " + (3 - i) + "건", screens().get(0));
            blocks.get(i).accept(false);
            tick();
            assertEquals("남은 할 일 " + (2 - i) + "건", screens().get(0));
        }
    }

    /** 앱이 하나이거나 다른 앱이 저장하지 않으면 다시 그리지 않고 파일도 그대로다. 스스로 저장한 것도 다시 읽어 그리지 않는다. */
    @Test
    void T_LIVE_11_nothingAlone() throws Exception {
        two("가");
        quick().setText("우유");
        quick().postActionEvent();
        List<Component> rows = List.of(parts(root, TaskRows.class).get(0).getComponents());
        byte[] file = Files.readAllBytes(folder.resolve(SqliteDataStore.FILE));
        for (int i = 0; i < 5; i++) {
            tick();
        }
        assertEquals(rows, List.of(parts(root, TaskRows.class).get(0).getComponents()));
        assertArrayEquals(file, Files.readAllBytes(folder.resolve(SqliteDataStore.FILE)));
    }

    /** 쓰던 글, 고른 날은 그대로다. */
    @Test
    void T_LIVE_12_keepsTyped() throws Exception {
        Other a = two("가");
        MainScreen home = parts(root, MainScreen.class).get(0);
        home.showDay(d(18));
        quick().setText("우유 사");
        JTextField search = parts(parts(root, ShopPanel.class).get(0), JTextField.class).get(0);
        search.setText("쿠");
        new TaskController(a.data, a.app).add(task("나", d(18)).draft(), o -> true);
        tick();
        assertEquals(List.of("남은 할 일 1건", "우유 사", "쿠", d(18)), List.of(screens().get(0), quick().getText(), search.getText(), home.selectedDay()));
    }

    /** 두 앱이 번갈아 넣고 끝내도 잃는 것이 없다. */
    @Test
    void T_LIVE_13_losesNothing() throws Exception {
        Other a = two();
        for (int i = 0; i < 10; i++) {
            quick().setText("B" + i);
            quick().postActionEvent();
            new TaskController(a.data, a.app).add(task("A" + i, d(16)).draft(), o -> true);
            if (i % 2 == 0) {
                tick();
            }
            new RewardController(a.data, a.app).complete(a.data.getBook().getTasks().get(2 * i));
        }
        tick();
        assertEquals(List.of(20L, 10L, 200), List.of(titles().stream().distinct().count(),
                file().getBook().getTasks().stream().filter(Task::isDone).count(), file().getPoints()));
        assertEquals(List.of("남은 할 일 10건", "<html>보유 포인트 <b>200P</b></html>"), List.of(screens().get(0), screens().get(2)));
    }

    /** 다른 앱에서 레벨과 단계가 오른 것을 읽거나 저장하며 읽으면 반짝 눈도 단계 반짝임도 없다. */
    @Test
    void T_LIVE_15_noFaceForOtherLevel() throws Exception {
        Other a = two("가");
        a.app.change("레벨", () -> a.data.pet(PetKind.CAT).setExp(240)); // 레벨 4, 2단계
        tick();
        assertTrue(screens().get(1).startsWith("나비 Lv. 4"));
        assertNull(PetMood.face(PetKind.CAT, false));
        assertEquals(-1, PetMood.flash(PetKind.CAT));
        a.app.change("레벨", () -> a.data.pet(PetKind.CAT).setExp(750)); // 레벨 7, 3단계
        quick().setText("우유");
        quick().postActionEvent();
        assertTrue(screens().get(1).startsWith("나비 Lv. 7"));
        assertNull(PetMood.face(PetKind.CAT, false));
        assertEquals(-1, PetMood.flash(PetKind.CAT));
    }

    /** B의 홈 목록을 위에서부터. 줄은 체크의 이름이다. */
    private List<String> list() {
        return Arrays.stream(rows().getComponents()).map(c -> c instanceof JLabel l ? l.getText() : c instanceof JButton b ? b.getText()
                : parts(c, JCheckBox.class).get(0).getAccessibleContext().getAccessibleName()).toList();
    }

    private TaskRows rows() {
        return parts(root, TaskRows.class).get(0);
    }

    /** 다른 앱에서 끝낸 줄은 제자리에서 회색이 되고 1.5초 뒤 "끝낸 일"로 간다(S245). 홈이 보이지 않으면 머물지 않는다. */
    @Test
    void T_LIVE_16_lingers() throws Exception {
        Other a = two("가", "나", "다");
        RewardController reward = new RewardController(a.data, a.app);
        Press.use(new Motion(() -> nanos, true), c -> true);
        reward.complete(a.data.getBook().getTasks().get(0));
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄 취소: 가", "끝냄: 나", "끝냄: 다"), list());
        assertEquals("남은 할 일 2건", screens().get(0));
        SwingUtilities.invokeAndWait(rows()::settle);
        assertEquals(List.of("시각 없는 할 일", "끝냄: 나", "끝냄: 다", "끝낸 일 1개", "끝냄 취소: 가"), list());
        Press.use(new Motion(() -> nanos, true), c -> false);
        reward.complete(a.data.getBook().getTasks().get(1));
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄: 다", "끝낸 일 2개", "끝냄 취소: 가", "끝냄 취소: 나"), list());
    }

    /** 마우스가 목록 위에 있는 동안 줄의 자리는 그대로이고 회색과 시각과 수는 바뀐다. 나가면 줄이 바뀐다(S246). */
    @Test
    void T_LIVE_17_heldUnderMouse() throws Exception {
        Other a = two("가", "나", "다", "라");
        TaskController tasks = new TaskController(a.data, a.app);
        List<Task> all = List.copyOf(a.data.getBook().getTasks());
        Press.use(new Motion(() -> nanos, true), c -> true);
        rows().mouse = () -> new Point(5, 5);
        tasks.add(task("회의", d(16)).at("15:00").draft(), o -> true);
        new RewardController(a.data, a.app).complete(all.get(0));
        a.app.change("고침", () -> a.data.getBook().update(all.get(1), task("나", d(16)).at("09:00").draft(), EditScope.ONLY_THIS));
        a.app.change("고침", () -> a.data.getBook().update(all.get(2), task("다", d(17)).draft(), EditScope.ONLY_THIS));
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄 취소: 가", "끝냄: 나", "끝냄: 다", "끝냄: 라"), list());
        assertEquals("남은 할 일 3건", screens().get(0));
        assertTrue(parts(rows(), AbstractButton.class).stream().anyMatch(b -> "09:00~09:30".equals(b.getText())));
        SwingUtilities.invokeAndWait(rows()::settle);
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄 취소: 가", "끝냄: 나", "끝냄: 다", "끝냄: 라"), list());
        rows().mouse = () -> null;
        tick();
        assertEquals(List.of("끝냄: 나", "끝냄: 회의", "시각 없는 할 일", "끝냄: 라", "끝낸 일 1개", "끝냄 취소: 가"), list());
    }

    /** 마우스를 목록 위에 둔 채 10초 움직이지 않으면 줄이 바뀌고, 그 뒤에는 바로 바뀐다. 다시 움직이면 다시 붙잡는다(S282). */
    @Test
    void T_LIVE_20_idleTenSeconds() throws Exception {
        Other a = two("가");
        TaskController tasks = new TaskController(a.data, a.app);
        Press.use(new Motion(() -> nanos, true), c -> true);
        rows().mouse = () -> new Point(5, 5);
        tick();
        tasks.add(task("나", d(16)).draft(), o -> true);
        nanos = 9_900_000_000L;
        tick();
        rows().mouse = () -> new Point(6, 5);
        tick();
        nanos = 19_800_000_000L;
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄: 가"), list());
        nanos = 19_900_000_000L;
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄: 가", "끝냄: 나"), list());
        tasks.add(task("다", d(16)).draft(), o -> true);
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄: 가", "끝냄: 나", "끝냄: 다"), list());
        rows().mouse = () -> new Point(7, 5);
        tasks.add(task("라", d(16)).draft(), o -> true);
        tick();
        assertEquals(4, list().size());
    }

    /** 마우스가 목록 위일 때 다른 앱이 지운 줄은 흐린 채 제자리이고, 체크하면 지워진 채이고 짧은 글이다(S259). 읽기 전에 체크해도 같다. */
    @Test
    void T_LIVE_21_deletedRow() throws Exception {
        Other a = two("가", "나", "다");
        TaskController tasks = new TaskController(a.data, a.app);
        rows().mouse = () -> new Point(5, 5);
        List<String> before = List.of("시각 없는 할 일", "끝냄: 가", "끝냄: 나", "끝냄: 다");
        assertEquals(255, alpha(2));
        tasks.delete(a.data.getBook().getTasks().get(1), DeleteScope.ONLY_THIS);
        tick();
        assertEquals(before, list());
        assertTrue(alpha(2) < 255);
        assertEquals(255, alpha(3));
        check(2);
        assertEquals(before, list());
        assertEquals(List.of("다른 창에서 지운 할 일이에요"), notes());
        tasks.delete(a.data.getBook().getTasks().get(1), DeleteScope.ONLY_THIS); // "다"
        check(3);
        assertEquals(before, list());
        assertTrue(alpha(3) < 255);
        assertEquals(100, file().getPoints());
        rows().mouse = () -> null;
        tick();
        assertEquals(1, titles().size());
    }

    /** T-LIVE-120: 감춘 줄이 있는 채 이 앱이 마지막 줄을 끝내거나 다른 날로 옮기면 감춘 줄이 바로 보인다. 빈 글은 보이지 않는다. */
    @Test
    void T_LIVE_120_hiddenRowOfEmptyList() throws Exception {
        List<String> shown = new ArrayList<>();
        for (String filter : List.of("미완료", "마감 임박", "전체")) {
            Files.deleteIfExists(folder.resolve(SqliteDataStore.FILE));
            boolean due = filter.equals("마감 임박");
            Other a = with(due ? task("가", d(16)).period(d(16), d(17)).task() : task("가", d(16)).at("15:00").task());
            SwingUtilities.invokeAndWait(() -> parts(root, JToggleButton.class).stream().filter(b -> b.getText().startsWith(filter))
                    .findFirst().orElseThrow().doClick());
            rows().mouse = () -> new Point(5, 5);
            new TaskController(a.data, a.app).add(due ? task("나", d(16)).period(d(16), d(18)).draft()
                    : task("나", d(16)).at("16:00").draft(), o -> true);
            tick();
            assertEquals(List.of("끝냄: 가"), list());
            if (filter.equals("전체")) {
                SwingUtilities.invokeAndWait(() -> parts(rows(), AbstractButton.class).stream()
                        .filter(b -> "수정".equals(b.getToolTipText())).findFirst().orElseThrow().doClick());
                assertEquals(d(17), file().getBook().getTasks().get(0).getDate());
            } else {
                check(0);
                SwingUtilities.invokeAndWait(rows()::settle);
            }
            shown.add(filter + " " + list());
        }
        assertEquals(List.of("미완료 [끝냄: 나]", "마감 임박 [끝냄: 나]", "전체 [끝냄: 나]"), shown);
    }

    /** T-LIVE-121: 다른 날의 목록을 붙잡은 동안에도 이 앱이 끝낸 기간 할 일은 바로 빠진다(D-66). */
    @Test
    void T_LIVE_121_periodLeavesOtherDay() throws Exception {
        Other a = with(task("가", d(16)).period(d(16), d(20)).task(), task("나", d(18)).task());
        SwingUtilities.invokeAndWait(() -> parts(root, MainScreen.class).get(0).showDay(d(18)));
        rows().mouse = () -> new Point(5, 5);
        new TaskController(a.data, a.app).add(task("새", d(18)).draft(), o -> true);
        tick();
        assertEquals(List.of("시각 없는 할 일", "끝냄: 나", "기간 안에 할 일", "끝냄: 가"), list());
        check(3);
        assertEquals(List.of("시각 없는 할 일", "끝냄: 나"), list());
    }

    /** T-LIVE-122: "마감 임박"에서 다른 앱이 마감을 늦춘 붙잡은 줄도 시각을 정할 수 있다(D-140). */
    @Test
    void T_LIVE_122_timeOfLaterDue() throws Exception {
        Other a = with(task("나", d(14)).period(d(14), d(17)).task());
        SwingUtilities.invokeAndWait(() -> parts(root, JToggleButton.class).stream().filter(b -> b.getText().startsWith("마감 임박"))
                .findFirst().orElseThrow().doClick());
        rows().mouse = () -> new Point(5, 5);
        a.app.change("고침", () -> a.data.getBook().update(a.data.getBook().getTasks().get(0),
                task("나", d(14)).period(d(14), d(30)).draft(), EditScope.ONLY_THIS));
        tick();
        assertEquals(List.of("끝냄: 나"), list());
        AbstractButton time = parts(rows(), AbstractButton.class).stream().filter(b -> "시각 정하기".equals(b.getText())).findFirst()
                .orElseThrow();
        assertTrue(time.isEnabled(), time.getToolTipText());
    }

    private void check(int i) throws Exception {
        SwingUtilities.invokeAndWait(() -> parts(rows().getComponent(i), JCheckBox.class).get(0).doClick());
    }

    /** B의 홈 목록 i째 줄을 그렸을 때 가장 진한 점의 불투명한 정도. */
    private int alpha(int i) {
        JComponent row = (JComponent) rows().getComponent(i);
        Snap.layOut(row, 480, 39);
        return Arrays.stream(Snap.pixels(Snap.paint(row))).map(p -> p >>> 24).max().orElseThrow();
    }

    /** 보이는 짧은 글. */
    private List<String> notes() {
        return parts(pane.getLayeredPane(), JLabel.class).stream().map(JLabel::getText).toList();
    }

    /** 앱 A가 빈 폴더에서 바로 시작했다. */
    private void otherStarts(PetKind kind) {
        AppData data = new AppData(clock);
        assertTrue(new PetController(data, new AppController(data, new SqliteDataStore(folder, clock), calls::add))
                .choose(kind, "", false).changed());
    }

    /** 다른 앱이 먼저 시작했으면 홈에 짧은 글이 있다. 1초 안에 B가 눌렀어도 같다(S270). */
    @Test
    void E_TOUR_23_joinedNote() throws Exception {
        Main.start(counting(), folder, clock, shell, false);
        pick.dog.doClick();
        otherStarts(PetKind.CAT);
        tick();
        assertEquals(List.of("다른 창에서 고양이로 시작했어요"), notes());
        Other a = new Other();
        a.store.change(a.data, () -> {
            a.data.clearPets();
            a.data.setActiveKind(null);
        });
        Main.start(counting(), folder, clock, shell, false);
        Other c = new Other();
        new PetController(c.data, c.app).choose(PetKind.DOG, "", false);
        pick.start.doClick();
        assertEquals(List.of("다른 창에서 강아지로 시작했어요"), notes());
        assertEquals(List.of("바둑이"), file().getPets().stream().map(PetState::getName).toList());
    }

    /** 스스로 시작했으면 글이 없고, 입력 창을 연 사이 다른 앱이 또 시작했으면 있다. */
    @Test
    void E_TOUR_24_noteOnlyWhenJoined() throws Exception {
        touring();
        assertEquals(List.of(), notes());
        input = true;
        Other a = new Other();
        a.tour.startOver();
        tick();
        new PetController(a.data, a.app).choose(PetKind.DOG, "", true);
        input = false;
        tick();
        assertEquals(List.of("다른 창에서 강아지로 시작했어요"), notes());
    }

    /** 처음부터 시작하기를 누른 앱의 빠른 추가 칸의 글도 남는다(S566). */
    @Test
    void E_TOUR_25_keepsTypedOfPresser() throws Exception {
        touring();
        quick().setText("우유 사기");
        answer = 0;
        tourEnd().doClick();
        tick();
        assertEquals(FIRST, calls);
        pick.dog.doClick();
        pick.start.doClick();
        assertEquals(List.of("우유 사기", List.of()), List.of(quick().getText(), titles()));
    }

    /** 남은 예시를 휴지통으로 지운 뒤에도 그날은 따라간다(S568). 켤 때부터 둘러보지 않은 앱은 읽지 않는다. */
    @Test
    void E_TOUR_26_followsAfterTrash() throws Exception {
        touring();
        Other asked = new Other();
        trashSamples();
        quick().setText("빵 사기");
        quick().postActionEvent();
        assertEquals(false, tourEnd().getParent().isVisible());
        assertEquals(true, asked.tour.startOver());
        tick();
        assertEquals(List.of(FIRST, List.of("빵 사기")), List.of(calls, titles()));
    }

    /** 남은 예시를 지운 앱도 04:00 뒤까지 읽는다(S577). 그 파일을 켠 앱은 읽지 않는다. */
    @Test
    void E_TOUR_27_readsAfterTrash() throws Exception {
        touring();
        trashSamples();
        quick().setText("빵 사기");
        quick().postActionEvent();
        tick();
        assertEquals(1, reads);
        clock.now = LocalDateTime.parse("2026-11-17T04:00");
        tick();
        tick();
        assertEquals(3, reads);
        clock.now = LocalDateTime.parse("2026-11-16T10:00");
        Main.start(counting(), folder, clock, shell, false);
        tick();
        assertEquals(3, reads);
    }

    /** 수정 창에서 연 물음은 수정 창과 함께 그대로 있다(S571). */
    @Test
    void E_TOUR_29_askOverInput() throws Exception {
        touring();
        input = true;
        asking = true;
        new Other().tour.startOver();
        tick();
        tick();
        assertEquals(List.of(List.of(), true), List.of(calls, asking));
        asking = false; // 취소를 눌러 수정 창으로 돌아갔다.
        tick();
        assertEquals(List.of(), calls);
        input = false;
        tick();
        assertEquals(FIRST, calls);
    }

    /** 다른 앱이 처음부터 시작한 뒤의 열기는 연속 접속을 남기지 않는다. 첫말은 처음 켠 때와 같다(N-3, S505). */
    @Test
    void E_TOUR_31_windowShownOverNoPet() throws Exception {
        touring();
        new Other().tour.startOver();
        clock.now = LocalDateTime.parse("2026-11-17T10:00");
        tray.menu().get("열기").run();
        assertEquals(List.of(Optional.empty(), 0), List.of(Optional.ofNullable(file().getLastOpenDay()), file().getStreak()));
        tick();
        assertEquals(List.of("앞으로", FIRST), List.of(calls.remove(0), calls));
        pick.start.doClick();
        assertEquals(true, parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription()
                .endsWith(", 처음 만났네! 나는 나비야. 수업부터 넣어 볼까?"));
    }

    /** 저장된 뒤 앱 창을 버리는 다음 사건 앞의 그리기, 열기, 신호, 마우스 움직임(N-4). */
    @Test
    void E_TOUR_33_eventsBeforeLeave() throws Exception {
        touring();
        answer = 0;
        Snap.layOut(root, 1200, 800); // 배치해야 펫 카드가 그려진다.
        SwingUtilities.invokeAndWait(() -> {
            tourEnd().doClick();
            Snap.paint(root);
            tray.menu().get("열기").run();
            signalled.run();
            PetCard card = parts(root, PetCard.class).get(0);
            assertTrue(card.getWidth() > 0);
            for (int x = 0; x < card.getWidth(); x += 10) {
                card.dispatchEvent(new MouseEvent(card, MouseEvent.MOUSE_MOVED, 0, 0, x, 60, 0, false));
            }
        });
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of("앞으로", FIRST), List.of(calls.remove(0), calls));
    }

    /** 앱 A가 남은 예시를 모두 휴지통으로 지웠다. */
    private void trashSamples() {
        Other a = new Other();
        Examples.samples(a.data).forEach(t -> a.app.change("삭제", () -> a.data.getBook().delete(t, DeleteScope.ONLY_THIS)));
    }

    /** 04:00을 넘긴 세 단추 창에서 처음부터 시작해도 1초 안에 따라간다(S577). */
    @Test
    void E_TOUR_34_startOverAfterFour() throws Exception {
        touring();
        clock.now = LocalDateTime.parse("2026-11-17T03:50");
        Other asked = new Other();
        tick();
        clock.now = LocalDateTime.parse("2026-11-17T04:05");
        tick();
        tick();
        assertTrue(asked.tour.startOver());
        tick();
        assertEquals(FIRST, calls);
    }

    /** 설정의 오류 창은 저장 실패 창과 같은 길로 띄운다(S579). */
    @Test
    void E_TOUR_36_settingsAlert() {
        touring();
        parts(root, SettingsScreen.class).get(0).alerting.accept(() -> { });
        assertEquals(List.of("알리는 창"), calls);
    }

    /** 최소화된 채 남은 창을 닫으면 앱 창의 닫기처럼 트레이에 숨는다(S580). 트레이가 없으면 끝난다. */
    @Test
    void E_TOUR_37_closeMinimized() throws Exception {
        for (boolean on : new boolean[] {true, false}) {
            trayOn = on;
            visible = true;
            touring();
            visible = false;
            new Other().tour.startOver();
            tick();
            calls.clear();
            minimizedClose.run();
            minimizedClose.run();
            assertEquals(on ? List.of("숨기기", "숨기기") : List.of("끝내기", "끝내기"), calls);
            assertEquals(on, file().isTrayNoticeShown());
            calls.clear();
            tray.menu().get("열기").run();
            assertEquals(List.of("앞으로"), calls);
            Files.delete(folder.resolve(SqliteDataStore.FILE));
        }
    }

    /** 트레이가 없어도 최소화된 앱은 다른 앱이 시작할 때 앞으로 나오지 않는다(S581). */
    @Test
    void E_TOUR_38_minimizedWithoutTray() throws Exception {
        trayOn = false;
        touring();
        visible = false;
        minimized = true;
        Other a = new Other();
        a.tour.startOver();
        tick();
        assertEquals("고르기 창 숨음", calls.get(calls.size() - 1));
        new PetController(a.data, a.app).choose(PetKind.DOG, "", false);
        calls.clear();
        tick();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머"), calls);
    }

    /** 다른 앱이 처음부터 시작했으면 "둘러보기 끝내기"를 눌러도 묻지 않고 첫 화면이다(06 31번). */
    @Test
    void E_TOUR_39_endAfterStartOver() throws Exception {
        touring();
        whileAsked = () -> call("물음");
        new Other().tour.startOver();
        tourEnd().doClick();
        tick();
        assertEquals(FIRST, calls);
    }

    /** 펫의 고민(D-122)이 끝나기 전에 첫 화면이 되었으면 자동 배치 결과 창을 띄우지 않는다. */
    @Test
    void E_TOUR_41_noResultOverFirstScreen() throws Exception {
        touring();
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        new Other().tour.startOver();
        tick();
        schedule.openAutoPlace.accept(schedule.weekStart());
        assertEquals(FIRST, calls);
    }

    /** 첫 화면 둘에서 다른 앱이 시작했으면 이 앱의 펫은 처음 만난 말이 아니라 평소의 말을 한다(S594). */
    @Test
    void E_TOUR_42_usualLineWhenJoined() throws Exception {
        for (boolean examples : new boolean[] {false, true}) {
            Main.start(counting(), folder, clock, shell, false);
            AppData first = new AppData(clock);
            AppController a = new AppController(first, new SqliteDataStore(folder, clock), calls::add);
            new PetController(first, a).choose(PetKind.CAT, "", examples);
            a.onWindowShown();
            tick();
            String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
            assertTrue(card.endsWith(examples ? ", 오늘 할 일 3개 남았어." : ", 오늘은 할 일이 없어."), card);
            Files.delete(folder.resolve(SqliteDataStore.FILE));
        }
    }

    /** 자동 배치 결과 창이 떠 있는 동안 다른 앱이 처음부터 시작했어도 적용은 예외 없이 저장하고 첫 화면이다(T-TOUR-7). */
    @Test
    void E_TOUR_48_applyAfterStartOver() throws Exception {
        touring();
        Other a = new Other();
        assertTrue(new TaskController(a.data, a.app).add(task("빵 사기", d(24)).draft(), o -> true).done());
        quick().setText("통계 과제"); // B가 "빵 사기"를 읽는다.
        quick().postActionEvent();
        parts(root, ScheduleScreen.class).get(0).openAutoPlace.accept(d(23));
        a.app.refresh();
        assertTrue(a.tour.startOver());
        parts(plan.content(), JButton.class).stream().filter(b -> b.getText().equals("적용")).findFirst().orElseThrow().doClick();
        tick();
        assertEquals("결과 창", calls.remove(0));
        assertEquals(FIRST, calls);
        assertTrue(file().getBook().getTasks().stream().filter(t -> t.getTitle().equals("빵 사기")).findFirst().orElseThrow().timed());
    }

    /** 먼저 시작한 앱의 첫 말이 아직 저장되지 않았어도 B는 평소의 말을 한다(S594). A의 첫 말은 그대로다. */
    @Test
    void E_TOUR_49_usualLineBeforeFirstLine() throws Exception {
        for (String way : List.of("읽음", "누름", "열기", "또 시작")) {
            Main.start(counting(), folder, clock, shell, false);
            visible = !way.equals("열기");
            if (way.equals("또 시작")) {
                pick.examples.doClick();
                input = true;
                new Other().tour.startOver();
                tick();
            }
            AppData first = way.equals("또 시작") ? new Other().data : new AppData(clock);
            AppController a = new AppController(first, new SqliteDataStore(folder, clock), calls::add);
            new PetController(first, a).choose(PetKind.CAT, "", false);
            input = false;
            if (way.equals("누름")) {
                pick.start.doClick();
            } else {
                tick();
            }
            if (way.equals("열기")) {
                tray.menu().get("열기").run();
            }
            String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
            assertTrue(card.endsWith(", 오늘은 할 일이 없어."), way + " " + card);
            a.onWindowShown();
            assertEquals("처음 만났네! 나는 나비야. 수업부터 넣어 볼까?", a.getBubble().getLine());
            assertEquals(List.of(clock.now.toLocalDate(), 1), List.of(file().getLastOpenDay(), file().getStreak()));
            Files.delete(folder.resolve(SqliteDataStore.FILE));
        }
    }
}
