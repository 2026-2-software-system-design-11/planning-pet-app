package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.Clock;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.TaskEvents.Via;
import planningpet.schedule.model.TaskEvents.Way;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/** 일정을 넣은 것의 사용 기록(docs/data/events-c.md). */
class TaskAddedTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final AppData data = Apps.data((Clock) clock, task("운동", d(18)).at("11:00").task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, clock);
    private final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));

    private Map<String, Object> last() {
        return log.all("task_added").get(log.all("task_added").size() - 1);
    }

    @Test
    void quickAdd() {
        tasks.add(task("빨래", d(19)).draft(), o -> true);
        Map<String, Object> got = last();
        assertEquals(Ref.task(data.getBook().getTasks().get(1).getId()), got.get("task_ref"));
        assertEquals(List.of("quick_add", "task", "other", 1L, false, 30L, false), List.of(got.get("via"), got.get("kind"), got.get("category"),
                got.get("date_offset_days"), got.get("has_time"), got.get("minutes"), got.get("is_period")));
        assertEquals(List.of("none", 0L, 1L, false, false), List.of(got.get("repeat"), got.get("weekday_count"), got.get("copies"),
                got.get("has_memo"), got.get("is_sample")));
        assertEquals(List.of(), List.of("series_ref", "dialog_ref", "from", "start_minute", "due_offset_days").stream().filter(got::containsKey).toList());
    }

    /** 반복은 묶음 하나에 한 건이고 첫 사본이다. */
    @Test
    void series() {
        Ref ref = Ref.fresh(Ref.Kind.DIALOG);
        tasks.add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75).series(null, Repeat.weekly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
                .until(d(27)).draft(), o -> true, new Way(Via.DIALOG, ref, new By(From.SHORTCUT, null)));
        Map<String, Object> got = log.only("task_added");
        assertEquals(Ref.task(data.getBook().getTasks().get(1).getId()), got.get("task_ref"));
        assertEquals(Ref.series(data.getBook().getTasks().get(1).getSeriesId()), got.get("series_ref"));
        assertEquals(List.of("dialog", ref, "shortcut", "fixed", -2L, 630L, "weekly", 2L, 4L), List.of(got.get("via"), got.get("dialog_ref"),
                got.get("from"), got.get("kind"), got.get("date_offset_days"), got.get("start_minute"), got.get("repeat"),
                got.get("weekday_count"), got.get("copies")));
    }

    @Test
    void period() {
        tasks.add(task("지원서", d(18)).memo("글").period(d(18), d(20)).today(d(18)).draft(), o -> true);
        assertEquals(List.of(true, 2L, true), List.of(last().get("is_period"), last().get("due_offset_days"), last().get("has_memo")));
    }

    /** 검사에 걸리거나 겹침에서 취소하거나 저장에 실패하면 없다. */
    @Test
    void notSaved() {
        tasks.add(task("", d(18)).draft(), o -> true);
        tasks.add(task("면접", d(18)).at("11:00").draft(), o -> false);
        assertEquals(List.of(), log.names());
        store.failing = true;
        assertFalse(tasks.add(task("면접", d(18)).draft(), o -> true).done());
        assertEquals(List.of("save_failed"), log.names());
    }
}
