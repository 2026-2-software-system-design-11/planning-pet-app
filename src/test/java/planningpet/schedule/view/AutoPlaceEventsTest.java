package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.task;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Task;
import planningpet.usage.MemoryUsageLog;

/** 자동 배치의 사용 기록(docs/data/events-d.md). */
@ExtendWith(ThemeOn.class)
class AutoPlaceEventsTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private AppData data;
    private MemoryUsageLog log;

    private static LocalDate d(int day) {
        return LocalDate.of(2026, 11, day);
    }

    private AutoPlaceDialog open(LocalDate week, Task... tasks) {
        data = Apps.data((Clock) clock, tasks);
        log = MemoryUsageLog.on(data, clock);
        return AutoPlaceDialog.of(data, week, data.now(), new TaskController(data, new AppController(data, store, e -> { })), t -> { });
    }

    private static Task[] three() {
        return new Task[] {task("가", d(18)).task(), task("기간", d(18)).seq(2).minutes(720).period(d(18), d(19)).task(),
                task("김", d(18)).seq(3).minutes(720).task()};
    }

    /** 창을 12초 띄우고 그 안에서 act를 한 뒤의 닫힘. 누름, 뜸, 닫힘은 같은 묶음 값이다. */
    private Map<String, Object> during(AutoPlaceDialog a, Runnable act) {
        clock.now = clock.now.plusNanos(480_000_000);
        a.during(() -> {
            clock.now = clock.now.plusSeconds(12);
            act.run();
        });
        Map<String, Object> closed = new TreeMap<>(log.only("auto_place_closed"));
        Object batch = closed.remove("batch_ref");
        assertEquals(List.of(batch, batch), List.of(log.only("auto_place_pressed").get("batch_ref"), log.only("auto_place_shown").get("batch_ref")));
        return closed;
    }

    /** 누른 때의 안과 주, 뜬 때의 안과 기다림, 취소로 닫힘. */
    @Test
    void pressedShownCanceled() {
        AutoPlaceDialog a = open(d(23), task("다음", d(23)).task());
        Map<String, Object> pressed = new TreeMap<>(log.only("auto_place_pressed"));
        pressed.remove("batch_ref");
        assertTrue((long) pressed.remove("calc_ms") >= 0);
        assertEquals(Map.of("targets", 1L, "plan_placed", 1L, "plan_unplaced", 0L, "weeks_from_now", 1L), pressed);
        assertEquals(Map.of("outcome", "cancel", "placed", 1L, "unplaced", 0L, "unplaced_reasons", List.of(), "replan_count", 0L, "seconds", 12L),
                during(a, () -> a.cancel.doClick(0)));
        Map<String, Object> shown = new TreeMap<>(log.only("auto_place_shown"));
        shown.remove("batch_ref");
        assertEquals(Map.of("placed", 1L, "unplaced", 0L, "wait_ms", 480L), shown);
        assertEquals(List.of("auto_place_pressed", "auto_place_shown", "auto_place_closed"), log.names());
    }

    /** 적용은 저장과 저장 실패를 가르고, 놓지 못한 까닭을 일마다 남긴다. 다른 길의 표시가 없으면 앱이 닫은 것이다. */
    @Test
    void appliedAndNotSaved() {
        AutoPlaceDialog a = open(d(16), three());
        assertEquals(Map.of("outcome", "applied", "placed", 2L, "unplaced", 1L, "unplaced_reasons", List.of("day_full"), "replan_count", 0L,
                "seconds", 12L), during(a, () -> a.apply.doClick(0)));
        store.failing = true;
        AutoPlaceDialog b = open(d(16), three());
        assertEquals("save_failed", during(b, () -> b.apply.doClick(0)).get("outcome"));
        AutoPlaceDialog c = open(d(16), three());
        assertEquals("app_close", during(c, () -> { }).get("outcome"));
    }
}
