package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.PerfEvents.Op;
import planningpet.app.model.WindowEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.usage.MemoryUsageLog;

/** 06 23번과 docs/porting/app-window.md 2절의 E-DAYW 경계. 시계는 tick이 옮기고, 고양이 "나비"가 있다. */
class DayWatcherTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private LocalDateTime now;
    private AppData data;
    private AppController app;
    private DayWatcher watcher;
    private int heard;
    private boolean failing;

    /** at에 앱을 만든다. 마지막으로 연 날은 last, 연속 접속은 1일이다. */
    void start(LocalDateTime at, LocalDate last) {
        now = at;
        data = new AppData(new Clock() {
            public ZoneId getZone() { return ZONE; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return now.atZone(ZONE).toInstant(); }
        });
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.CAT);
        data.setLastOpenDay(last);
        data.setStreak(1);
        app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) throws IOException {
                if (failing) {
                    throw new IOException("디스크가 찼다");
                }
            }
        }, e -> { });
        watcher = new DayWatcher(data, app);
        data.onChange(() -> heard++);
    }

    /** 시계를 at으로 옮기고 확인한다. */
    void tick(LocalDateTime at) {
        now = at;
        watcher.tick(at);
    }

    /** 11-17에 연 6일째 앱의 11-18 04:01에 세는 저장이 실패한다(S316). */
    private void miss() {
        start(t(18, 3, 59, 40), d(17));
        data.setStreak(6);
        app.onWindowShown();
        failing = true;
        tick(t(18, 4, 1, 0));
        visits(17, 6);
    }

    private void visits(int lastDay, int streak) {
        assertEquals(List.of(d(lastDay), streak), List.of(data.getLastOpenDay(), data.getStreak()));
    }

    private void next(int day, boolean fails) {
        failing = fails;
        tick(t(day, 4, 1, 0));
    }

    @Test
    void T_VIS_6_nextSaveCountsMissedDay() {
        miss();
        failing = false;
        heard = 0;
        app.change("할 일 추가", () -> { });
        visits(18, 7);
        assertEquals(1, heard);
        next(19, false);
        visits(19, 8);
    }

    @Test
    void T_VIS_6_missedDaysCountTogether() {
        miss();
        next(19, false);
        visits(19, 8);
        miss();
        next(19, true);
        next(20, false);
        visits(20, 9);
        next(21, false);
        visits(21, 10);
    }

    @Test
    void E_BRF_7_failAgainAndReopen() {
        miss();
        app.change("할 일 추가", () -> { });
        visits(17, 6);
        next(19, false);
        visits(19, 8);
        miss();
        app.onClose(true);
        failing = false;
        app.getBubble().say("");
        app.onWindowShown();
        visits(18, 7);
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", app.getBubble().getLine());
    }

    static LocalDateTime t(int day, int hour, int minute, int second) {
        return LocalDateTime.of(2026, 11, day, hour, minute, second);
    }

    static LocalDate d(int day) { return LocalDate.of(2026, 11, day); }

    @Test
    void T_DAYW_1_onceAfterFour() {
        start(t(17, 3, 59, 40), d(16));
        tick(t(17, 4, 0, 10));
        assertEquals(1, heard);
        tick(t(17, 4, 0, 40));
        assertEquals(1, heard);
    }

    @Test
    void T_DAYW_2_shownWindowBriefs() {
        start(t(17, 3, 59, 40), d(16));
        app.onWindowShown();
        heard = 0;
        tick(t(17, 4, 0, 10));
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", app.getBubble().getLine());
        assertEquals(d(17), data.getLastOpenDay());
        assertEquals(2, data.getStreak());
        assertEquals(1, heard);
    }

    @Test
    void T_DAYW_3_hiddenWindowWaits() {
        start(t(17, 3, 59, 40), d(16));
        tick(t(17, 4, 0, 10));
        assertEquals("", app.getBubble().getLine());
        assertEquals(d(16), data.getLastOpenDay());
        app.onWindowShown();
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", app.getBubble().getLine());
        assertEquals(2, data.getStreak());
    }

    @Test
    void T_DAYW_5_wakeAfterSleep() {
        start(t(16, 23, 0, 0), d(16));
        tick(t(18, 10, 0, 0));
        tick(t(18, 10, 0, 0));
        assertEquals(1, heard);
    }

    @Test
    void E_DAYW_1_sameDay() {
        start(t(16, 10, 0, 0), d(16));
        tick(t(16, 10, 0, 0));
        assertEquals(0, heard);
    }

    @Test
    void E_DAYW_2_midnight() {
        start(t(16, 23, 59, 50), d(16));
        tick(t(17, 0, 0, 20));
        assertEquals(0, heard);
    }

    @Test
    void E_DAYW_3_clockBackBeforeFour() {
        start(t(17, 4, 0, 10), d(17));
        app.onWindowShown();
        heard = 0;
        tick(t(17, 3, 59, 50));
        assertEquals(1, heard);
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", app.getBubble().getLine());
        assertEquals(d(16), data.getLastOpenDay());
        assertEquals(1, data.getStreak());
    }

    /** 날이 바뀌면 걸린 시간을 요약할 차례에 넣는다. 같은 날에는 넣지 않는다. */
    @Test
    void dayRolledMakesTheSummariesDue() {
        start(t(16, 23, 0, 0), d(16));
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.perf().add(Op.STATS, 1);
        tick(t(17, 3, 59, 59));
        app.perf().next();
        assertEquals(List.of(), log.all("perf_summarized"));
        tick(t(17, 4, 0, 0));
        app.perf().next();
        assertEquals("stats", log.only("perf_summarized").get("op"));
    }

    /** 날 바뀜의 기록. 브리핑보다 먼저 남고 같은 날에는 남지 않는다. */
    @Test
    void dayRolledIsRecorded() {
        start(t(16, 23, 0, 0), d(16));
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        tick(t(17, 3, 59, 59));
        assertEquals(List.of(), log.all("day_rolled"));
        app.onWindowShown();
        tick(t(17, 4, 0, 0));
        app.setSeen(() -> new WindowEvents.Seen(false, true, true, true));
        tick(t(17, 4, 0, 30));
        tick(t(20, 9, 0, 0));
        tick(t(19, 9, 0, 0));
        assertEquals(List.of(Map.of("visible", true, "modal", false, "days_jumped", 1L), Map.of("visible", false, "modal", true, "days_jumped", 3L),
                Map.of("visible", false, "modal", true, "days_jumped", -1L)), log.all("day_rolled"));
    }
}
