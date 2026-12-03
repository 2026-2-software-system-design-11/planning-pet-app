package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.event.KeyEvent;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import javax.swing.JRootPane;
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
        got.add(edit(t, w -> {
            JRootPane root = new JRootPane();
            w.into(root);
            root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
        }).get("outcome"));
        got.add(edit(t, w -> { }).get("outcome"));
        assertEquals(List.of("saved", "cancel", "deleted", "esc", "app_close"), got);
    }
}
