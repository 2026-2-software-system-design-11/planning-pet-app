package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.usage.MemoryUsageLog;

/** 일정 입력 창의 사용 기록(docs/data/events-c.md). */
@ExtendWith(ThemeOn.class)
class TaskDialogEventsTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private MemoryUsageLog log;

    /** t(null이면 추가)의 창을 12초 띄우고 그 안에서 act를 한 뒤의 닫힘. 뜸과 닫힘은 같은 값이다. */
    private Map<String, Object> during(Task t, By by, Consumer<TaskDialog> act) {
        AppData data = Apps.data((Clock) clock, t == null ? new Task[0] : new Task[] {t});
        log = MemoryUsageLog.on(data, clock);
        TaskController tasks = new TaskController(data, new AppController(data, new MemoryStore(), e -> { }));
        TaskDialog w = new TaskDialog(data, clock, tasks, t, t == null ? d(18) : t.getDate()).from(by);
        w.confirm = pane -> 0;
        w.during(() -> false, () -> {
            clock.now = clock.now.plusSeconds(12);
            act.accept(w);
        });
        Map<String, Object> closed = new TreeMap<>(log.only("task_dialog_closed"));
        assertEquals(log.only("task_dialog_opened").get("dialog_ref"), closed.remove("dialog_ref"));
        assertEquals(12L, closed.remove("seconds"));
        return closed;
    }

    private Map<String, Object> add(Consumer<TaskDialog> act) {
        return during(null, new By(From.SHORTCUT, null), act);
    }

    private Map<String, Object> edit(Task t, Consumer<TaskDialog> act) {
        return during(t, new By(From.PENCIL, ListPlace.HOME), act);
    }

    /** 닫힘의 그 속성들의 값. */
    private static List<Object> values(Map<String, Object> closed, String... keys) {
        return Arrays.stream(keys).map(closed::get).toList();
    }

    @Test
    void opened() {
        add(w -> { });
        Map<String, Object> opened = new TreeMap<>(log.only("task_dialog_opened"));
        opened.remove("dialog_ref");
        assertEquals(Map.of("mode", "add", "from", "shortcut", "kind", "task", "is_series", false, "is_period", false, "is_sample", false), opened);
        edit(task("과제", d(18)).period(d(16), d(22)).task(), w -> { });
        opened = new TreeMap<>(log.only("task_dialog_opened"));
        opened.remove("dialog_ref");
        assertEquals(Map.of("mode", "edit", "from", "pencil", "place", "home", "kind", "task", "is_series", false, "is_period", true,
                "is_sample", false), opened);
    }

    @Test
    void outcomes() {
        List<Object> got = new ArrayList<>();
        Task t = task("과제", d(18)).task();
        got.add(edit(t, w -> w.save.doClick(0)).get("outcome"));
        got.add(edit(t, w -> w.cancel.doClick(0)).get("outcome"));
        got.add(edit(t, w -> w.delete.doClick(0)).get("outcome"));
        assertEquals(log.only("task_dialog_opened").get("dialog_ref"), log.only("prompt_answered").get("dialog_ref"));
        got.add(edit(t, w -> {
            JRootPane root = new JRootPane();
            w.into(root);
            root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
        }).get("outcome"));
        got.add(edit(t, w -> { }).get("outcome"));
        assertEquals(List.of("saved", "cancel", "deleted", "esc", "app_close"), got);
    }

    /** 사람이 고친 칸과 앱이 맞춘 칸을 가른다. */
    @Test
    void changedFields() {
        assertEquals(List.of(List.of(), List.of()), values(add(w -> { }), "changed_fields", "auto_fields"));
        assertEquals(List.of(List.of("title", "period"), List.of("due"), true, "none"), values(add(w -> {
            w.form.title.setText("보고서");
            w.form.period.doClick(0);
        }), "changed_fields", "auto_fields", "is_period", "repeat"));
        assertEquals(List.of(List.of("period", "due"), List.of()), values(add(w -> {
            w.form.period.doClick(0);
            Ui.setDate(w.form.due, d(25));
        }), "changed_fields", "auto_fields"));
        assertEquals(List.of(List.of("kind", "repeat"), List.of("start", "repeat_end"), "fixed", "weekly"), values(add(w -> {
            w.form.fixed.doClick(0);
            w.form.repeat.setSelectedIndex(2);
        }), "changed_fields", "auto_fields", "kind", "repeat"));
        assertEquals(List.of(List.of("date", "start", "minutes", "memo"), List.of()), values(edit(task("운동", d(18)).at("11:00").task(), w -> {
            Ui.setDate(w.form.date, d(19));
            w.form.start.setValue("12:00");
            w.form.minutes.setValue(45);
            w.form.memo.setText("물");
        }), "changed_fields", "auto_fields"));
        assertEquals(List.of(List.of("period"), List.of("due", "start")), values(edit(task("운동", d(18)).at("11:00").task(),
                w -> w.form.period.doClick(0)), "changed_fields", "auto_fields"));
    }

    /** 막힌 누름 하나에 칸마다 하나다. 다시 검사해 보이는 글은 남기지 않는다. */
    @Test
    void errors() {
        Map<String, Object> closed = add(w -> {
            w.form.memo.setText("가".repeat(1000));
            w.save.doClick(0);
            w.form.title.setText("과제");
            w.form.title.setText("");
            w.save.doClick(0);
            w.form.title.setText("과제");
            w.save.doClick(0);
        });
        assertEquals(List.of("saved", 3L, List.of("title"), false), values(closed, "outcome", "save_presses", "error_fields", "blocked_typed"));
        List<Map<String, Object>> errors = log.all("form_error_shown");
        assertEquals(List.of(1L, 2L), errors.stream().map(e -> e.get("press_no")).toList());
        Map<String, Object> first = new TreeMap<>(errors.get(0));
        assertEquals(log.only("task_dialog_opened").get("dialog_ref"), first.remove("dialog_ref"));
        assertEquals(Map.of("place", "task_dialog", "field", "title", "message_id", "title_blank", "press_no", 1L, "after_merge", false), first);
    }

    /** 친 글을 읽은 때마다 하나다. 받지 않은 글을 고치지 않고 저장을 눌러 다시 읽은 것은 남기지 않는다. */
    @Test
    void typed() {
        Map<String, Object> closed = add(w -> {
            var field = ((JSpinner.DefaultEditor) w.form.minutes.getEditor()).getTextField();
            for (String text : List.of("25", "27", "30abc")) {
                field.setText(text);
                try {
                    field.commitEdit();
                } catch (ParseException e) {
                    assertTrue(text.equals("30abc"));
                }
            }
            w.save.doClick(0);
        });
        assertEquals(List.of(true, List.of("minutes")), values(closed, "blocked_typed", "changed_fields"));
        assertEquals(List.of("same null", "adjusted step", "rejected unreadable"), log.all("typed_value_read").stream()
                .map(e -> e.get("result") + " " + e.get("reason")).toList());
        assertEquals(Map.of("place", "task_dialog", "field", "minutes", "result", "same", "moved_day", false), log.all("typed_value_read").get(0));
    }
}
