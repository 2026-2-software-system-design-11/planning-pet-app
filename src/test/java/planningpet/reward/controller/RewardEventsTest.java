package planningpet.reward.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.store.SqliteDataStore;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.usage.MemoryUsageLog;

/** 끝내기, 체크 풀기, 출석의 사용 기록(docs/data/events-d.md, events-e.md). */
class RewardEventsTest {
    private enum Filter { DUE_SOON }

    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final Task timed = task("운동", d(18)).at("11:00").minutes(45).task();
    private final Task period = task("지원서", d(16)).seq(2).period(d(16), d(17)).task();
    private final AppData data = Apps.data((Clock) clock, timed, period, task("빨래", d(18)).seq(3).task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, clock);
    private final RewardController reward = new RewardController(data, new AppController(data, store, e -> { }));

    private Map<String, Object> last(String name) {
        Map<String, Object> out = new TreeMap<>(log.all(name).get(log.all(name).size() - 1));
        out.remove("task_ref");
        return out;
    }

    @Test
    void completed() {
        reward.complete(timed, ListPlace.TIMETABLE, null);
        Map<String, Object> want = new TreeMap<>(Map.of("list", "timetable", "kind", "task", "category", "other", "is_sample", false,
                "is_period", false, "is_series", false, "date_offset_days", 0L, "minutes_from_planned_end", -105L, "minutes", 45L));
        want.putAll(Map.of("rewarded", true, "points", 10L, "balance_after", 10L, "reward_count_today", 1L, "pet_kind", "cat",
                "level_after", 1L, "level_up", false, "stage_up", false, "today_left", 1L));
        assertEquals(want, last("task_completed"));
        reward.complete(period, ListPlace.HOME, Filter.DUE_SOON);
        Map<String, Object> got = last("task_completed");
        assertEquals(List.of("home", "due_soon", true, -1L, 20L, 1L), List.of(got.get("list"), got.get("filter"), got.get("is_period"),
                got.get("due_offset_days"), got.get("balance_after"), got.get("today_left")));
        assertEquals(false, got.containsKey("date_offset_days") || got.containsKey("minutes_from_planned_end"));
    }

    /** 바뀐 것이 없거나 저장에 실패하면 없다. */
    @Test
    void notSaved() {
        reward.complete(timed, ListPlace.HOME, null);
        reward.complete(timed, ListPlace.HOME, null);
        reward.uncomplete(period, ListPlace.HOME);
        reward.attend(Filter.DUE_SOON);
        reward.attend(Filter.DUE_SOON);
        store.failing = true;
        reward.complete(period, ListPlace.HOME, null);
        reward.uncomplete(timed, ListPlace.HOME);
        assertEquals(List.of("task_completed", "attended", "save_failed", "save_failed"),
                log.names().stream().filter(n -> !n.equals("pet_spoke")).toList());
        assertEquals(List.of("completed", "attended"), log.all("pet_spoke").stream().map(m -> m.get("situation")).toList());
        assertEquals(Map.of("screen", "due_soon", "points", 20L, "balance_after", 30L), log.only("attended"));
    }

    /** 출석은 저장에 실패하면 없고 다시 눌러 저장되면 한 건이다. */
    @Test
    void attendNotSaved() {
        store.failing = true;
        reward.attend(Filter.DUE_SOON);
        assertEquals(List.of("save_failed"), log.names());
        store.failing = false;
        reward.attend(Filter.DUE_SOON);
        assertEquals(20L, log.only("attended").get("balance_after"));
    }

    /** 이 실행에서 끝낸 뒤의 초와 다음 앱 날짜에 푼 것을 가른다. 다른 실행에서 끝낸 일은 초가 없다. */
    @Test
    void uncompleted() {
        reward.complete(timed, ListPlace.HOME, null);
        clock.now = clock.now.plusSeconds(40);
        reward.uncomplete(timed, ListPlace.SCHEDULE_LIST);
        assertEquals(Map.of("is_sample", false, "list", "schedule_list", "seconds_since_done", 40L, "points_back", 10L, "balance_after", 0L,
                "level_down", false, "same_day", true), last("task_uncompleted"));
        timed.finish(LocalDate.of(2026, 11, 17), 10, 10, null);
        reward.uncomplete(timed, ListPlace.HOME);
        assertEquals(Map.of("is_sample", false, "list", "home", "points_back", 10L, "balance_after", -10L, "level_down", false, "same_day", false),
                last("task_uncompleted"));
    }

    /** 이 앱이 끝낸 일을 다른 앱이 풀고 다시 끝냈으면 이 앱이 끝낸 것이 아니라 초가 없다. */
    @Test
    void doneAgainByOther(@TempDir Path folder) throws IOException {
        SqliteDataStore one = new SqliteDataStore(folder, clock);
        one.save(Apps.data((Clock) clock, task("운동", d(18)).task()));
        AppData mine = one.load().data();
        MemoryUsageLog seen = MemoryUsageLog.on(mine, clock);
        AppController app = new AppController(mine, one, e -> { });
        RewardController a = new RewardController(mine, app);
        SqliteDataStore two = new SqliteDataStore(folder, clock);
        AppData theirs = two.load().data();
        RewardController b = new RewardController(theirs, new AppController(theirs, two, e -> { }));
        a.complete(mine.getBook().find("운동"), ListPlace.HOME, null);
        b.uncomplete(theirs.getBook().find("운동"), ListPlace.HOME);
        app.refresh();
        b.complete(theirs.getBook().find("운동"), ListPlace.HOME, null);
        a.uncomplete(mine.getBook().find("운동"), ListPlace.HOME);
        assertEquals(false, seen.only("task_uncompleted").containsKey("seconds_since_done"));
    }
}
