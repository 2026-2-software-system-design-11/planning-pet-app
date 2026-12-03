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
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** B가 연 창의 저장이 A가 그 사이 바꾼 칸을 덮으면 알리는 칸(06 4번, D-148). 앱의 오늘은 11월 16일이다. */
@ExtendWith(ThemeOn.class)
class CoveredWindowTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> told = new ArrayList<>();
    private final List<String> texts = new ArrayList<>();
    private Run b;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        final Task task = data.getBook().getTasks().get(0);

        /** A가 열 때의 값에서 wrote로 저장한다. */
        void save(Tasks.Spec wrote) {
            tasks.update(task, TaskDraft.of(task, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
        }
    }

    private void start(Tasks.Spec first) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, first.task()));
        b = new Run();
        told.clear();
        texts.clear();
        b.tasks.setOnCovered(c -> {
            told.add(c.columns().toString());
            texts.addAll(c.lines());
            texts.add(c.button());
        });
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

    /** B가 시각을 정하지 않고 기간만 끄면 창의 시작 칸은 연 때와 같이 비어 있어 A가 옮긴 시각을 덮은 것이 아니다. */
    @Test
    void periodOffWithoutTimeCoversNothing() throws Exception {
        start(task("과제", d(18)).period(d(16), d(22)).at("10:00"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(16), d(22)).at("11:00"));
        w.form.period.doClick(0);
        w.save.doClick();
        assertEquals("null false", b.task.getStartTime() + " " + b.task.period());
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

    /** 시각 고치기 창으로 덮어도 알린다(S426). 못 끝낸 계획은 A가 놓은 시각을 덮은 때만이다. */
    @Test
    void tTwo98TimeEditor() throws Exception {
        start(task("과제", d(18)).at("14:00"));
        TimeEditor w = editor();
        new Run().save(task("과제", d(18)).at("15:00"));
        w.start.setValue("16:00");
        w.save.doClick();
        assertEquals(List.of("16:00", List.of("[START]")), List.of(b.task.getStartTime().toString(), told));
        start(task("과제", d(14)).period(d(12), d(22)).at("10:00"));
        w = editor();
        new Run().save(task("과제", d(18)).period(d(12), d(22)).at("09:00"));
        w.start.setValue("11:00");
        w.save.doClick();
        assertEquals(List.of("11:00", List.of("[START]")), List.of(b.task.getStartTime().toString(), told));
    }

    /** 시각 고치기 창의 날짜는 시작 시각과 함께 다녀 덮은 칸이 아니다. "밤 4시"로 옮긴 날도 같다(D-98). */
    @Test
    void timeEditorCoversNoDate() throws Exception {
        start(task("과제", d(18)).at("14:00"));
        TimeEditor w = editor();
        new Run().save(task("과제", d(20)).at("15:00"));
        TypedFieldTest.field(w.start).setText("밤 4시");
        TypedFieldTest.field(w.start).postActionEvent();
        w.save.doClick();
        assertEquals("19 04:00", b.task.getDate().getDayOfMonth() + " " + b.task.getStartTime());
        assertEquals(List.of("[START]"), told);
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

    /** A가 기간을 켜고 480분으로 저장했고 B의 22:00은 막혔다(S468). placed면 A가 11-18 10:00에 놓기도 했다(S476). */
    private TaskDialog blocked(boolean placed) throws Exception {
        start(task("과제", d(18)).at("20:00").minutes(60));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(480));
        if (placed) {
            new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(480).at("10:00"));
        }
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.form.error("시작 시각"), told));
        return w;
    }

    /** 막혔다가 줄여 저장해 A가 놓은 시각을 덮는다(S553). A가 놓지 않았으면 덮은 칸이 없다. */
    @Test
    void tTwo96ShorterAfterBlock() throws Exception {
        for (boolean placed : new boolean[] {true, false}) {
            TaskDialog w = blocked(placed);
            w.form.minutes.setValue(360);
            w.save.doClick();
            assertEquals("22:00 360 true", b.task.getStartTime() + " " + b.task.getDurationMinutes() + " " + b.task.period());
            assertEquals(placed ? List.of("[START]") : List.of(), told);
            assertEquals(placed ? List.of("다른 창에서 10:00으로 바꾼 것을 22:00으로 바꿨어요", "10:00으로 되돌리기") : List.of(), texts);
        }
    }

    /** 막힌 창에서 비운 시각이 A가 놓은 시각을 없앤다(S562). A가 막힌 뒤에 놓아도 같고(S575) 놓지 않았으면 덮은 칸이 없다. */
    @Test
    void tTwo97EmptiedAfterBlock() throws Exception {
        for (String when : List.of("전", "후", "없음")) {
            TaskDialog w = blocked(when.equals("전"));
            w.form.period.doClick(0);
            w.form.timed.doClick(0);
            w.form.period.doClick(0);
            if (when.equals("후")) {
                new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(480).at("10:00"));
            }
            w.save.doClick();
            assertEquals("null 480", b.task.getStartTime() + " " + b.task.getDurationMinutes());
            assertEquals(when.equals("없음") ? List.of() : List.of("[START]"), told, when);
            assertEquals(when.equals("없음") ? List.of() : List.of("다른 창에서 10:00으로 바꾼 것의 시각을 뺐어요", "10:00으로 되돌리기"), texts, when);
        }
    }

    /** 놓여 있던 시각은 막힌 뒤에도 B가 안다. A는 걸리는 시간만 바꿨다. */
    @Test
    void seenStaysAfterBlock() throws Exception {
        start(task("과제", d(18)).period(d(16), d(22)).at("10:00"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(16), d(22)).at("10:00").minutes(480));
        w.form.period.doClick(0);
        w.form.timed.doClick(0);
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals("다음 날 04:00까지 끝나야 해요", w.form.error("시작 시각"));
        w.form.start.setValue("11:00");
        w.save.doClick();
        assertEquals("11:00 480 false", b.task.getStartTime() + " " + b.task.getDurationMinutes() + " " + b.task.period());
        assertEquals(List.of(), told);
    }
}
