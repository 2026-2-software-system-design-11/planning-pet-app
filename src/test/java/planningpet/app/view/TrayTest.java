package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.controller.DayWatcher;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.home.view.CalendarPanel;
import planningpet.home.view.MainScreen;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;

/** docs/porting/app-window.md 2절의 E-TRAY-1과 docs/porting/tray.md 2절. 타이머를 켜지 않고 한 번 돈 것처럼 부른다. */
@ExtendWith(ThemeOn.class)
class TrayTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final LocalDateTime AT_1450 = LocalDateTime.of(2026, 11, 16, 14, 50);
    private static final String ALERT = "플래닝펫 통계 과제 10분 뒤 시작";
    private int heard;
    /** 운영체제 알림과 창 앞으로 가져오기의 차례. */
    private final List<String> got = new ArrayList<>();
    private AppData data;
    private AppController app;
    private AppWindow window;
    private MainScreen home;
    private Tray tray;

    static Clock at(LocalDateTime time) {
        return Clock.fixed(time.atZone(ZONE).toInstant(), ZONE);
    }

    /** 지금 11-16 14:50, tasks가 든 앱. 창 틀에 홈과 일정관리를 넣는다. */
    private void open(Task... tasks) {
        open(Apps.clock("2026-11-16T14:50"), tasks);
    }

    private void open(Clock clock, Task... tasks) {
        data = Apps.data(clock, tasks);
        app = new AppController(data, new MemoryStore(), e -> { });
        window = new AppWindow(data, app);
        home = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));
        window.watch(home::refresh);
        window.addScreen("홈", "", home);
        window.addScreen("일정관리", "", new JPanel());
        tray = new Tray(app, new DayWatcher(data, app), clock, window, home, () -> got.add("앞으로"));
        tray.notify = (title, text) -> got.add(title + " " + text);
    }

    /** 11-16 15:00 할 일 "통계 과제". */
    private static Task stats() {
        return Tasks.task("통계 과제", Tasks.d(16)).at("15:00").task();
    }

    /** c 안의 홈 달력. */
    private static CalendarPanel calendar(Container c) {
        for (Component k : c.getComponents()) {
            CalendarPanel p = k instanceof CalendarPanel found ? found : k instanceof Container n ? calendar(n) : null;
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    @Test
    void E_TRAY_1_everyThirtySecondsTicksNow() {
        AppData data = new AppData(at(LocalDateTime.of(2026, 11, 16, 10, 0)));
        AppController app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) { }
        }, e -> { });
        DayWatcher watcher = new DayWatcher(data, app);
        data.onChange(() -> heard++);
        Tray tray = new Tray(app, watcher, at(LocalDateTime.of(2026, 11, 17, 4, 0, 10)), null, null, () -> { });
        assertEquals(30_000, tray.timer().getDelay());
        assertTrue(tray.timer().isRepeats());
        tray.timer().getActionListeners()[0].actionPerformed(null);
        assertEquals(1, heard);
    }

    /** now로 옮기는 시계. */
    private LocalDateTime now;

    private Clock moving(String at) {
        now = LocalDateTime.parse(at);
        return new Clock() {
            public ZoneId getZone() { return ZONE; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return now.atZone(ZONE).toInstant(); }
        };
    }

    /** at에 timer가 한 번 돈다. */
    private void fire(Timer timer, String at) {
        now = LocalDateTime.parse(at);
        timer.getActionListeners()[0].actionPerformed(null);
    }

    @Test
    void E_TRAY_10_dayWithinOneSecond() {
        for (boolean shown : new boolean[] {true, false}) {
            open(moving("2026-11-16T23:00"));
            data.setLastOpenDay(Tasks.d(16));
            data.setStreak(1);
            if (shown) {
                app.onWindowShown();
            }
            assertEquals(List.of(500, true), List.of(tray.dayTimer().getDelay(), tray.dayTimer().isRepeats()));
            heard = 0;
            data.onChange(() -> heard++);
            fire(tray.dayTimer(), "2026-11-17T03:59:59.900");
            assertEquals(0, heard);
            fire(tray.dayTimer(), "2026-11-17T04:00:00.400");
            assertEquals(1, heard);
            fire(tray.dayTimer(), "2026-11-17T04:00:00.900");
            fire(tray.timer(), "2026-11-17T04:00:10");
            assertEquals(List.of(1, shown ? 2 : 1, shown), List.of(heard, data.getStreak(), !app.getBubble().getLine().isEmpty()));
        }
    }

    @Test
    void E_TRAY_10_noAlertsFromDayTimer() {
        open(stats());
        tray.dayTimer().getActionListeners()[0].actionPerformed(null);
        assertEquals(List.of(), got);
        tray.start();
        assertEquals(List.of(true, true), List.of(tray.timer().isRunning(), tray.dayTimer().isRunning()));
        tray.timer().stop();
        tray.dayTimer().stop();
    }

    @Test
    void E_TRAY_11_wakeAfterSleep() {
        open(moving("2026-11-16T23:00"));
        app.onWindowShown();
        heard = 0;
        data.onChange(() -> heard++);
        fire(tray.dayTimer(), "2026-11-18T09:00");
        assertEquals(List.of(1, Tasks.d(18)), List.of(heard, calendar(home).selected()));
        try (Input.Dirty d = Input.dirty()) {
            fire(tray.dayTimer(), "2026-11-18T09:00:00.500");
            assertEquals(List.of(), d.who());
        }
        assertEquals(1, heard);
    }

    @Test
    void E_TRAY_9_onTickAfterDayChange() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 17, 4, 0, 10);
        AppData before = new AppData(at(now.minusHours(1)));
        AppController app = new AppController(before, new MemoryStore(), e -> { });
        Tray tray = new Tray(app, new DayWatcher(before, app), at(now), null, null, () -> { });
        before.onChange(() -> got.add("날 바뀜"));
        tray.onTick = t -> got.add("확인 " + t);
        tray.timer().getActionListeners()[0].actionPerformed(null);
        assertEquals(List.of("날 바뀜", "확인 2026-11-17T04:00:10"), got);
    }

    @Test
    void E_TRAY_2_alertOnce() {
        open(stats());
        tray.tick(AT_1450);
        tray.tick(AT_1450.plusSeconds(30));
        assertEquals(List.of(ALERT), got);
    }

    @Test
    void E_TRAY_3_alertClickPicksDayAtHome() {
        open(stats());
        home.showDay(Tasks.d(32));
        window.show("일정관리");
        tray.tick(AT_1450);
        tray.clicked();
        assertEquals(List.of(ALERT, "앞으로"), got);
        assertEquals(List.of("홈", Tasks.d(16), Tasks.d(16)), List.of(window.current(), calendar(home).selected(), data.getLastOpenDay()));
    }

    /** 알림 뒤 첫 사건이 홈을 연 것을 어림으로 기록하고 다음 사건은 아니다(#795). */
    @Test
    void eventsOfAlertClick() {
        open(stats());
        MemoryUsageLog log = MemoryUsageLog.on(data, at(AT_1450));
        window.show("일정관리");
        tray.clicked();
        tray.tick(AT_1450);
        tray.clicked();
        tray.clicked();
        assertEquals(Map.of("screen", "home", "prev_screen", "schedule", "via", "notification_guess", "quick_text_left", false),
                log.only("screen_viewed"));
    }

    @Test
    void E_TRAY_4_nextDayStartPicksTaskDate() {
        open(Tasks.task("야식", Tasks.d(16)).at("00:30").nextDay().task());
        home.showDay(Tasks.d(17));
        tray.tick(LocalDateTime.of(2026, 11, 17, 0, 20));
        tray.clicked();
        assertEquals(List.of("플래닝펫 야식 10분 뒤 시작", "앞으로"), got);
        assertEquals(Tasks.d(16), calendar(home).selected());
    }

    @Test
    void E_TRAY_5_secondEventOpens() {
        open(stats());
        tray.tick(AT_1450);
        tray.clicked();
        window.show("일정관리");
        tray.clicked();
        assertEquals(List.of(ALERT, "앞으로", "앞으로"), got);
        assertEquals(List.of("일정관리", Tasks.d(16)), List.of(window.current(), calendar(home).selected()));
    }

    @Test
    void E_TRAY_6_noticeClearsAlertDay() {
        open(stats());
        window.show("일정관리");
        tray.tick(AT_1450);
        tray.notice();
        tray.clicked();
        assertEquals(List.of(ALERT, "플래닝펫 플래닝펫은 트레이에서 계속 알림을 보내요", "앞으로"), got);
        assertEquals("일정관리", window.current());
    }

    @Test
    void E_TRAY_7_menuOpensAndQuits() {
        open();
        app.setQuit(() -> got.add("끝냄"));
        assertEquals(List.of("열기", "끝내기"), List.copyOf(tray.menu().keySet()));
        tray.menu().get("열기").run();
        assertEquals(List.of(List.of("앞으로"), Tasks.d(16)), List.of(List.copyOf(got), data.getLastOpenDay()));
        tray.menu().get("끝내기").run();
        assertEquals(List.of("앞으로", "끝냄"), got);
    }

    /** 첫 화면의 트레이가 같은 아이콘을 이어받는다. 알림이 오고, 열기와 알림 누르기는 창을 앞으로만 가져온다(S524). 다시 시작하면 또 이어받는다. */
    @Test
    void E_TRAY_12_firstScreenKeepsIcon() {
        open(stats());
        Map<String, Runnable> icon = tray.attach((title, text) -> got.add(title + " " + text));
        AppData left = data.copy();
        left.clearPets();
        AppController next = new AppController(left, new MemoryStore(), e -> { });
        Tray first = new Tray(next, Apps.clock("2026-11-16T14:50"), () -> got.add("첫 화면 앞으로"));
        assertTrue(first.takeOver(tray));
        first.tick(AT_1450);
        icon.get(Tray.CLICK).run();
        icon.get("열기").run();
        assertEquals(List.of(ALERT, "첫 화면 앞으로", "첫 화면 앞으로"), got);
        assertEquals("", next.getBubble().getLine());
        int[] quit = {0};
        next.setQuit(() -> quit[0]++);
        icon.get("끝내기").run();
        assertEquals(1, quit[0]);
        got.clear();
        assertTrue(tray.takeOver(first));
        icon.get("열기").run();
        assertEquals(List.of("앞으로"), got);
    }

    /** 켜 둔 채 돌아온 첫 화면은 앞서 보낸 알림을 다시 보내지 않는다. 아이콘을 달지 못했으면 이어받을 것이 없다. */
    @Test
    void E_TRAY_13_alertNotRepeated() {
        open(stats());
        tray.tick(AT_1450);
        AppController next = new AppController(data.copy(), new MemoryStore(), e -> { });
        next.keepSent(app);
        Tray first = new Tray(next, Apps.clock("2026-11-16T14:50"), () -> { });
        assertFalse(first.takeOver(tray));
        first.notify = tray.notify;
        first.tick(AT_1450.plusSeconds(30));
        assertEquals(List.of(ALERT), got);
    }

    @Test
    void E_TRAY_14_timers() {
        open();
        Tray first = new Tray(app, Apps.clock("2026-11-16T14:50"), () -> { });
        first.start();
        assertEquals(List.of(true, false), List.of(first.timer().isRunning(), first.dayTimer().isRunning()));
        tray.start();
        for (Tray t : List.of(first, tray)) {
            t.stop();
            assertEquals(List.of(false, false), List.of(t.timer().isRunning(), t.dayTimer().isRunning()));
        }
    }

    /** 일정 알림 뒤 첫 사건은 알림으로, 날 바뀜은 사람이 한 일이 아닌 것으로 적는다. */
    @Test
    void shownIsRecordedAfterAlertAndDayRoll() {
        open(moving("2026-11-16T14:50"), stats());
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        tray.tick(now);
        tray.clicked();
        tray.clicked();
        fire(tray.dayTimer(), "2026-11-17T04:00:00.400");
        assertEquals(List.of("notification_guess", "tray_icon", "day_roll"),
                log.all("window_shown").stream().map(p -> p.get("trigger")).toList());
    }
}
