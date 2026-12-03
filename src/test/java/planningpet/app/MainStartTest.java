package planningpet.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.MouseEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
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
import planningpet.app.model.LoadResult.Reason;
import planningpet.app.model.RunEvents;
import planningpet.app.store.ErrorLog;
import planningpet.app.store.SqliteDataStore;
import planningpet.app.view.Tray;
import planningpet.app.view.Trays;
import planningpet.common.view.Card;
import planningpet.common.view.Input;
import planningpet.common.view.Motion;
import planningpet.common.view.PaneText;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.RoundField;
import planningpet.common.view.ShortNotes;
import planningpet.common.view.Snap;
import planningpet.common.view.StatCard;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.home.view.MainScreen;
import planningpet.home.view.PetCard;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.view.AdoptDialog;
import planningpet.pet.view.CharacterDialog;
import planningpet.pet.view.PetMood;
import planningpet.pet.view.PetScreen;
import planningpet.pet.view.PickDialog;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.view.AutoPlaceDialog;
import planningpet.schedule.view.ScheduleScreen;
import planningpet.schedule.view.TaskDialog;
import planningpet.schedule.view.TaskRows;
import planningpet.schedule.view.TimeEditor;
import planningpet.schedule.view.TimetablePanel;
import planningpet.settings.view.SettingsScreen;
import planningpet.shop.view.ShopPanel;
import planningpet.stats.model.Rate;
import planningpet.stats.view.StatsScreen;
import planningpet.usage.BrokenUsageLog;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Usage;
import planningpet.usage.store.FileUsageLog;
import planningpet.usage.store.RunInfo;

