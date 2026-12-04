package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.app.model.MemoryStore;
import planningpet.schedule.controller.TaskController.SamplePlace;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.TaskEvents.Via;
import planningpet.schedule.model.TaskEvents.Way;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/** 일정을 고치고 지운 것의 사용 기록(docs/data/events-d.md). */
class TaskUpdatedTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final Task walk = task("운동", d(19)).at("11:00").task();
    private final Task[] copies = {word(18), word(19), word(20)};
    private final AppData data = Apps.data((Clock) clock, walk, copies[0], copies[1], copies[2], task("빨래", d(19)).seq(5).task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, clock);
    private final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));

    private static Task word(int day) {
        return task("단어", d(day)).id("w" + day).seq(day).at("21:00").series("S", Repeat.DAILY).task();
    }

    private static TaskDraft draft(Task t) {
        return TaskDraft.of(t, d(18));
    }

    private static List<Object> of(Map<String, Object> got, String... keys) {
        return List.of(keys).stream().map(k -> got.getOrDefault(k, "없음")).toList();
    }

    @Test
    void dialog() {
        Ref ref = Ref.fresh(Ref.Kind.DIALOG);
        TaskDraft next = task("운동", d(20)).at("09:30").minutes(60).draft();
        tasks.update(walk, draft(walk), next, o -> true, () -> null, new Way(Via.DIALOG, ref, new By(From.PENCIL, ListPlace.HOME)));
        Map<String, Object> got = log.only("task_updated");
        assertEquals(List.of(Ref.task("운동"), "dialog", ref, List.of("date", "start", "minutes"), 1L, -90L),
                of(got, "task_ref", "via", "dialog_ref", "changed", "date_shift_days", "start_shift_minutes"));
        assertEquals(List.of(d(20), 570L, 60L, 1L, false, "없음", "없음", "없음"),
                of(got, "date_after", "start_after", "minutes_after", "series_affected", "revived", "scope", "series_ref", "batch_ref"));
    }

    /** 이후 반복 모두는 한 건이고 바뀐 사본의 수를 적는다. */
    @Test
    void series() {
        TaskDraft next = draft(copies[1]).at(LocalTime.of(22, 0));
        tasks.update(copies[1], draft(copies[1]), next, o -> true, () -> EditScope.THIS_AND_AFTER);
        assertEquals(List.of(Ref.task("w19"), Ref.series("S"), "following", 2L, 60L),
                of(log.only("task_updated"), "task_ref", "series_ref", "scope", "series_affected", "start_shift_minutes"));
    }

    /** 바뀐 것이 없거나 취소하거나 저장에 실패하면 없다. */
    @Test
    void notChanged() {
        tasks.update(walk, draft(walk), draft(walk), o -> true, () -> null);
        tasks.update(copies[1], draft(copies[1]), draft(copies[1]).at(LocalTime.of(22, 0)), o -> true, () -> null);
        assertEquals(List.of(), log.names());
        store.failing = true;
        tasks.clearTime(walk, EditScope.ONLY_THIS);
        tasks.delete(walk, DeleteScope.ONLY_THIS);
        assertEquals(List.of("save_failed", "save_failed"), log.names());
    }

    /** 예시 지우기는 저장에 실패하면 없고 다시 눌러 저장되면 한 건이다. */
    @Test
    void samplesNotSaved() {
        Examples.fill(data);
        store.failing = true;
        tasks.clearSamples(q -> true, SamplePlace.HOME);
        assertEquals(List.of("save_failed"), log.names());
        store.failing = false;
        tasks.clearSamples(q -> true, SamplePlace.HOME);
        assertEquals("home", log.only("samples_cleared").get("place"));
    }

    @Test
    void clearDragUndo() {
        tasks.clearTime(walk, EditScope.ONLY_THIS);
        tasks.placeAt(walk, d(21), 14 * 60, o -> true, () -> null);
        tasks.undoPlace();
        tasks.undoPlace();
        List<Map<String, Object>> all = log.all("task_updated");
        assertEquals(List.of("clear_time", "drag", "undo"), all.stream().map(m -> m.get("via")).toList());
        assertEquals(List.of(List.of("date", "start"), 2L, 840L, "없음"), of(all.get(1), "changed", "date_shift_days", "start_after", "start_shift_minutes"));
        assertEquals(List.of(-2L, "없음"), of(all.get(2), "date_shift_days", "start_after"));
    }

    /** 자동 배치는 놓은 일마다 하나고 같은 묶음이다. */
    @Test
    void autoPlace() {
        tasks.add(task("과제", d(20)).draft(), o -> true);
        Ref batch = Ref.fresh(Ref.Kind.BATCH);
        int placed = tasks.applyPlacement(AutoPlacer.place(data.getBook(), d(16), LocalDateTime.parse("2026-11-18T10:00")),
                new Way(Via.AUTO_PLACE, batch, null)).made().value().edited().size();
        assertEquals(2, placed);
        assertEquals(List.of(List.of("auto_place", batch, 1L), List.of("auto_place", batch, 1L)),
                log.all("task_updated").stream().map(m -> of(m, "via", "batch_ref", "series_affected")).toList());
    }

    @Test
    void deleted() {
        tasks.delete(walk, DeleteScope.ONLY_THIS, Way.delete(new By(From.TRASH, ListPlace.SCHEDULE_LIST)));
        tasks.delete(walk, DeleteScope.ONLY_THIS, Way.delete(new By(From.TRASH, ListPlace.SCHEDULE_LIST)));
        assertEquals(List.of("row_trash", "schedule_list", 1L, false, false, "task", 30L, 1L, "없음"), of(log.only("task_deleted"), "via", "place",
                "deleted_count", "was_done", "had_reward", "kind", "minutes", "date_offset_days", "scope"));
        tasks.delete(copies[1], DeleteScope.THIS_AND_AFTER, Way.delete(new By(From.MENU, ListPlace.TIMETABLE)));
        assertEquals(List.of(Ref.task("w19"), "menu", "following", 2L), of(log.all("task_deleted").get(1), "task_ref", "via", "scope", "deleted_count"));
        tasks.delete(copies[0], DeleteScope.ONLY_THIS, Way.delete(new By(From.MENU, ListPlace.TIMETABLE)));
        assertEquals("only_this", log.all("task_deleted").get(2).get("scope"));
    }
}
