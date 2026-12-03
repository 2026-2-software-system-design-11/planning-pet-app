package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;

/** B가 연 창의 저장이 A가 그 사이 바꾼 칸을 덮으면 알리는 칸(06 4번, D-148). 앱의 오늘은 11월 16일이다. */
@ExtendWith(ThemeOn.class)
class CoveredWindowTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> told = new ArrayList<>();
    private Run b;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        final Task task = data.getBook().getTasks().get(0);
    }

    private void start(Tasks.Spec first) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, first.task()));
        b = new Run();
        told.clear();
        b.tasks.setOnCovered(c -> told.add(c.columns().toString()));
    }

    private TaskDialog dialog() {
        TaskDialog w = new TaskDialog(b.data, Apps.clock(NOW), b.tasks, b.task, d(18));
        w.ask = o -> fail();
        return w;
    }

    private TimeEditor editor() {
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.askOverlap = o -> fail();
        return w;
    }

    /** A가 아무것도 하지 않았다. 기간 할 일은 창의 시작 칸이 빈 채 열리지만 놓여 있던 시각을 B가 안다. */
    @Test
    void periodOffAloneCoversNothing() throws Exception {
        start(task("과제", d(18)).period(d(16), d(22)).at("10:00"));
        TaskDialog w = dialog();
        w.form.period.doClick(0);
        w.form.timed.doClick(0);
        w.form.start.setValue("11:00");
        w.save.doClick();
        assertEquals("11:00 false", b.task.getStartTime() + " " + b.task.period());
        assertEquals(List.of(), told);
    }

    /** A가 아무것도 하지 않았다. 못 끝낸 계획은 시각 고치기 창이 시각 없이 연다(D-67). */
    @Test
    void leftPlanAloneCoversNothing() throws Exception {
        start(task("과제", d(14)).period(d(12), d(22)).at("10:00"));
        TimeEditor w = editor();
        w.start.setValue("11:00");
        w.save.doClick();
        assertEquals("11:00 18", b.task.getStartTime() + " " + b.task.getDate().getDayOfMonth());
        assertEquals(List.of(), told);
    }

    /** A가 아무것도 하지 않았다. B만 켜져 모든 칸을 바꾼다. */
    @Test
    void aloneCoversNothing() throws Exception {
        start(task("과제", d(18)).at("14:00"));
        TaskDialog w = dialog();
        w.form.title.setText("보고서");
        w.form.category.setSelectedIndex(0);
        Ui.setDate(w.form.date, d(19));
        w.form.start.setValue("15:00");
        w.form.minutes.setValue(90);
        w.form.memo.setText("초안");
        w.save.doClick();
        assertEquals("보고서 15:00 90", b.task.getTitle() + " " + b.task.getStartTime() + " " + b.task.getDurationMinutes());
        assertEquals(List.of(), told);
    }
}
