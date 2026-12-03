package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.time.Clock;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import javax.swing.JRootPane;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.usage.MemoryUsageLog;

/** 시각 고치기 창의 사용 기록(docs/data/events-d.md). */
@ExtendWith(ThemeOn.class)
class TimeEditorEventsTest {
    private static final By PILL = new By(From.HOME_PILL, ListPlace.HOME);

    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private MemoryUsageLog log;

    /** t의 창을 12초 띄우고 그 안에서 act를 한 뒤의 닫힘. 뜸과 닫힘은 같은 값이다. */
    private Map<String, Object> during(Task t, By by, Consumer<TimeEditor> act) {
        AppData data = Apps.data((Clock) clock, t);
        log = MemoryUsageLog.on(data, clock);
        TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        TimeEditor w = TimeEditor.of(t, d(18), data.now(), tasks).from(data, by);
        w.during(() -> false, () -> {
            clock.now = clock.now.plusSeconds(12);
            act.accept(w);
        });
        Map<String, Object> closed = new TreeMap<>(log.only("time_editor_closed"));
        assertEquals(log.only("time_editor_opened").get("dialog_ref"), closed.remove("dialog_ref"));
        return closed;
    }

    private static Map<String, Object> closed(String outcome, long presses, boolean error, boolean rejected) {
        return Map.of("outcome", outcome, "save_presses", presses, "error_seen", error, "typed_rejected", rejected, "seconds", 12L);
    }

    @Test
    void opened() {
        during(task("과제", d(18)).period(d(16), d(22)).task(), new By(From.ROW_CLICK, ListPlace.SCHEDULE_LIST), w -> { });
        Map<String, Object> opened = new TreeMap<>(log.only("time_editor_opened"));
        opened.remove("dialog_ref");
        assertEquals(Map.of("from", "row_click", "place", "schedule_list", "kind", "task", "has_time", false, "is_period", true), opened);
        during(task("운동", d(18)).at("11:00").task(), PILL, w -> { });
        assertEquals(true, log.only("time_editor_opened").get("has_time"));
    }

    @Test
    void outcomes() {
        assertEquals(closed("saved", 1, false, false), during(task("과제", d(18)).task(), PILL, w -> w.save.doClick(0)));
        assertEquals(closed("cleared", 0, false, false), during(task("과제", d(18)).at("11:00").task(), PILL, w -> w.clear.doClick(0)));
        assertEquals(closed("cancel", 0, false, false), during(task("과제", d(18)).task(), PILL, w -> w.cancel.doClick(0)));
        assertEquals(closed("esc", 0, false, false), during(task("과제", d(18)).task(), PILL, w -> {
            JRootPane root = new JRootPane();
            w.into(root);
            root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
        }));
        assertEquals(closed("app_close", 0, false, false), during(task("과제", d(18)).task(), PILL, w -> { }));
    }

    /** 검사에 걸리거나 저장에 실패하면 창이 남고, 다음 저장에서 닫힌다. */
    @Test
    void pressedAgain() {
        assertEquals(closed("saved", 2, true, true), during(task("과제", d(18)).task(), PILL, w -> {
            w.start.setValue(Times.value(27 * 60));
            w.minutes.setValue(120);
            w.save.doClick(0);
            type(w.minutes, "30abc");
            w.minutes.setValue(30);
            w.start.setValue("11:00");
            w.save.doClick(0);
        }));
        Map<String, Object> error = new TreeMap<>(log.only("form_error_shown"));
        assertEquals(log.only("time_editor_opened").get("dialog_ref"), error.remove("dialog_ref"));
        assertEquals(Map.of("place", "time_editor", "field", "start", "message_id", "start_end", "press_no", 1L, "after_merge", false), error);
        assertEquals(Map.of("place", "time_editor", "field", "minutes", "result", "rejected", "reason", "unreadable", "moved_day", false),
                log.only("typed_value_read"));
        store.failing = true;
        assertEquals(closed("cancel", 1, false, false), during(task("과제", d(18)).task(), PILL, w -> {
            w.save.doClick(0);
            w.cancel.doClick(0);
        }));
    }

    private static void type(JSpinner s, String text) {
        var field = ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
        field.setText(text);
        assertThrows(ParseException.class, field::commitEdit);
    }
}
