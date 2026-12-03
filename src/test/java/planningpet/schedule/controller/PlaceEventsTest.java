package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.TourController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.MemoryStore;
import planningpet.app.store.SqliteDataStore;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/** 끌어 놓기의 결과와 되돌리기의 사용 기록(docs/data/events-d.md). */
class PlaceEventsTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final Task wash = task("빨래", d(19)).task();
    private AppData data;
    private MemoryUsageLog log;
    private TaskController tasks;
    private AppController app;

    private void open(DataStore to, AppData from) {
        data = from;
        log = MemoryUsageLog.on(data, clock);
        app = new AppController(data, to, e -> { });
        tasks = new TaskController(data, app);
    }

    private String drop(Task t, int day, int minute) {
        return String.valueOf(tasks.placeAt(t, d(day), minute, o -> false, () -> EditScope.ONLY_THIS).drop()).toLowerCase();
    }

    @Test
    void drops() {
        Task paper = task("지원서", d(18)).seq(2).minutes(60).period(d(18), d(20)).task();
        Task late = task("과제", d(10)).seq(3).period(d(10), d(17)).task();
        Task copy = task("단어", d(19)).seq(4).series("S", Repeat.DAILY).task();
        open(store, Apps.data((Clock) clock, wash, paper, late, copy, task("운동", d(19)).seq(5).at("11:00").task()));
        assertEquals(List.of("past_day", "out_of_period", "past_due", "overlap_cancel", "placed"),
                List.of(drop(wash, 17, 600), drop(paper, 21, 600), drop(late, 19, 600), drop(wash, 19, 660), drop(wash, 19, 840)));
        assertEquals("scope_cancel", String.valueOf(tasks.placeAt(copy, d(19), 900, o -> true, () -> null).drop()).toLowerCase());
        assertEquals("pulled_up", drop(paper, 19, 27 * 60 + 40));
        new RewardController(data, app).complete(copy);
        assertEquals("done", drop(copy, 20, 600));
        tasks.delete(paper, DeleteScope.ONLY_THIS);
        assertEquals("gone", drop(paper, 19, 600));
        store.failing = true;
        assertEquals("save_failed", drop(wash, 20, 600));
    }

    /** 누름마다 하나다. 놓은 뒤의 초와 돌린 수를 적고, 저장에 실패하면 누름만 남는다. */
    @Test
    void undone() {
        open(store, Apps.data((Clock) clock, wash));
        drop(wash, 20, 600);
        clock.now = clock.now.plusSeconds(7);
        tasks.undoPlace();
        assertEquals(List.of("task_updated", "note_acted", "task_updated", "place_undone"), log.names());
        assertEquals(Map.of("task_ref", Ref.task("빨래"), "undone_count", 1L, "seconds_after", 7L), log.only("place_undone"));
        assertEquals(Map.of("kind", "place_undo"), log.only("note_acted"));
        tasks.undoPlace();
        assertEquals(4, log.names().size());
        drop(wash, 20, 600);
        drop(wash, 20, 600);
        store.failing = true;
        tasks.undoPlace();
        assertEquals(List.of("task_updated", "note_acted", "save_failed"), log.names().subList(4, 7));
    }

    /** 다른 앱이 처음부터 시작해 없어진 예시는 놓은 것이 아니라 지워진 것이다(D-153). 앞의 값을 보이는 동안이다. */
    @Test
    void startedOver(@TempDir Path folder) throws IOException {
        SqliteDataStore one = new SqliteDataStore(folder, clock);
        AppData first = Apps.data((Clock) clock, wash);
        first.setSamples(Set.of("빨래"), Map.of());
        first.setTourDay(d(18));
        one.save(first);
        AppData other = one.load().data();
        SqliteDataStore two = new SqliteDataStore(folder, clock);
        open(two, two.load().data());
        app.setEnded(latest -> { });
        new TourController(other, new AppController(other, one, e -> { })).startOver();
        assertEquals("gone", drop(data.getBook().find("빨래"), 20, 600));
        assertEquals(List.of(), log.all("task_updated"));
    }

    /** 다른 앱의 값을 덮은 저장의 되돌리기. 되돌린 뒤에 다시 부르면 남지 않는다. */
    @Test
    void covered(@TempDir Path folder) throws IOException {
        SqliteDataStore one = new SqliteDataStore(folder, Apps.clock("2026-11-18T10:00"));
        one.save(Apps.data("2026-11-18T10:00", task("운동", d(19)).at("11:00").task()));
        AppData other = one.load().data();
        SqliteDataStore two = new SqliteDataStore(folder, Apps.clock("2026-11-18T10:00"));
        open(two, two.load().data());
        List<Covered> covered = new ArrayList<>();
        tasks.setOnCovered(covered::add);
        Task mine = data.getBook().find("운동");
        TaskDraft opened = TaskDraft.of(mine, d(18));
        Task theirs = other.getBook().find("운동");
        new TaskController(other, new AppController(other, one, e -> { })).update(theirs, opened, opened.at(LocalTime.of(13, 0)), o -> true, () -> null);
        tasks.update(mine, opened, opened.at(LocalTime.of(15, 0)), o -> true, () -> null);
        tasks.add(task("수업", d(19)).at("13:00").draft(), o -> true);
        tasks.undoCovered(covered.get(0), o -> false);
        assertEquals(List.of(), log.all("covered_undone"));
        tasks.undoCovered(covered.get(0), o -> true);
        tasks.undoCovered(covered.get(0), o -> true);
        assertEquals(Map.of("task_ref", Ref.task("운동"), "count", 1L, "overlap_again", true), log.only("covered_undone"));
        assertEquals(2, log.all("note_acted").size());
    }
}