/** Main.start의 갈래. 번호는 docs/porting/main.md 2절. 지금은 11-16(월) 10:00이고, 창은 띄우지 않고 부른 차례만 적는다. */
class MainStartTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final Clock CLOCK = Clock.fixed(LocalDateTime.of(2026, 11, 16, 10, 0).atZone(ZONE).toInstant(), ZONE);
    @TempDir
    Path folder;
    private final List<String> calls = new ArrayList<>();
    private JComponent root;
    private PickDialog pick;
    private Runnable closed;
    /** 메인 창이 넣은 신호 뒤의 일. */
    private Runnable signalled;
    /** 타이머를 켠 트레이. */
    private Tray tray;
    /** 트레이를 달았는지(shell.tray가 돌려줄 값). */
    private boolean trayOn;
    private boolean asking;
    private boolean pickBlocks;
    /** 메인 창의 닫기 버튼과 Cmd+Q에 이은 일. */
    private Runnable closing;
    private Runnable quitKey;
    /** 띄우라고 받은 캐릭터 창. */
    private CharacterDialog character;
    /** 캐릭터 창이 떠 있는 동안 다른 앱의 저장을 보는가와 누르고 있는가. */
    private String watching;
    private boolean busy;
    /** 띄우라고 받은 일정 입력 창. */
    private TaskDialog task;
    /** 띄우라고 받은 시각 고치기 창. */
    private TimeEditor time;
    /** 띄우라고 받은 자동 배치 결과 창. */
    private AutoPlaceDialog autoPlace;
    /** 자동 배치 결과 창이 떠 있는 동안 하는 일. */
    private Runnable inPlan = () -> { };
    /** 삭제 확인 창에서 고른 단추의 번호. -1은 닫기다. */
    private int answer = -1;
    /** 입력 창이나 시각 고치기 창이 떠 있는 동안 하는 일. */
    private Consumer<JComponent> inWindow = w -> { };
    /** 누르는 중인지 물은 횟수. */
    private int busyAsked;
    /** 잠금을 기다리지 않고 읽을 때 다른 실행이 바꾸어 둔 것. */
    private Runnable other = () -> { };
    /** 삭제 확인 창이 떠 있는 동안 하는 일. */
    private Consumer<JOptionPane> whileAsked = pane -> { };
    /** 예시 지우기 확인 창의 답. 거짓은 취소다. */
    private boolean clearSamples;
    /** 이 검사가 화면의 오류를 일부러 내는지. */
    private boolean broken;
    private ShortNotes notes;
    /** 짧은 글의 시간을 멈추고 띄운 창. */
    private final List<String> stopped = new ArrayList<>();

    private void window(String name) {
        calls.add(name);
        if (notes.held()) {
            stopped.add(name);
        }
    }

    private final Main.Shell shell = new Main.Shell() {
        public void unchecked(IOException e, Path f) { calls.add("확인 못함 창 " + e.getMessage() + " " + f.getFileName()); }

        public RunEvents.Environment environment() { return new RunEvents.Environment("14.5", "aarch64", "21.0.9", "ko", 1440, 900, 200, true, 812L); }

        public void unreadable(Reason r, Path f) { calls.add("못 읽음 창 " + r + " " + f); }

        public void pick(PickDialog p, boolean shown, Runnable c) {
            pick = p;
            closed = c;
            calls.add("고르기 창");
            if (pickBlocks) {
                // 막는 창처럼 사건을 돌리며 기다린다. 넣는 때까지 쌓인 일이 먼저 돈 뒤 끝난다.
                SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
                SwingUtilities.invokeLater(loop::exit);
                loop.enter();
                calls.add("고르기 끝");
            }
        }

        public void main(JComponent r, ShortNotes n, Runnable c) {
            root = r;
            notes = n;
            closing = c;
            calls.add("메인 창");
        }

        public void closeMain() { calls.add("메인 창 버림"); }

        public void hide() { calls.add("숨기기"); }

        public void quitKey(Runnable quit) {
            quitKey = quit;
            calls.add("Cmd+Q");
        }

        public boolean tray(Tray tray) {
            calls.add("트레이");
            return trayOn;
        }

        public void timer(Tray t) {
            tray = t;
            calls.add("타이머");
        }

        public void watch(Runnable tick) { }

        public boolean input() { return false; }

        public boolean asking() { return asking; }

        public boolean busy() {
            busyAsked++;
            return busy;
        }

        public void closeAsks() { }

        public boolean visible() { return true; }

        public boolean active() { return true; }

        public boolean minimized() { return false; }

        public void onMinimizedClose(Runnable closing) { }

        public void alert(Runnable dialog) { }

        public void character(CharacterDialog c, boolean dress) {
            character = c;
            watching = c.watching() + " " + c.busy.getAsBoolean();
            window("캐릭터 창 " + dress);
        }

        public void adopt(AdoptDialog d, JOptionPane pane) {
            window("데려오기 창 " + parts(pane, JLabel.class).get(0).getText());
        }

        public void task(TaskDialog t) {
            task = t;
            window("입력 창");
            inWindow.accept(t.content());
        }

        public int confirmDelete(JOptionPane pane) {
            window("삭제 확인 " + pane.getMessage());
            whileAsked.accept(pane);
            return answer;
        }

        public int confirmSamples(String question) {
            window("예시 확인 " + question);
            return clearSamples ? 0 : 1;
        }

        public int endTour(String question, String keep) {
            calls.add("끝내기 물음 " + question + " / " + keep);
            return answer;
        }

        public void time(TimeEditor t, Component anchor) {
            time = t;
            window("시각 창");
            inWindow.accept(t.content());
        }

        public void autoPlace(AutoPlaceDialog a) {
            autoPlace = a;
            window("결과 창");
            inPlan.run();
        }

        public void saveFailed(String text) { calls.add(text); }

        public void exit(int code) { calls.add("끝내기 " + code); }

        public void signal(Runnable shown) { signalled = shown; }

        public void front() { calls.add("앞으로"); }
    };

    /** Main.main처럼 부품을 만들기 전에 Theme를 건다. 검사마다 되돌린다. */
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
        Press.use(null); // Main이 넘긴 앱의 Motion을 다음 검사에 남기지 않는다
        PetMood.use(null); // 펫 표정의 상황(D-127)도 남기지 않는다
        assertEquals(broken, Files.exists(folder.resolve(ErrorLog.FILE)), "화면이 낸 오류의 기록(D-128)");
    }

    /** 고양이 "나비", lastOpenDay 11-15, 연속 5일, 일정 tasks. */
    private static AppData saved(Task... tasks) {
        AppData d = new AppData(CLOCK, List.of(tasks), List.of());
        d.addPet(new PetState(PetKind.CAT, "나비"));
        d.setActiveKind(PetKind.CAT);
        d.setLastOpenDay(LocalDate.of(2026, 11, 15));
        d.setStreak(5);
        return d;
    }

    /** 폴더의 SqliteDataStore로 연다. */
    private void run() {
        Main.start(new SqliteDataStore(folder, CLOCK), folder, CLOCK, shell, false);
    }

    private long files() throws IOException {
        try (var list = Files.list(folder)) {
            return list.count();
        }
    }

    /** 카드 밖 패널(Theme.clear가 투명하게 하는 것). */
    private static List<JPanel> panels(Container c, List<JPanel> into) {
        if (c instanceof JPanel p && !(p instanceof Card)) {
            into.add(p);
        }
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                panels(k, into);
            }
        }
        return into;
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

    private static String at(Rectangle r) {
        return r.x + "," + r.y + " " + r.width + "x" + r.height;
    }

    /** result를 돌려주고, 저장하면 "저장"을 적거나 failing이면 실패하는 저장소. */
    private DataStore store(LoadResult result, boolean failing) {
        return new DataStore() {
            public LoadResult load() { return result; }
            public boolean refreshNow(AppData d) {
                other.run();
                return false;
            }
            public void save(AppData d) throws IOException {
                if (failing) {
                    throw new IOException("디스크가 찼다");
                }
                calls.add("저장");
            }
        };
    }

    @Test
    void eMain11Loaded() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머"), calls);
        assertEquals(List.of(6, LocalDate.of(2026, 11, 16)), List.of(data.getStreak(), data.getLastOpenDay()));
        List<JPanel> panels = panels(root, new ArrayList<>());
        panels.forEach(p -> assertFalse(p.isOpaque(), p.toString()));
        panels.get(1).setOpaque(true);
        data.changed();
        assertFalse(panels.get(1).isOpaque(), "알림마다 Theme.clear를 다시 건다");
    }

    /** 켜는 길마다 같은 기록을 잇는다(D-161). 기록을 넘기지 않으면 기록하지 않는다. */
    @Test
    void usageIsSharedByEveryWayIn() {
        Usage usage = new Usage(CLOCK, new MemoryUsageLog());
        AppData loaded = saved();
        Main.start(null, store(LoadResult.loaded(loaded), false), folder, CLOCK, shell, false, usage);
        assertSame(usage, loaded.usage());
        AppData over = new AppData(CLOCK); // 처음부터 시작한 뒤 첫 화면을 닫은 파일(D-153)
        Main.start(null, store(LoadResult.loaded(over), false), folder, CLOCK, shell, false, usage);
        assertSame(usage, over.usage());
        AppData[] first = new AppData[1];
        Main.start(null, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) { first[0] = d; }
        }, folder, CLOCK, shell, false, usage);
        pick.start.doClick();
        assertSame(usage, first[0].usage());
        AppData none = saved();
        Main.start(store(LoadResult.loaded(none), false), folder, CLOCK, shell, false);
        assertSame(Usage.NONE, none.usage());
    }

    /** T-USE-6: 기록을 쓸 수 없어도 켜지고 꺼진다. */
    @Test
    void usageThatCannotBeWrittenDoesNotStopTheApp() throws IOException {
        Files.writeString(folder.resolve("usage"), "남의 글");
        try (FileUsageLog log = FileUsageLog.open(folder, CLOCK, Main.runInfo(new String[0], "Mac OS X", null))) {
            Main.start(null, store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false, new Usage(CLOCK, log));
            closing.run();
        }
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "끝내기 0"), calls);
        assertEquals("남의 글", Files.readString(folder.resolve("usage")));
    }

    @Test
    void usageHeadSaysHowTheAppRuns() {
        String v = SettingsScreen.VERSION;
        assertEquals(new RunInfo(v, "macos", "jar", false), Main.runInfo(new String[] {"--autostart"}, "Mac OS X", null));
        assertEquals(new RunInfo(v, "windows", "installer", true), Main.runInfo(new String[] {"--data-dir", "D:/a"}, "Windows 11", "C:/a.exe"));
        assertEquals(List.of("linux", "other"), List.of(Main.runInfo(new String[0], "Linux", null).osFamily(), Main.runInfo(new String[0], "SunOS", null).osFamily()));
    }

    @Test
    void eMain20SignalAfterMain() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        signalled.run();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머"), calls);
        assertEquals(List.of(1, 6), List.of(heard[0], data.getStreak()));
    }

    @Test
    void eTray8MenuQuitEndsApp() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        tray.menu().get("끝내기").run();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "끝내기 0"), calls);
    }

    /** 끝내는 길마다 app_quit 하나다. */
    @Test
    void everyWayOutIsRecorded() {
        for (RunEvents.Via via : RunEvents.Via.values()) {
            MemoryUsageLog log = new MemoryUsageLog();
            Main.start(null, store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false, new Usage(CLOCK, log));
            (switch (via) {
                case TRAY -> tray.menu().get("끝내기");
                case QUIT_KEY -> quitKey;
                case CLOSE_NO_TRAY -> closing;
            }).run();
            assertEquals(Map.of("via", via.name().toLowerCase(Locale.ROOT)), log.only("app_quit"));
        }
    }

    /** shell.environment()를 적은 것. */
    private static final Map<String, Object> ENVIRONMENT = Map.of("start_ms", 812L, "os_version", "14.5", "tray_ok", true, "arch", "aarch64",
            "java_version", "21.0.9", "os_language", "ko", "screen_w", 1440L, "screen_h", 900L, "scale_pct", 200L);

    /** 켤 때마다 app_started 하나다. 창 없이 켜져도 남고, 읽은 데이터의 값을 적는다. */
    @Test
    void startIsRecorded() {
        MemoryUsageLog log = new MemoryUsageLog();
        AppData data = saved();
        trayOn = true;
        Main.start(null, store(LoadResult.loaded(data, 2, true), false), folder, CLOCK, shell, true, new Usage(CLOCK, log));
        Map<String, Object> p = new HashMap<>(Map.of("load_status", "loaded", "autostart", true, "db_version_before", 2L, "db_upgraded", true,
                "task_count", (long) data.getBook().getTasks().size()));
        p.putAll(ENVIRONMENT);
        assertEquals(p, log.only("app_started"));
        MemoryUsageLog first = new MemoryUsageLog();
        Main.start(null, store(LoadResult.firstRun(), false), folder, CLOCK, shell, false, new Usage(CLOCK, first));
        assertEquals(List.of("first_run", 0L), List.of(first.only("app_started").get("load_status"), first.only("app_started").get("task_count")));
        assertFalse(first.only("app_started").containsKey("db_version_before"));
    }

    /** 못 읽음과 확인 못함은 창을 띄우기 앞에 적고, 못 읽었으면 app_started도 확인 못함도 없다. */
    @Test
    void failedStartIsRecorded() throws Exception {
        MemoryUsageLog log = new MemoryUsageLog();
        IOException denied = new AccessDeniedException("planningpet.lock");
        Main.start(denied, store(LoadResult.unreadable(Reason.NEWER_VERSION, 9), false), folder, CLOCK, shell, false, new Usage(CLOCK, log));
        assertEquals(List.of("app_start_failed"), log.names());
        Map<String, Object> p = new HashMap<>(ENVIRONMENT);
        p.putAll(Map.of("reason", "newer_version", "db_version", 9L));
        assertEquals(p, log.only("app_start_failed"));
        MemoryUsageLog one = new MemoryUsageLog();
        SwingUtilities.invokeAndWait(() -> Main.start(denied, store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false, new Usage(CLOCK, one)));
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(Map.of("cause", "readonly"), one.only("instance_check_failed"));
        MemoryUsageLog two = new MemoryUsageLog();
        SwingUtilities.invokeAndWait(() -> Main.start(new IOException("잠김"), store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false, new Usage(CLOCK, two)));
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(Map.of("cause", "other"), two.only("instance_check_failed"));
    }

    /** 빠른 추가 칸에 글을 쓰다가 앱을 끝낸 것을 기록한다(#792). */
    @Test
    void eventsOfQuit() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        MemoryUsageLog log = MemoryUsageLog.on(data, CLOCK);
        parts(root, MainScreen.class).get(0).type("빵");
        tray.menu().get("끝내기").run();
        assertEquals("closed", log.only("quick_compose_ended").get("outcome"));
        assertEquals("끝내기 0", calls.get(calls.size() - 1));
    }

    /** 창이 보이게 된 길마다 까닭이 다르다. 화면과 떠 있는 창도 적는다. */
    @Test
    void shownIsRecordedByEveryWay() {
        AppData data = saved();
        MemoryUsageLog log = new MemoryUsageLog();
        trayOn = true;
        Main.start(null, store(LoadResult.loaded(data), false), folder, CLOCK, shell, false, new Usage(CLOCK, log));
        signalled.run();
        tray.menu().get("열기").run();
        assertEquals(List.of("launch", "second_instance", "tray_menu"),
                log.all("window_shown").stream().map(p -> p.get("trigger")).toList());
        assertTrue(log.all("window_shown").stream().allMatch(p -> p.get("screen").equals("home") && p.get("modal").equals(false)));
    }

    @Test
    void eMain21AutostartStaysInTray() {
        AppData data = saved();
        trayOn = true;
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, true);
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머"), calls);
        assertEquals(List.of(5, LocalDate.of(2026, 11, 15)), List.of(data.getStreak(), data.getLastOpenDay()));
        tray.menu().get("열기").run();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머", "앞으로", "저장"), calls);
        assertEquals(6, data.getStreak());
    }

    /** Swing 스레드에서 잠금을 확인하지 못한 채 켜고, 그 뒤에 넣은 일까지 돌린 다음의 차례. */
    private List<String> unchecked(DataStore store, boolean autostart) throws Exception {
        calls.clear();
        SwingUtilities.invokeAndWait(() -> Main.start(new IOException("잠김"), store, folder, CLOCK, shell, autostart));
        SwingUtilities.invokeAndWait(() -> { });
        return calls;
    }

    /** 이미 켜져 있는지 확인하지 못하면 켜는 일이 끝난 뒤 창을 띄운다. 창을 닫지 않아도 켜져 있다. --autostart도 같다(D-129, S216). */
    @Test
    void eMain38UncheckedOpensThenTells() throws Exception {
        trayOn = true;
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "확인 못함 창 잠김 planningpet.lock"),
                unchecked(store(LoadResult.loaded(saved()), false), false));
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머", "확인 못함 창 잠김 planningpet.lock"),
                unchecked(store(LoadResult.loaded(saved()), false), true));
        calls.clear();
        Main.start(null, store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, true);
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "타이머"), calls);
    }

    /** 첫 실행은 고르기 창과 함께 뜨고, 못 읽으면 앱이 켜지지 않으므로 뜨지 않는다(D-129). */
    @Test
    void eMain39UncheckedFirstRunAndUnreadable() throws Exception {
        pickBlocks = true;
        assertEquals(List.of("고르기 창", "확인 못함 창 잠김 planningpet.lock", "고르기 끝"), unchecked(store(LoadResult.firstRun(), false), true));
        assertEquals(List.of("못 읽음 창 READ_ERROR " + folder.resolve(SqliteDataStore.FILE), "끝내기 1"),
                unchecked(store(LoadResult.unreadable(Reason.READ_ERROR), false), false));
    }

    @Test
    void eMain22AutostartWithoutTrayOpens() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, true);
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머"), calls);
        assertEquals(6, data.getStreak());
    }

    @Test
    void eMain23CloseWithoutTrayEndsApp() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        closing.run();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "끝내기 0"), calls);
    }

    @Test
    void eMain24CmdQEndsApp() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        quitKey.run();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "끝내기 0"), calls);
    }

    @Test
    void eOne5SignalDuringPick() {
        run();
        assertEquals(List.of("고르기 창"), calls);
        assertNull(signalled);
    }

    @Test
    void eMain12LoadedSaveFails() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), true), folder, CLOCK, shell, false);
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요.", "타이머"), calls);
        assertEquals(List.of(5, LocalDate.of(2026, 11, 15)), List.of(data.getStreak(), data.getLastOpenDay()));
    }

    @Test
    void eMain13FirstRun() throws IOException {
        run();
        assertEquals(List.of("고르기 창"), calls);
        assertEquals(0, files());
    }

    @Test
    void eMain14FirstRunStart() throws IOException {
        run();
        pick.dog.doClick();
        pick.start.doClick();
        assertEquals(List.of("고르기 창", "Cmd+Q", "트레이", "메인 창", "앞으로", "타이머"), calls);
        AppData read = new SqliteDataStore(folder, CLOCK).load().data();
        assertEquals(List.of("DOG 바둑이"), read.getPets().stream().map(p -> p.getKind() + " " + p.getName()).toList());
        assertEquals(List.of(1, LocalDate.of(2026, 11, 16)), List.of(read.getStreak(), read.getLastOpenDay()));
    }

    @Test
    void eMain15FirstRunClose() throws IOException {
        run();
        closed.run();
        assertEquals(List.of("고르기 창", "끝내기 0"), calls);
        assertEquals(0, files());
    }

    @Test
    void eMain16FirstRunSaveFails() {
        Main.start(store(LoadResult.firstRun(), true), folder, CLOCK, shell, false);
        pick.start.doClick();
        assertEquals(List.of("고르기 창", "반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요."), calls);
    }

    @Test
    void eMain17FirstRunExamples() {
        run();
        pick.examples.doClick();
        assertEquals(List.of("고르기 창", "Cmd+Q", "트레이", "메인 창", "앞으로", "타이머"), calls);
        AppData read = new SqliteDataStore(folder, CLOCK).load().data();
        assertEquals(List.of("CAT 나비"), read.getPets().stream().map(p -> p.getKind() + " " + p.getName()).toList());
        assertEquals(List.of(21, 21), List.of(read.getBook().getTasks().size(), read.getSampleIds().size()));
    }

    /** 앱 창의 "예시 지우기"들. 홈의 것이 보이는지, 설정의 것이 켜졌는지와 옆 글(docs/porting/examples.md C5b). */
    private String samplesShown() {
        JButton home = sampleButton(parts(root, MainScreen.class).get(0));
        SettingsScreen settings = parts(root, SettingsScreen.class).get(0);
        JButton clear = sampleButton(settings);
        return home.isVisible() + " " + clear.isEnabled() + " " + parts(clear.getParent(), JLabel.class).stream().map(JLabel::getText).toList();
    }

    /** screen 안의 "예시 지우기" 단추. */
    private static JButton sampleButton(Component screen) {
        return parts(screen, JButton.class).stream().filter(b -> b.getText().equals("예시 지우기")).findFirst().orElseThrow();
    }

    @Test
    void T_EX_1_examplesInWindow() {
        run();
        pick.name.setText("콩");
        pick.examples.doClick();
        String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
        assertTrue(card.endsWith(", 처음 만났네! 나는 콩이야. 예시 일정을 넣어 뒀어."), card);
        assertEquals("false false true", tourShown()); // 둘러보는 중에는 "예시 지우기" 대신 "둘러보기 끝내기"(D-153)
    }

    /** 홈 띠가 보이는지, 설정의 "예시 일정" 줄이 보이는지, "둘러보기 끝내기"가 보이는지. */
    private String tourShown() {
        JButton home = sampleButton(parts(root, MainScreen.class).get(0));
        JButton clear = sampleButton(parts(root, SettingsScreen.class).get(0));
        return home.isVisible() + " " + clear.getParent().isVisible() + " " + tourEnd().getParent().isVisible();
    }

    private JButton tourEnd() {
        return parts(root, JButton.class).stream().filter(b -> b.getText().equals("둘러보기 끝내기")).findFirst().orElseThrow();
    }

    @Test
    void eMain33SamplesInWindow() {
        AppData data = saved();
        Examples.fill(data);
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        assertEquals("true true [예시 일정 21개가 남아 있어요]", samplesShown());
        data.setSamples(Set.of(), Map.of());
        data.changed();
        assertEquals("false false [예시 일정이 없어요]", samplesShown());
    }

    @Test
    void eMain18Unreadable() throws IOException {
        Path file = folder.resolve(SqliteDataStore.FILE);
        Files.writeString(file, "not a db");
        run();
        assertEquals(List.of("못 읽음 창 NOT_DATA_FILE " + file, "끝내기 1"), calls);
        assertEquals("not a db", Files.readString(file));
        assertEquals(1, files());
    }

    @Test
    void eMain19UnreadableNewer() throws IOException, SQLException {
        Path file = folder.resolve(SqliteDataStore.FILE);
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + file); Statement s = db.createStatement()) {
            s.execute("PRAGMA user_version = 99");
        }
        byte[] before = Files.readAllBytes(file);
        run();
        assertEquals(List.of("못 읽음 창 NEWER_VERSION " + file, "끝내기 1"), calls);
        assertArrayEquals(before, Files.readAllBytes(file));
        assertEquals(1, files());
    }

    /** 홈이 메뉴 "홈"으로 붙고 알림마다 다시 그리기가 Theme.clear보다 먼저 돈다(docs/porting/home.md S3ac E-SCREEN-15). */
    @Test
    void eScreen15HomeAttached() {
        AppData data = saved();
        data.getBook().add(new TaskDraft(Kind.TASK, "보고서", Category.OTHER, LocalDate.of(2026, 11, 16), null, null, 30, "", null, null,
                false, null, null, false));
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        data.changed();
        Snap.layOut(root, 1000, 680);
        Snap.layOut(root, 1000, 680); // 부제가 두 줄로 바뀐 머리로 다시 배치한다(창에서는 revalidate가 한다).
        MainScreen home = parts(root, MainScreen.class).get(0);
        Rectangle bounds = SwingUtilities.convertRectangle(home.getParent(), home.getBounds(), root);
        assertEquals(List.of("홈", "일정관리", "나의 방", "통계", "설정"), menu().stream().map(AbstractButton::getText).toList());
        assertEquals(214, bounds.x);
        assertEquals(760, bounds.width);
        assertEquals(656, bounds.y + bounds.height);
        assertTrue(bounds.height > 500, at(bounds));
        assertEquals(List.of("오늘도 계획을 세우고, 조금씩 성장해요!"),
                parts(root, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.startsWith("오늘도")).toList());
        assertEquals(0, panels(parts(home, TaskRows.class).get(0), new ArrayList<>()).stream().filter(JPanel::isOpaque).count());
    }

    /** D-155의 검사가 쓰는 나의 방과 상점 칸의 크기가 창 안의 크기와 맞는다(최소 창 안 984x641과 1000x652는 운영체제 창 틀을 뺀 짐작). */
    @Test
    void eMain46RoomSizeInSmallWindows() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        menu().get(2).doClick();
        for (int[] w : new int[][] {{984, 641, 744, 511}, {1000, 652, 760, 529}, {1000, 680, 760, 557}, {1120, 720, 880, 597}}) {
            Snap.layOut(root, w[0], w[1]);
            Snap.layOut(root, w[0], w[1]);
            assertEquals(new Dimension(w[2], w[3]), parts(root, PetScreen.class).get(0).getSize());
            assertEquals(new Dimension(w[2], 236), parts(root, ShopPanel.class).get(0).getSize());
        }
    }

    /** 홈 펫 카드를 누르면 캐릭터 창을 상태 탭으로 연다(docs/porting/character.md S8h E-CDLG-5). */
    @Test
    void eCdlg5PetCardOpensCharacter() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        Snap.layOut(root, 1000, 680);
        PetCard card = parts(root, PetCard.class).get(0);
        Input.mouse(card, MouseEvent.MOUSE_PRESSED);
        Input.mouse(card, MouseEvent.MOUSE_RELEASED);
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "저장", "타이머", "캐릭터 창 false"), calls);
    }

    /** 06 T-LIVE-84: 캐릭터 창이 떠 있는 동안만 다른 앱의 저장을 보고, 누르고 있는지 안다(D-157). */
    @Test
    void tLive84CharacterWatches() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        busy = true;
        parts(root, MainScreen.class).get(0).openCharacter.run();
        assertEquals("true true false", watching + " " + character.watching());
    }

    /** 데이터가 바뀌면 캐릭터 창 안도 다시 그린다(docs/porting/character.md S8h E-CDLG-6). */
    @Test
    void eCdlg6CharacterRefreshes() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        parts(root, MainScreen.class).get(0).openCharacter.run();
        JComponent content = character.content();
        data.activePet().setName("보리");
        data.changed();
        assertEquals(List.of("보리"), parts(content, JLabel.class).stream().map(JLabel::getText).filter("보리"::equals).toList());
    }

    /** data로 앱을 열고 1000x680에 놓은 홈. */
    private MainScreen home(AppData data) {
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        Snap.layOut(root, 1000, 680);
        return parts(root, MainScreen.class).get(0);
    }

    /** 글이나 툴팁이 name인 첫 단추. 목록 줄의 연필은 툴팁 "수정", 휴지통은 "삭제"다. */
    private static AbstractButton button(Component c, String name) {
        return parts(c, AbstractButton.class).stream().filter(b -> name.equals(b.getText()) || name.equals(b.getToolTipText())).findFirst()
                .orElseThrow();
    }

    /** 받은 입력 창의 제목 칸(창 안 첫 글 칸)을 title로 고치고 저장한다. */
    private void save(String title) {
        parts(task.content(), JTextField.class).get(0).setText(title);
        button(task.content(), "저장").doClick();
    }

    /** 홈 목록 줄의 제목 글. */
    private static List<String> titles(MainScreen home) {
        return parts(home, TaskRows.TitleLabel.class).stream().map(l -> l.getText().replaceAll("<[^>]+>", "")).toList();
    }

    /** 18일을 고르고 "일정 추가"로 연 창에서 저장하면 닫히고 18일 목록에 든다(docs/porting/task-dialog.md S4m E-WIRE-1). */
    @Test
    void eWire1AddButton() {
        AppData data = saved();
        MainScreen home = home(data);
        home.showDay(d(18));
        button(home, "일정 추가").doClick();
        save("과제");
        assertEquals(List.of("입력 창", "저장"), calls.subList(6, calls.size()));
        assertEquals(List.of("과제 2026-11-18"), data.getBook().getTasks().stream().map(t -> t.getTitle() + " " + t.getDate()).toList());
        assertEquals(List.of("과제"), titles(home));
    }

    /** 메인에서 20일을 고르고 넣으면 11-20이다(06 14번 T-DEF-1의 화면 몫). */
    @Test
    void tDef1HomeDay() {
        AppData data = saved();
        MainScreen home = home(data);
        home.showDay(d(20));
        button(home, "일정 추가").doClick();
        save("과제");
        assertEquals(List.of(d(20)), data.getBook().getTasks().stream().map(Task::getDate).toList());
    }

    /** "보고서" 줄의 연필과 두 번 누르기가 그 일정의 수정 창을 연다. 저장하면 목록 제목이 바뀐다(S4m E-WIRE-2). */
    @Test
    void eWire2PencilAndDoubleClick() {
        MainScreen home = home(saved(task("보고서", d(16)).task()));
        button(home, "수정").doClick();
        assertEquals("보고서", parts(task.content(), JTextField.class).get(0).getText());
        JLabel row = parts(home, TaskRows.TitleLabel.class).get(0);
        row.dispatchEvent(new MouseEvent(row, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 2, false, MouseEvent.BUTTON1));
        save("보고서 2");
        assertEquals(List.of("입력 창", "입력 창", "저장"), calls.subList(6, calls.size()));
        assertEquals(List.of("보고서 2"), titles(home));
    }

    /** 휴지통은 확인을 묻고 취소면 저장하지 않는다. 삭제면 목록에서 빠진다(S4m E-WIRE-3). */
    @Test
    void eWire3TrashAsks() {
        AppData data = saved(task("보고서", d(16)).task());
        MainScreen home = home(data);
        MemoryUsageLog log = MemoryUsageLog.on(data, CLOCK);
        other = () -> data.getBook().getTasks().get(0).finish(d(16), 0, 0, null);
        whileAsked = pane -> calls.add(PaneText.changed(pane));
        button(home, "삭제").doClick();
        whileAsked = pane -> { };
        answer = 0;
        button(home, "삭제").doClick();
        String first = "삭제 확인 '보고서'를 삭제할까요?";
        assertEquals(List.of(first, "'보고서'는 다른 창에서 끝낸 할 일이에요. 삭제할까요?", first, "저장"), calls.subList(6, calls.size()));
        assertEquals(List.of(), titles(home));
        assertEquals(List.of(Map.of("prompt", "delete", "answer", "closed"), Map.of("prompt", "delete", "answer", "yes")),
                log.without("seconds", "prompt_answered"));
    }

    /** 오늘 끝내 10P를 받은 할 일을 휴지통으로 지우면 목록에서 빠지고 포인트, 경험치, 횟수는 그대로다(06 5번 T-DEL-1의 화면 몫). */
    @Test
    void tDel1TrashKeepsReward() {
        AppData data = saved(task("보고서", d(16)).done(d(16)).reward(10, 10, d(16), PetKind.CAT).task());
        data.setPoints(30);
        data.activePet().setExp(10);
        data.setRewardCount(d(16), 1);
        MainScreen home = home(data);
        answer = 0;
        button(home, "삭제").doClick();
        assertEquals(List.of(), titles(home));
        assertEquals("30P 10 1 1", data.getPoints() + "P " + data.activePet().getExp() + " " + data.getRewardCount() + " "
                + data.getBook().rewardHistory().size());
    }

    /** 반복 사본 11-23 줄의 휴지통을 닫으면 그대로다. 이어서 이후 반복 모두를 고르면 11-16만 남는다(S4m E-WIRE-4). */
    @Test
    void eWire4SeriesTrash() {
        AppData data = saved();
        data.getBook().add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75).series(null, Repeat.weekly(DayOfWeek.MONDAY))
                .until(d(30)).draft());
        MainScreen home = home(data);
        home.showDay(d(23));
        button(home, "삭제").doClick(); // 닫음
        assertEquals(List.of("삭제 확인 '대학수학'은 반복 일정이에요."), calls.subList(6, calls.size()));
        answer = 1;
        button(home, "삭제").doClick();
        assertEquals(List.of("삭제 확인 '대학수학'은 반복 일정이에요.", "저장"), calls.subList(7, calls.size()));
        assertEquals(List.of(d(16)), data.getBook().getTasks().stream().map(Task::getDate).toList());
    }

    /** 설정이 메뉴 "설정"으로 붙고 알림마다 다시 그리기가 Theme.clear보다 먼저 돈다(docs/porting/settings.md S10b E-SET-14). */
    @Test
    void eSet14SettingsAttached() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        data.setWeekStart(java.time.DayOfWeek.SUNDAY);
        data.changed();
        SettingsScreen settings = parts(root, SettingsScreen.class).get(0);
        assertEquals("[플래닝펫을 내게 맞게 바꿔요.] 일요일 0", parts(root, JLabel.class).stream().map(JLabel::getText).filter("플래닝펫을 내게 맞게 바꿔요."::equals).toList()
                + " " + parts(settings, javax.swing.JRadioButton.class).stream().filter(AbstractButton::isSelected).map(AbstractButton::getText).findFirst().orElse("")
                + " " + panels(settings, new ArrayList<>()).stream().filter(JPanel::isOpaque).count());
    }

    /** 06 T-LIST-9(D-94)를 창 1000x680의 홈 목록으로 본다. 오늘은 11-19 09:00이다. 목록은 프로토타입과 같은 383x392다(stats-screen.md S9k). */
    @Test
    void tList9TitlesInWindow() {
        Clock at = Clock.fixed(LocalDateTime.of(2026, 11, 19, 9, 0).atZone(ZONE).toInstant(), ZONE);
        LocalDate d12 = LocalDate.of(2026, 11, 12);
        AppData data = new AppData(at, new ArrayList<>(List.of(
                new Task("a", 1, Kind.TASK, "졸업 작품 기획서", d12, null, 60, "", false, Category.OTHER, null, null, LocalDate.of(2026, 11, 19),
                        d12, false, null, 0, 0, null, null),
                new Task("b", 2, Kind.TASK, "E사 지원서", LocalDate.of(2026, 11, 18), LocalTime.of(9, 0), 120, "", false, Category.OTHER,
                        null, null, LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 16), false, null, 0, 0, null, null))), List.of());
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.CAT);
        Main.start(store(LoadResult.loaded(data), false), folder, at, shell, false);
        Snap.layOut(root, 1000, 680);
        Snap.layOut(root, 1000, 680); // 부제가 두 줄로 바뀐 머리로 다시 배치한다(창에서는 revalidate가 한다).
        TaskRows rows = parts(root, TaskRows.class).get(0);
        Rectangle scrollBounds = rows.getParent().getParent().getBounds();
        assertEquals(16, scrollBounds.x);
        assertEquals(416, scrollBounds.width);
        assertTrue(scrollBounds.height > 200, at(scrollBounds));
        List<String> got = new ArrayList<>();
        for (int i : new int[] {0, 2}) {
            JPanel row = (JPanel) rows.getComponent(i);
            Rectangle markBounds = row.getComponent(3).getBounds();
            assertEquals(6, markBounds.x);
            assertEquals(scrollBounds.width - 10, markBounds.width);
            assertTrue(markBounds.y > 0 && markBounds.height > 0, at(markBounds));
            got.add(((TaskRows.TitleLabel) row.getComponent(1)).shown() + " "
                    + ((JLabel) row.getComponent(3)).getText().replaceAll("<[^>]+>", ""));
        }
        assertEquals(List.of("졸업 작품 기획서 ~11/19까지 오늘 마감", "E사 지원서 ~11/22까지 18일에 하려던 일"), got);
    }

    /** 창의 메뉴 단추 이름과 단추. */
    private List<JToggleButton> menu() {
        return parts(root, JToggleButton.class).stream().filter(b -> b.getClientProperty(RoundButtonUI.NAV) != null).toList();
    }

    /**
     * 일정관리가 메뉴 "홈"과 "설정" 사이에 붙고, 고르면 말풍선이 힌트다. 주를 옮기면 앱 창의 다시 그리기로 Theme.clear까지 돌아 목록 안에
     * 불투명 판이 없다(docs/porting/schedule.md S5d E-SCH-14).
     */
    @Test
    void eSch14ScheduleAttached() {
        AppData data = Apps.data("2026-11-16T10:00", task("과제", d(18)).task());
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        TaskRows rows = parts(schedule, TaskRows.class).get(0);
        menu().get(1).doClick();
        schedule.move(schedule.weekStart());
        assertEquals("[홈, 일정관리, 나의 방, 통계, 설정] [내 일정을 한눈에 확인하고, 체계적으로 관리해요!] 1 "
                + "[<html><div style='width:150px'>이번 주 남은 날의 시각 없는 할 일이 1개 있어. 자동 배치를 눌러 볼래?</div></html>] 0",
                menu().stream().map(AbstractButton::getText).toList() + " "
                        + parts(root, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.startsWith("내 일정")).toList() + " "
                        + rows.getComponentCount() + " "
                        + parts(schedule, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.contains("150px")).toList() + " "
                        + panels(rows, new ArrayList<>()).stream().filter(JPanel::isOpaque).count());
    }

    /** 06 T-WEEK-6(D-102)을 창 1000x680의 일정관리 목록으로 본다. 네 줄 모두 두 줄 56이고 시계 단추가 연필과 같은 크기다. */
    @Test
    void tWeek6TwoLineRowsInWindow() {
        AppData data = Apps.data("2026-11-18T10:00", task("지원서", d(12)).period(d(12), d(20)).task(),
                task("발표", d(18)).period(d(18), d(18)).task(), task("토익", d(19)).period(d(19), LocalDate.of(2027, 10, 20)).task());
        Main.start(store(LoadResult.loaded(data), false), folder, Apps.clock("2026-11-18T10:00"), shell, false);
        Snap.layOut(root, 1000, 680);
        menu().get(1).doClick();
        Snap.layOut(root, 1000, 680);
        List<String> got = new ArrayList<>();
        for (Component c : parts(parts(root, ScheduleScreen.class).get(0), TaskRows.class).get(0).getComponents()) {
            JPanel line = (JPanel) ((JPanel) c).getComponent(3);
            Component[] b = ((JPanel) line.getComponent(line.getComponentCount() - 1)).getComponents();
            got.add(((JLabel) ((JPanel) c).getComponent(1)).getText().replaceAll("<[^>]+>", "") + " "
                    + ((JLabel) line.getComponent(0)).getText().replaceAll("<[^>]+>", "") + " " + c.getHeight() + " "
                    + b[0].getSize().equals(b[1].getSize()));
        }
        assertEquals(List.of("11/18 지원서 ~11/20까지 56 true", "11/18 발표 오늘 마감 56 true", "11/19 토익 ~10/20까지 56 true",
                "11/20 지원서 마감 56 true"), got);
    }

    /** 30초 확인이 일정관리의 지금 시각선을 옮긴다(docs/porting/tray.md E-MAIN-40). */
    @Test
    void eMain40TickMovesNowLine() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        try (Input.Dirty d = Input.dirty()) {
            tray.onTick.accept(LocalDateTime.of(2026, 11, 16, 13, 37));
            assertEquals(List.of(parts(root, TimetablePanel.class).get(0)), d.who());
        }
    }

    /** 다른 주로 옮기고 닫은 다음 날 열면 이번 주다(docs/porting/tray.md E-MAIN-41, T-DAYW-7, D-132). */
    @Test
    void eMain41ClosedScheduleReopensThisWeek() {
        trayOn = true;
        Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
        Main.start(store(LoadResult.loaded(Apps.data(clock)), false), folder, clock, shell, false);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        schedule.move(d(30));
        closing.run();
        clock.now = LocalDateTime.of(2026, 11, 19, 10, 0);
        tray.menu().get("열기").run();
        assertEquals(d(16), schedule.weekStart());
    }

    /** 앱 창 안에서 보이는지(카드 넘기기로 숨긴 화면과 머리 오른쪽 카드는 조상이 보이지 않는다). */
    private boolean seen(Component c) {
        return c == root || c.isVisible() && seen(c.getParent());
    }

    /** 앱 창 안에서 보이는 머리 카드 글. */
    private List<String> stats() {
        return parts(root, StatCard.Value.class).stream().filter(this::seen).map(v -> v.getText().replaceAll("<[^>]+>", "")).toList();
    }

    /** 나의 방이 메뉴 "일정관리"와 "설정" 사이에 붙고, 고르면 머리 오른쪽이 나의 방 카드 셋이다(docs/porting/room.md S7k E-MAIN-25). */
    @Test
    void eMain25RoomAttached() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        menu().get(2).doClick();
        assertEquals("[홈, 일정관리, 나의 방, 통계, 설정] [나만의 공간을 꾸미고, 반려동물과 함께 시간을 보내요!] [보유 포인트 0P, 방 꾸미기 만족도 0%, "
                + "배치 아이템 0 / 13] true", menu().stream().map(AbstractButton::getText).toList() + " "
                        + parts(root, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.startsWith("나만의")).toList() + " "
                        + stats() + " " + seen(parts(root, PetScreen.class).get(0)));
    }

    /** 장신구 칸과 "{이름} 꾸미기"는 캐릭터 창을 꾸미기 탭으로 연다(docs/porting/room.md S7k E-MAIN-26, D-83, D-93). */
    @Test
    void eMain26RoomOpensDressTab() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        PetScreen room = parts(root, PetScreen.class).get(0);
        parts(room, JButton.class).stream().filter(b -> "모자: 안 입었어요".equals(b.getToolTipText())).findFirst().orElseThrow().doClick(0);
        parts(room, JButton.class).stream().filter(b -> "나비 꾸미기".equals(b.getText())).findFirst().orElseThrow().doClick(0);
        assertEquals(List.of("캐릭터 창 true", "캐릭터 창 true"), calls.subList(calls.size() - 2, calls.size()));
    }

    /** 데이터가 바뀌면 나의 방도 다시 그리고 Theme.clear가 그 뒤에 돈다(docs/porting/room.md S7k E-MAIN-27). */
    @Test
    void eMain27RoomRefreshes() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        menu().get(2).doClick();
        data.setPoints(1250);
        data.activePet().setName("보리");
        data.changed();
        PetScreen room = parts(root, PetScreen.class).get(0);
        assertEquals("보유 포인트 1,250P [보리 꾸미기] 0", stats().get(0) + " "
                + parts(room, JButton.class).stream().map(JButton::getText).filter(t -> t != null && t.endsWith("꾸미기")).toList() + " "
                + panels(room, new ArrayList<>()).stream().filter(JPanel::isOpaque).count());
    }

    /** "+"는 데려오기 창을 앱 창 위에 띄운다. 값 없이 닫히면 데려오지 않는다(docs/porting/room.md S7k E-MAIN-28). */
    @Test
    void eMain28AdoptOverWindow() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        parts(root, JButton.class).stream().filter(b -> "펫 데려오기".equals(b.getToolTipText())).findFirst().orElseThrow().doClick(0);
        assertEquals("데려오기 창 강아지 데려오기 1", calls.get(calls.size() - 1) + " " + data.getPets().size());
    }

    /** 창 1000x680의 사이드바 아래(글이 없는 자리) 픽셀. */
    private int[] sideBottom() {
        Snap.layOut(root, 1000, 680);
        return Snap.paint(root, 1000, 680).getRGB(0, 560, 160, 120, null, 0, 160);
    }

    /** 통계가 메뉴 "나의 방"과 "설정" 사이에 붙고, 고르면 머리 오른쪽이 기간 단추 줄이다(docs/porting/stats-screen.md S9k E-MAIN-29). */
    @Test
    void eMain29StatsAttached() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        menu().get(3).doClick();
        StatsScreen stats = parts(root, StatsScreen.class).get(0);
        assertEquals("[홈, 일정관리, 나의 방, 통계, 설정] [나의 계획 실천과 일정 완료 추이를 한눈에 확인해요!] [] true true",
                menu().stream().map(AbstractButton::getText).toList() + " "
                        + parts(root, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.startsWith("나의 계획")).toList() + " "
                        + stats() + " " + seen(stats) + " " + seen(stats.headControls()));
    }

    /** 06 T-STAT-8의 화면 몫: 오늘 남은 할 일을 끝내면 데이터 변경 알림으로 도넛이 2 / 2, 100%다(stats-screen.md S9k E-MAIN-30). */
    @Test
    void eMain30StatsRefreshes() throws ReflectiveOperationException {
        AppData data = Apps.data("2026-11-16T10:00", task("보고서", d(16)).id("a").done(d(16)).task(), task("운동", d(16)).id("b").task());
        DataStore store = store(LoadResult.loaded(data), false);
        Main.start(store, folder, CLOCK, shell, false);
        menu().get(3).doClick();
        new RewardController(data, new AppController(data, store, t -> { })).complete(data.getBook().getTasks().get(1));
        JComponent donut = parts(root, JComponent.class).stream().filter(c -> c.getClass().getSimpleName().equals("Donut")).findFirst().orElseThrow();
        Field rate = donut.getClass().getDeclaredField("rate");
        rate.setAccessible(true);
        Rate got = (Rate) rate.get(donut);
        assertEquals("2 / 2 100%", got.done() + " / " + got.total() + " " + got.percent() + "%");
    }

    /** 2030 모던 워크스페이스 창 바탕은 통계 화면에서도 자는 고양이 덧그림 없이 깔끔하게 유지된다. */
    @Test
    void eMain31SleepingCatOnStats() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        int[] home = sideBottom();
        menu().get(3).doClick();
        int[] stats = sideBottom();
        menu().get(0).doClick();
        assertTrue(Arrays.equals(home, stats));
        assertTrue(Arrays.equals(home, sideBottom()));
    }

    /** 창을 띄운 동안만 짧은 글의 시간을 멈춘다. 다른 화면으로 옮기거나 앱 창을 닫아도 글은 남는다(06 36번 T-SN-9). 처음에는 글이 없다. */
    @Test
    void tSn9ShortNotesWired() {
        trayOn = true;
        AppData data = saved(task("보고서", d(16)).task());
        MainScreen home = home(data);
        JRootPane pane = new JRootPane();
        pane.setContentPane(root);
        notes.on(pane);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        for (Container screen : List.of(home, schedule)) {
            List.of("일정 추가", "수정", "삭제", "시각 정하기").forEach(name -> button(screen, name).doClick(0));
        }
        menu().get(1).doClick();
        button(schedule, "자동 배치").doClick();
        home.openCharacter.run();
        parts(root, PetScreen.class).get(0).openCharacter.run();
        parts(root, JButton.class).stream().filter(b -> "펫 데려오기".equals(b.getToolTipText())).findFirst().orElseThrow().doClick(0);
        List<String> four = List.of("입력 창", "입력 창", "삭제 확인 '보고서'를 삭제할까요?", "시각 창");
        List<String> all = new ArrayList<>(four);
        all.addAll(four);
        all.addAll(List.of("결과 창", "캐릭터 창 false", "캐릭터 창 true", "데려오기 창 강아지 데려오기"));
        parts(root, ShopPanel.class).get(0).hold.accept(() -> window("구매 확인 창"));
        all.add("구매 확인 창");
        Examples.fill(data);
        home.clearSamples.run();
        assertTrue(calls.get(calls.size() - 1).startsWith("예시 확인 "));
        assertEquals(all, stopped, "예시 지우기 물음은 멈추지 않는다");
        assertFalse(notes.held());
        assertEquals(1, pane.getLayeredPane().getComponentCount());
        parts(root, ShopPanel.class).get(0).onNote.accept("다른 창에서 러그를 사서 지금 20P예요");
        assertEquals(2, pane.getLayeredPane().getComponentCount());
        notes.show("다른 창에서 지운 할 일이에요");
        menu().get(2).doClick();
        closing.run();
        assertFalse(notes.held());
        assertEquals(3, pane.getLayeredPane().getComponentCount());
    }

    /** 여러 줄 글의 왼쪽 끝. 홈에서는 달력 카드 테두리이고 다른 화면에서는 가운데다(06 36번 T-SN-25). */
    @Test
    void tSn25LinesBesideTheCalendar() throws Exception {
        MainScreen home = home(saved(task("보고서", d(16)).task()));
        JRootPane pane = new JRootPane();
        pane.setContentPane(root);
        notes.on(pane);
        resize(pane, 1000, 680);
        notes.show(List.of("시작 시각: 15:00을 16:00으로", "걸리는 시간: 90분을 120분으로"), "되돌리기", () -> { });
        Component note = pane.getLayeredPane().getComponent(0);
        Rectangle card = SwingUtilities.convertRectangle(home, home.getComponent(1).getBounds(), pane);
        assertEquals("215,626 " + note.getWidth() + "x42", at(note.getBounds()));
        assertEquals(List.of(214, 300, 27), List.of(card.x, card.width, 680 - (card.y + card.height - 3)));
        menu().get(2).doClick();
        assertEquals((1000 - note.getWidth()) / 2, note.getX());
        menu().get(0).doClick();
        assertEquals(215, note.getX());
        resize(pane, 1300, 800);
        int leftW = home.getComponent(1).getWidth();
        assertEquals(List.of(true, 215), List.of(leftW > 300, note.getX()));
        notes.show(List.of("제목: " + "통계 과제 ".repeat(30), "유형: 공부를 운동으로"), "되돌리기", () -> { });
        assertEquals(leftW - 3, pane.getLayeredPane().getComponent(1).getWidth());
        resize(pane, 1000, 680);
        assertEquals(297, pane.getLayeredPane().getComponent(1).getWidth());
    }

    /** 앱처럼 이벤트 스레드에서 크기를 바꿔 배치하고, 크기가 바뀐 일까지 한다. */
    private static void resize(JRootPane pane, int w, int h) throws Exception {
        SwingUtilities.invokeAndWait(() -> Snap.layOut(pane, w, h));
        SwingUtilities.invokeAndWait(() -> { });
    }

    /** 한 파일을 쓰는 앱 B를 켜고 first의 창을 연다. 떠 있는 동안 앱 A가 one을, B가 시작 start와 걸리는 시간 minutes를 저장한다. */
    private void covering(Class<? extends Container> screen, String open, Tasks.Spec first, Tasks.Spec one, int minutes) throws Exception {
        new SqliteDataStore(folder, CLOCK).save(saved(first.task()));
        Main.start(new SqliteDataStore(folder, CLOCK), folder, CLOCK, shell, false);
        JRootPane pane = new JRootPane();
        pane.setContentPane(root);
        notes.on(pane);
        Snap.layOut(pane, 1000, 680);
        inWindow = w -> {
            SqliteDataStore store = new SqliteDataStore(folder, CLOCK);
            AppData a = store.load().data();
            Task t = a.getBook().getTasks().get(0);
            new TaskController(a, new AppController(a, store, calls::add)).update(t, TaskDraft.of(t, d(16)), TaskDraft.of(one.task(), d(16)),
                    o -> true, () -> EditScope.ONLY_THIS);
            spin(w, "\\d\\d:\\d\\d.*").setValue("16:00");
            spin(w, "\\d+").setValue(minutes);
            button(w, "저장").doClick(0);
            assertEquals(List.of(), noteTexts(), "창이 닫히기 전이다");
        };
        button(parts(root, screen).get(0), open).doClick(0);
    }

    /** 값이 pattern인 첫 칸. */
    private static JSpinner spin(Container w, String pattern) {
        return parts(w, JSpinner.class).stream().filter(s -> String.valueOf(s.getValue()).matches(pattern)).findFirst().orElseThrow();
    }

    /** 앱 창의 짧은 글과 [단추]. */
    private List<String> noteTexts() {
        List<String> out = new ArrayList<>();
        for (Component c : SwingUtilities.getRootPane(root).getLayeredPane().getComponentsInLayer(JLayeredPane.PALETTE_LAYER)) {
            parts(c, JLabel.class).forEach(l -> out.add(l.getText()));
            parts(c, AbstractButton.class).forEach(b -> out.add("[" + b.getText() + "]"));
        }
        return out;
    }

    private void fileHas(String want) {
        Task t = new SqliteDataStore(folder, CLOCK).load().data().getBook().getTasks().get(0);
        assertEquals(want, t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getDurationMinutes());
    }

    /** 홈에서 연 수정 창이 닫힌 뒤 글이 보이고 단추가 A의 값으로 되돌린다(S250). 시각 고치기 창도 같다(S426). */
    @Test
    void T_TWO_128_coveredWindows() throws Exception {
        for (boolean edit : new boolean[] {true, false}) {
            covering(MainScreen.class, edit ? "수정" : "14:00~14:30", task("가", d(16)).at("14:00"),
                    task("가", d(16)).at("15:00"), 30);
            assertEquals(List.of("다른 창에서 15:00으로 바꾼 것을 16:00으로 바꿨어요", "[15:00으로 되돌리기]"), noteTexts());
            fileHas("16 16:00 30");
            button(SwingUtilities.getRootPane(root), "15:00으로 되돌리기").doClick(0);
            assertEquals(List.of(), noteTexts());
            fileHas("16 15:00 30");
        }
    }

    /** 켠 앱에서 연 수정 창이 떠 있는 동안 0.5초 타이머로 다른 앱의 저장을 따라간다(S249). 누르는 중인지 먼저 묻는다. */
    @Test
    void T_LIVE_102_editFollows() {
        AppData data = saved(task("보고서", d(16)).task());
        MainScreen home = home(data);
        other = () -> data.getBook().update(data.getBook().getTasks().get(0), task("리포트", d(16)).draft(), EditScope.ONLY_THIS);
        inWindow = w -> {
            JTextField title = parts(w, JTextField.class).stream().filter(f -> f.getText().equals("보고서")).findFirst().orElseThrow();
            calls.add(PaneText.changed(title) + " " + (busyAsked > 0));
        };
        button(home, "수정").doClick(0);
        assertEquals("리포트 true", calls.get(calls.size() - 1));
    }

    /** 켠 앱에서 연 시각 고치기 창도 0.5초 타이머로 다른 앱의 저장을 따라간다(S249). 누르는 중인지 먼저 묻는다. */
    @Test
    void T_LIVE_119_timeFollows() {
        AppData data = saved(task("보고서", d(16)).at("14:00").task());
        MainScreen home = home(data);
        other = () -> data.getBook().update(data.getBook().getTasks().get(0), task("보고서", d(16)).at("15:00").draft(), EditScope.ONLY_THIS);
        inWindow = w -> {
            JTextField start = parts(w, JTextField.class).stream().filter(f -> f.getText().equals("14:00")).findFirst().orElseThrow();
            calls.add(PaneText.changed(start) + " " + (busyAsked > 0));
        };
        button(home, "14:00~14:30").doClick(0);
        assertEquals("15:00 true", calls.get(calls.size() - 1));
    }

    /** 여러 칸의 글은 칸마다 한 줄이고, 이 앱이 그 칸을 또 저장하면 없어진다(S277, S417). */
    @Test
    void T_TWO_129_linesGoWhenSavedAgain() throws Exception {
        covering(MainScreen.class, "수정", task("가", d(16)).at("14:00"), task("가", d(16)).at("15:00").minutes(90), 120);
        assertEquals(List.of("시작 시각: 15:00을 16:00으로", "걸리는 시간: 90분을 120분으로", "[되돌리기]"), noteTexts());
        inWindow = w -> {
            spin(w, "16:00").setValue("18:00");
            button(w, "저장").doClick(0);
        };
        button(parts(root, MainScreen.class).get(0), "수정").doClick(0);
        assertEquals(List.of(), noteTexts());
        fileHas("16 18:00 120");
    }

    /** 새 기간 밖이라 넣지 않은 시각은 단추 없는 글이다(S298). */
    @Test
    void T_TWO_130_timeLeftWindow() throws Exception {
        covering(ScheduleScreen.class, "시각 정하기", task("가", d(16)), task("가", d(20)).period(d(20), d(22)), 30);
        assertEquals(List.of("다른 창에서 기간을 바꿔 시각을 넣지 않았어요"), noteTexts());
        fileHas("20 null 30");
    }

    /** 삭제 물음이 떠 있는 동안 0.5초 타이머가 글을 바꾸고(D-145) 짧은 글의 시간은 멈춰 있다. 닫으면 다시 간다(06 36번 T-SN-9). */
    @Test
    void tSn9DeleteWatch() {
        AppData data = saved(task("보고서", d(16)).task());
        MainScreen home = home(data);
        other = () -> data.getBook().getTasks().get(0).finish(d(16), 0, 0, null);
        whileAsked = pane -> calls.add(PaneText.changed(pane) + " " + notes.held());
        button(home, "삭제").doClick();
        assertEquals("'보고서'는 다른 창에서 끝낸 할 일이에요. 삭제할까요? true", calls.get(calls.size() - 1));
        assertFalse(notes.held());
    }

    /** 메뉴의 통계를 누를 때마다 주간 이번 주로 돌아간다(O1 잠정, stats-screen.md E-SPER-7, S9k E-MAIN-32). */
    @Test
    void eMain32MenuShowsThisWeek() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        StatsScreen stats = parts(root, StatsScreen.class).get(0);
        menu().get(3).doClick();
        stats.setMonthly(true);
        stats.step(-2);
        menu().get(0).doClick();
        String away = stats.period().from() + " " + stats.period().monthly();
        menu().get(3).doClick();
        String back = stats.period().from() + " " + stats.period().monthly();
        stats.step(1);
        menu().get(3).doClick();
        assertEquals("2026-09-01 true, 2026-11-16 false, 2026-11-16", away + ", " + back + ", " + stats.period().from());
    }

    /**
     * 일정관리 목록 줄의 연필, 휴지통, 시계 단추와 시간표의 두 번 누르기, 메뉴가 홈과 같은 함수를 부른다. 시계 단추로 연 창에서 저장하면
     * 일정이 바뀐다(docs/porting/schedule.md S5f E-SCH-18).
     */
    @Test
    void eSch18ScheduleWired() {
        AppData data = saved(task("과제", d(18)).task());
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        MainScreen home = parts(root, MainScreen.class).get(0);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        button(schedule, "수정").doClick();
        button(schedule, "삭제").doClick();
        button(schedule, "시각 정하기").doClick();
        parts(time.content(), JSpinner.class).get(0).setValue("14:00");
        button(time.content(), "저장").doClick();
        assertEquals(List.of("입력 창", "삭제 확인 '과제'를 삭제할까요?", "시각 창", "저장"), calls.subList(6, calls.size()));
        assertEquals("14:00", data.getBook().getTasks().get(0).getStartTime().toString());
        assertEquals(List.of(home.onEdit, home.onDelete, home.onTime), List.of(schedule.onEdit, schedule.onDelete, schedule.onTime));
    }

    /** 일정관리 "일정 추가"는 오늘(06 14번)로 입력 창을 연다. 넣은 말은 홈 말풍선에만 남고 일정관리는 힌트다(schedule.md S5g E-SCH-19). */
    @Test
    void eSch19ScheduleAdd() {
        AppData data = saved(task("과제", d(18)).task());
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        menu().get(1).doClick();
        button(schedule, "일정 추가").doClick();
        save("운동");
        assertEquals(List.of("입력 창", "저장"), calls.subList(6, calls.size()));
        assertEquals("운동 2026-11-16", data.getBook().getTasks().get(1).getTitle() + " " + data.getBook().getTasks().get(1).getDate());
        String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
        assertTrue(card.endsWith(", '운동' 넣었구나! 오늘 남은 일 1개야."), card);
        assertEquals(List.of("<html><div style='width:150px'>이번 주 남은 날의 시각 없는 할 일이 2개 있어. 자동 배치를 눌러 볼래?</div></html>"),
                parts(schedule, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.contains("150px")).toList());
    }

    private static final By PILL = new By(From.HOME_PILL, ListPlace.HOME);

    /** today에 일정 have로 연 앱의 홈 알약과 일정관리 시계 단추가 받는 여는 함수. */
    private TaskRows.TimeOpener opener(String today, Task... have) {
        Main.start(store(LoadResult.loaded(Apps.data(today, have)), false), folder, Apps.clock(today), shell, false);
        return parts(root, MainScreen.class).get(0).onTime;
    }

    /** 홈 17일의 기간 할 일과 끝낸 일의 알약은 동작을 불러도 창이 없고 일정 그대로다. 19일은 연다(06 T-EDIT-15의 부름 몫). */
    @Test
    void tEdit15PastPillNoWindow() {
        Task apply = task("지원서", d(16)).period(d(16), d(22)).task();
        Task toeic = task("토익", d(19)).done(d(19)).task();
        TaskRows.TimeOpener open = opener("2026-11-19T10:00", apply, toeic);
        open.open(apply, d(17), new JButton(), PILL);
        open.open(toeic, d(19), new JButton(), PILL);
        assertEquals(List.of(false, d(16), false), List.of(calls.contains("시각 창"), apply.getDate(), apply.timed()));
        open.open(apply, d(19), new JButton(), PILL);
        assertEquals("시각 창", calls.get(calls.size() - 1));
    }

    /** 마감이 지난 "11/16 Q" 줄의 단추 동작은 창을 연 날이 11-16이라 창이 뜨지 않고 Q는 그대로다(06 T-EDIT-42의 부름 몫). */
    @Test
    void tEdit42PastDueNoWindow() {
        Task q = task("Q", d(10)).period(d(10), d(16)).task();
        opener("2026-11-18T10:00", q);
        parts(root, ScheduleScreen.class).get(0).onTime.open(q, d(16), new JButton(), PILL);
        assertEquals(List.of(false, d(10), false), List.of(calls.contains("시각 창"), q.getDate(), q.timed()));
    }

    /**
     * 일정관리 "자동 배치"는 보이는 주의 결과 창을 연다. 적용하면 A, B가 09:00에 놓이고 시간표 맨 위가 08:00이다(06 T-TT-9의 잇기 몫,
     * auto-place-dialog.md E-APD-9). 진하게 보이기는 S5d의 showPlaced가 본다.
     */
    @Test
    void tTt9AutoPlaceWired() {
        Task a = task("A", d(18)).task();
        Task b = task("B", d(20)).minutes(60).task();
        Main.start(store(LoadResult.loaded(Apps.data("2026-11-18T09:00", a, b, task("C", d(24)).task())), false), folder,
                Apps.clock("2026-11-18T09:00"), shell, false);
        Snap.layOut(root, 1000, 680);
        menu().get(1).doClick();
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        button(schedule, ">").doClick();
        button(schedule, "자동 배치").doClick();
        String next = parts(autoPlace.content(), JLabel.class).get(0).getText();
        button(schedule, "<").doClick();
        button(schedule, "자동 배치").doClick();
        schedule.scrollTo(0);
        button(autoPlace.content(), "적용").doClick();
        assertEquals(List.of("11월 23일 09:00", "결과 창", "결과 창", "저장", "09:00", "09:00", 480),
                List.of(next.split("부터")[0], calls.get(6), calls.get(7), calls.get(8), a.getStartTime().toString(), b.getStartTime().toString(),
                        schedule.topMinute()));
    }

    /** 11-18 13:57에 have를 놓는 결과 창을 열고 떠 있는 동안 during을 한다. 닫힌 뒤 보이는 짧은 글이다. 떠 있는 동안에는 글이 없다. */
    private List<String> afterPlan(boolean failing, BiConsumer<AppData, Apps.Moving> during, Task... have) {
        Apps.Moving moving = new Apps.Moving("2026-11-18T13:57");
        AppData data = Apps.data(moving, have);
        Main.start(store(LoadResult.loaded(data), failing), folder, moving, shell, false);
        JRootPane pane = new JRootPane();
        pane.setContentPane(root);
        notes.on(pane);
        inPlan = () -> {
            during.accept(data, moving);
            assertEquals(1, pane.getLayeredPane().getComponentCount());
        };
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        schedule.openAutoPlace.accept(schedule.weekStart());
        assertFalse(notes.held());
        return Arrays.stream(pane.getLayeredPane().getComponentsInLayer(JLayeredPane.PALETTE_LAYER))
                .flatMap(n -> parts(n, JComponent.class).stream()).map(c -> c instanceof JLabel l ? l.getText() : c instanceof JButton ? "단추" : null)
                .filter(Objects::nonNull).toList();
    }

    /** 06 T-LIVE-47: 결과 창이 떠 있는 동안만 다른 앱의 저장을 본다(D-157). */
    @Test
    void tLive47WatchesWhileOpen() {
        List<Boolean> seen = new ArrayList<>();
        afterPlan(false, (data, moving) -> seen.add(autoPlace.watching()), task("통계 과제", d(18)).task());
        seen.add(autoPlace.watching());
        assertEquals(List.of(true, false), seen);
    }

    private void apply() {
        button(autoPlace.content(), "적용").doClick();
    }

    /** 06 T-AUTO-31: 놓을 일이 없어 닫히면 닫힌 뒤 까닭을 단추 없는 짧은 글로 보인다(D-150). 날이 바뀐 것은 앱 하나여도 같다(S343, S378). */
    @Test
    void tAuto31GoneNote() {
        Supplier<Task[]> two = () -> new Task[] {task("통계 과제", d(18)).id("통계").task(), task("자소서 초안", d(18)).id("자소").seq(2).task()};
        List<List<String>> got = new ArrayList<>();
        for (String at : List.of("2026-11-18T13:57", "2026-11-19T04:01")) {
            got.add(afterPlan(false, (data, moving) -> {
                moving.now = LocalDateTime.parse(at);
                data.getBook().delete(data.getBook().find("통계"), DeleteScope.ONLY_THIS);
                if (moving.now.getDayOfMonth() == 18) {
                    data.getBook().find("자소").finish(d(18), 0, 0, null);
                }
                apply();
            }, two.get()));
        }
        got.add(afterPlan(false, (data, moving) -> {
            moving.now = LocalDateTime.parse("2026-11-19T04:01");
            apply();
        }, two.get()));
        String day = "날이 바뀌어 놓을 할 일이 없어요";
        assertEquals(List.of(List.of("다른 창에서 지우거나 끝내서 놓을 할 일이 없어요"), List.of(day), List.of(day)), got);
    }

    /** 06 T-AUTO-32: 놓거나 취소하거나 새 표를 보이거나 저장하지 못한 때는 앞 판과 같이 글이 없다(D-150). */
    @Test
    void tAuto32NoNote() {
        Supplier<Task[]> two = () -> new Task[] {task("통계 과제", d(18)).id("통계").task(), task("자소서 초안", d(18)).id("자소").seq(2).task()};
        BiConsumer<AppData, Apps.Moving> placed = (data, moving) -> {
            apply();
            assertTrue(data.getBook().find("통계").timed());
        };
        BiConsumer<AppData, Apps.Moving> cancelled = (data, moving) -> {
            List.copyOf(data.getBook().getTasks()).forEach(t -> data.getBook().delete(t, DeleteScope.ONLY_THIS));
            button(autoPlace.content(), "취소").doClick();
        };
        BiConsumer<AppData, Apps.Moving> again = (data, moving) -> {
            data.getBook().delete(data.getBook().find("통계"), DeleteScope.ONLY_THIS);
            apply();
            assertFalse(button(autoPlace.content(), "적용").isEnabled());
            button(autoPlace.content(), "취소").doClick();
        };
        assertEquals(List.of(List.of(), List.of(), List.of(), List.of()), List.of(afterPlan(false, placed, two.get()),
                afterPlan(false, cancelled, two.get()), afterPlan(false, again, two.get()), afterPlan(true, (data, moving) -> apply(), two.get())));
        assertEquals("할 일 자동 배치 저장에 실패해서 바꾸기 전으로 돌렸어요.", calls.get(calls.size() - 1));
    }

    /**
     * #718 TH-3(D-122 C1): 14:55:00.8에 "자동 배치"를 누르고 펫의 고민 480ms 뒤(시계 0.5초 뒤 14:55:01.3) 창이 뜬다. 머리 글은 누른 때의
     * 14:55이다. 띄운 때로 셌다면 초가 있어 15:00이다(AutoPlacer.earliest).
     */
    @Test
    void th3PlanAtPress() {
        Instant[] wall = {LocalDateTime.of(2026, 11, 18, 14, 55, 0, 800_000_000).atZone(ZONE).toInstant()};
        Clock moving = new Clock() {
            public ZoneId getZone() { return ZONE; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return wall[0]; }
        };
        Main.start(store(LoadResult.loaded(Apps.data("2026-11-18T14:55:00.800", task("A", d(18)).task())), false), folder, moving, shell, false);
        menu().get(1).doClick();
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        long[] now = {0};
        Motion m = new Motion(() -> now[0], false);
        schedule.motion(m);
        schedule.showing = () -> true;
        schedule.active = () -> true;
        schedule.later = Runnable::run;
        button(schedule, "자동 배치").doClick();
        boolean waiting = autoPlace == null;
        wall[0] = wall[0].plusMillis(500);
        now[0] = 480_000_000L;
        m.tick();
        String head = parts(autoPlace.content(), JLabel.class).get(0).getText();
        assertEquals(List.of(true, "11월 18일 14:55"), List.of(waiting, head.split("부터")[0]));
    }

    /** 앱 창의 일정관리가 놓기와 되돌리기를 controller로 부른다(docs/porting/drag.md C2b E-MAIN-34). 물음은 TaskControllerTest가 본다. */
    @Test
    void eMain34PlaceWired() {
        Task hw = task("과제", d(17)).task();
        Main.start(store(LoadResult.loaded(Apps.data("2026-11-17T10:00", hw)), false), folder, Apps.clock("2026-11-17T10:00"), shell, false);
        ScheduleScreen schedule = parts(root, ScheduleScreen.class).get(0);
        String text = schedule.onPlace.place(hw, d(19), 14 * 60 + 7).text();
        List<Object> placed = List.of(hw.getDate(), hw.getStartTime().toString());
        schedule.onUndo.get();
        assertEquals(List.of("11/19 14:00~14:30에 놓았어요", List.of(d(19), "14:00"), d(17), false),
                List.of(text, placed, hw.getDate(), hw.timed()));
    }

    /** 앱 창의 홈과 설정 "예시 지우기"가 확인 창을 거쳐 controller를 부른다(docs/porting/examples.md C5c E-MAIN-35). 물음은 TaskControllerTest가 본다. */
    @Test
    void eMain35ClearSamplesWired() {
        AppData data = saved();
        Examples.fill(data);
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        MemoryUsageLog log = MemoryUsageLog.on(data, CLOCK);
        sampleButton(parts(root, MainScreen.class).get(0)).doClick();
        String kept = samplesShown();
        clearSamples = true;
        sampleButton(parts(root, SettingsScreen.class).get(0)).doClick();
        String asked = "예시 확인 예시 일정 21개를 지울까요? 새로 넣은 일정은 그대로 남아요.";
        assertEquals(List.of(asked, asked), calls.stream().filter(c -> c.startsWith("예시 확인")).toList());
        assertEquals(List.of("true true [예시 일정 21개가 남아 있어요]", "false false [예시 일정이 없어요]", 0),
                List.of(kept, samplesShown(), data.getBook().getTasks().size()));
        assertEquals(List.of(Map.of("prompt", "samples", "answer", "cancel"), Map.of("prompt", "samples", "answer", "yes")),
                log.without("seconds", "prompt_answered"));
    }

    /** 앱 창이 일마다 걸린 시간을 모으고 끝낼 때 남긴다(docs/data/events-g.md). */
    @Test
    void eventsOfPerf() {
        AppData data = saved();
        MemoryUsageLog log = new MemoryUsageLog();
        Main.start(null, store(LoadResult.loaded(data), false), folder, CLOCK, shell, false, new Usage(CLOCK, log, e -> {
            throw new AssertionError("기록하다 난 오류", e);
        }));
        parts(parts(root, MainScreen.class).get(0), RoundField.class).get(0).setText("과제");
        quitKey.run();
        assertEquals(List.of("save", "refresh_home", "refresh_schedule", "refresh_room", "stats", "refresh_settings", "quick_parse", "auto_place"),
                log.all("perf_summarized").stream().map(m -> m.get("op")).toList());
    }

    /** 앱 창의 홈 빠른 추가가 controller로 넣는다(docs/porting/quick-add.md C4a E-MAIN-36). 값과 경계는 QuickAddTest가 본다. */
    @Test
    void eMain36QuickAddWired() {
        AppData data = saved();
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        RoundField quick = parts(parts(root, MainScreen.class).get(0), RoundField.class).get(0);
        quick.setText("과제");
        quick.postActionEvent();
        Task made = data.getBook().getTasks().get(0);
        String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
        assertTrue(card.endsWith(", '과제' 넣었구나! 오늘 남은 일 1개야."), card);
        assertEquals(List.of("과제", d(16), 30, "", "저장"), List.of(made.getTitle(), made.getDate(), made.getDurationMinutes(),
                quick.getText(), calls.get(calls.size() - 1)));
    }

    /** 첫 실행 고르기 창도 앱의 Motion(움직임 줄이기 꺼짐)으로 누름이 움직이고 메인 창이 그 Motion 하나를 이어 쓴다(motion-spec 9.2절, QA D2). */
    @Test
    void firstRunPickUsesTheAppMotion() {
        run();
        Motion first = Press.motion();
        assertFalse(first.reduced());
        pick.examples.doClick();
        assertSame(first, Press.motion());
    }

    /** 06 T-SAVE-6의 앱 몫: 처음 알림을 받는 화면이 늘 오류를 내도 포인트와 경험치가 함께 바뀌고 오류 기록에 제목이 없다(D-128). */
    @Test
    void eMain37BrokenScreenLeavesOthersFresh() throws IOException {
        AppData data = Apps.data("2026-11-16T10:00", task("자소서 초안", d(16)).id("a").task());
        broken = true;
        data.onChange(() -> { throw new IllegalStateException("자소서 초안"); });
        DataStore store = store(LoadResult.loaded(data), false);
        Main.start(store, folder, CLOCK, shell, false);
        new RewardController(data, new AppController(data, store, t -> { })).complete(data.getBook().getTasks().get(0));
        String card = parts(root, PetCard.class).get(0).getAccessibleContext().getAccessibleDescription();
        assertTrue(card.contains("경험치 10 / 50") && card.contains("오늘 끝낸 일 1 / 1"), card);
        assertTrue(parts(root, StatCard.Value.class).stream().anyMatch(v -> v.getText().contains("보유 포인트 <b>10P")), "보유 포인트");
        String log = Files.readString(folder.resolve(ErrorLog.FILE));
        assertTrue(log.contains("java.lang.IllegalStateException\n  planningpet.app.MainStartTest."), log);
        assertFalse(log.contains("자소서"), log);
    }

    /** 알림을 받는 화면의 오류는 오류 기록과 사용 기록에 하나씩이다. */
    @Test
    void listenerErrorIsRecorded() throws IOException {
        AppData data = saved();
        MemoryUsageLog log = new MemoryUsageLog();
        broken = true;
        data.onChange(() -> { throw new IllegalStateException("자소서 초안"); });
        Main.start(null, store(LoadResult.loaded(data), false), folder, CLOCK, shell, false, new Usage(CLOCK, log));
        data.changed();
        assertEquals(List.of("listener", "java.lang.IllegalStateException"),
                List.of(log.only("app_error").get("source"), log.only("app_error").get("error_class")));
        assertTrue(Files.readString(folder.resolve(ErrorLog.FILE)).contains("IllegalStateException"));
        assertFalse(log.only("app_error").toString().contains("자소서"));
    }

    /** 잡히지 않은 오류는 적은 뒤 Java가 하던 대로 찍는다. 기록이 던져도 같다. */
    @Test
    void uncaughtErrorIsRecordedAndPrintedAsBefore() {
        MemoryUsageLog log = new MemoryUsageLog();
        Throwable error = new IllegalStateException("자소서 초안");
        PrintStream was = System.err;
        try {
            List<String> printed = new ArrayList<>();
            for (Usage usage : List.of(new Usage(CLOCK, log), new Usage(CLOCK, new BrokenUsageLog()), Usage.NONE)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                System.setErr(new PrintStream(out, true, StandardCharsets.UTF_8));
                Main.uncaught(usage).uncaughtException(Thread.currentThread(), error);
                printed.add(out.toString(StandardCharsets.UTF_8));
            }
            ByteArrayOutputStream java = new ByteArrayOutputStream();
            System.setErr(new PrintStream(java, true, StandardCharsets.UTF_8));
            new ThreadGroup("java").uncaughtException(Thread.currentThread(), error);
            assertEquals(Collections.nCopies(3, java.toString(StandardCharsets.UTF_8)), printed);
            assertTrue(printed.get(0).startsWith("Exception in thread"));
        } finally {
            System.setErr(was);
        }
        assertEquals("uncaught", log.only("app_error").get("source"));
    }

    /** #721: 홈 펫 카드, 나의 방의 방과 초상, 일정관리 펫, 캐릭터 창 큰 펫이 Main이 넘긴 앱의 Motion(window.motion()) 하나에 걸린다. */
    @Test
    void eMain25PetsShareAppMotion() {
        Main.start(store(LoadResult.loaded(saved()), false), folder, CLOCK, shell, false);
        parts(root, MainScreen.class).get(0).openCharacter.run();
        List<Object> clocks = new ArrayList<>();
        for (Component c : List.of(root, character.content())) {
            parts(c, JComponent.class).stream().map(p -> p.getClientProperty(Motion.class)).filter(m -> m != null).forEach(clocks::add);
        }
        assertEquals(List.of(5, 1), List.of(clocks.size(), new HashSet<>(clocks).size()));
    }

    /** 폴더의 파일을 다른 실행이 처음부터 시작한다. 오늘 할 일 "빵 사기"가 남는다. */
    private void startOver() throws IOException {
        SqliteDataStore other = new SqliteDataStore(folder, CLOCK);
        AppData d = other.load().data();
        new TaskController(d, new AppController(d, other, e -> { })).add(task("빵 사기", d(16)).draft(), o -> true);
        assertTrue(new TourController(d, new AppController(d, other, e -> { })).startOver());
    }

    /** 앱 창이 있는데 최신 값에 펫이 없으면 화면에 알리지 않고 앱 창을 버리고 첫 화면으로 간다. 다시 시작하면 남은 일정만 있다(D-153). */
    @Test
    void eMain42BackToFirstScreen() throws Exception {
        trayOn = true;
        run();
        pick.examples.doClick();
        startOver();
        calls.clear();
        JRootPane pane = new JRootPane();
        notes.on(pane);
        notes.show("다른 창에서 지운 할 일이에요");
        PickDialog first = pick;
        Tray old = tray;
        old.start();
        assertEquals(List.of(true, true), Trays.running(old));
        List<String> pressed = new ArrayList<>(List.of("아직 누르지 않음"));
        SwingUtilities.invokeAndWait(() -> { // 화면 스레드에서 눌러야 미룬 일이 누른 사건 뒤에 돈다.
            parts(root, JButton.class).stream().filter(b -> b.getText().startsWith("출석")).findFirst().orElseThrow().doClick();
            pressed.clear();
            pressed.addAll(calls);
        });
        assertEquals(List.of(), pressed);
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of("메인 창 버림", "Cmd+Q", "트레이", "타이머", "고르기 창"), calls);
        assertNotSame(first, pick);
        assertEquals(1, pane.getLayeredPane().getComponentCount()); // 버린 앱 창의 짧은 글은 없어진다(T-SN-12).
        assertEquals(List.of(false, false), Trays.running(old));
        calls.clear();
        signalled.run();
        tray.menu().get("열기").run();
        assertEquals(List.of("앞으로"), calls);
        calls.clear();
        pick.start.doClick();
        assertEquals(List.of("Cmd+Q", "트레이", "메인 창", "앞으로", "타이머"), calls);
        AppData read = new SqliteDataStore(folder, CLOCK).load().data();
        assertEquals(List.of(0, 1, List.of("빵 사기"), List.of("나비")), List.of(read.getPoints(), read.getStreak(),
                read.getBook().getTasks().stream().map(Task::getTitle).toList(),
                read.getPets().stream().map(PetState::getName).toList()));
    }

    /** 첫 화면을 닫으면 앱이 끝나고 다음에 켜면 --autostart여도 첫 화면이다. 트레이가 있다(D-153). */
    @Test
    void eMain43NoPetFileOpensFirstScreen() throws IOException {
        trayOn = true;
        run();
        pick.examples.doClick();
        startOver();
        for (boolean autostart : new boolean[] {false, true}) {
            calls.clear();
            Main.start(new SqliteDataStore(folder, CLOCK), folder, CLOCK, shell, autostart);
            assertEquals(List.of("Cmd+Q", "트레이", "타이머", "고르기 창"), calls);
            closed.run();
            assertEquals("끝내기 0", calls.get(calls.size() - 1));
        }
        assertEquals(List.of(), new SqliteDataStore(folder, CLOCK).load().data().getPets());
    }

    /** 고르기 창이 뜬 까닭(#790). 첫 실행, 켜져 있다가 처음부터 시작한 것, 켤 때 펫이 없는 파일이다. */
    @Test
    void eventsOfReason() throws Exception {
        assertEquals("first_run", reason(u -> Main.start(null, new SqliteDataStore(folder, CLOCK), folder, CLOCK, shell, false, u)));
        pick.examples.doClick();
        answer = 0;
        assertEquals("start_over", reason(u -> {
            Main.start(null, new SqliteDataStore(folder, CLOCK), folder, CLOCK, shell, false, u);
            tourEnd().doClick();
        }));
        AppData none = saved();
        none.clearPets();
        none.setActiveKind(null);
        assertEquals("reopened", reason(u -> Main.start(null, store(LoadResult.loaded(none), false), folder, CLOCK, shell, false, u)));
    }

    /** show가 받은 기록으로 켜서 뜬 고르기 창이 남기는 까닭. */
    private Object reason(Consumer<Usage> show) throws Exception {
        MemoryUsageLog log = new MemoryUsageLog();
        show.accept(new Usage(CLOCK, log, e -> {
            throw new AssertionError("기록하다 난 오류", e);
        }));
        SwingUtilities.invokeAndWait(() -> { });
        pick.shown(new Rectangle(9, 9), 1);
        return log.only("onboarding_shown").get("reason");
    }

    /** 30초 타이머의 기록에 창의 모습이 이어진다(docs/data/events-d.md). */
    @Test
    void eventsOfTray() throws Exception {
        trayOn = true;
        MemoryUsageLog log = new MemoryUsageLog();
        Usage usage = new Usage(CLOCK, log, e -> {
            throw new AssertionError("기록하다 난 오류", e);
        });
        AppData data = saved();
        data.getBook().add(Tasks.task("과제", data.today().plusDays(1)).at("15:00").draft());
        Main.start(null, store(LoadResult.loaded(data), false), folder, CLOCK, shell, false, usage);
        LocalDateTime at = data.today().plusDays(1).atTime(14, 55);
        asking = true;
        Trays.tick(tray, at);
        assertEquals(List.of(Map.of("visible", true, "modal", true, "days_jumped", 1L)), log.all("day_rolled"));
        Map<String, Object> shown = log.only("reminder_shown");
        assertEquals(List.of(true, true, true), List.of(shown.get("window_visible"), shown.get("window_active"), shown.get("tray_ok")));
    }

    /** "둘러보기 끝내기"에서 취소, 예시만 지우기, 처음부터 시작하기(D-153). */
    @Test
    void eMain44EndTour() throws Exception {
        run();
        pick.examples.doClick();
        calls.clear();
        tourEnd().doClick();
        String asked = "끝내기 물음 처음부터 시작하면 예시와 나비가 사라져요. / 예시만 지우고 나비와 계속하기";
        assertEquals(List.of(asked), calls);
        answer = 0;
        tourEnd().doClick();
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of(asked, asked, "메인 창 버림", "Cmd+Q", "트레이", "타이머", "고르기 창"), calls);
        assertEquals(List.of(), new SqliteDataStore(folder, CLOCK).load().data().getPets());
        pick.examples.doClick();
        assertEquals("false false true", tourShown());
        answer = 1;
        calls.clear();
        tourEnd().doClick();
        assertEquals(List.of(asked, "false true false"), List.of(String.join(",", calls), tourShown()));
        AppData read = new SqliteDataStore(folder, CLOCK).load().data();
        assertEquals(List.of(0, 1), List.of(read.getBook().getTasks().size(), read.getPets().size()));
    }

    /** 다음 날에는 단추가 없고 남은 예시의 홈 띠와 설정 줄이 다시 있다(S496). */
    @Test
    void eMain45DayAfterTour() throws IOException {
        AppData data = saved();
        Examples.fill(data);
        data.setTourDay(LocalDate.of(2026, 11, 15));
        Main.start(store(LoadResult.loaded(data), false), folder, CLOCK, shell, false);
        assertEquals("true true false", tourShown());
        data.setTourDay(LocalDate.of(2026, 11, 16));
        data.changed();
        assertEquals("false false true", tourShown());
    }
}
