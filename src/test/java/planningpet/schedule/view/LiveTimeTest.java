package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 한 파일을 읽은 두 앱. B의 시각 고치기 창이 떠 있는 사이 A가 저장하면 건드리지 않은 칸이 새 값이 된다(06 4번, S249). */
@ExtendWith(ThemeOn.class)
class LiveTimeTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> closed = new ArrayList<>();
    private final List<Covered> covered = new ArrayList<>();

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        final Task task = data.getBook().getTasks().get(0);
    }

    private TimeEditor open(Tasks.Spec... specs) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new)));
        Run b = new Run();
        covered.clear();
        closed.clear();
        b.tasks.setOnCovered(covered::add);
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.close = () -> closed.add("닫음");
        w.askOverlap = o -> fail();
        return w;
    }

    /** 다른 앱이 지금 값에서 wrote로 저장한다. */
    private void other(Tasks.Spec wrote) {
        Run a = new Run();
        a.tasks.update(a.task, TaskDraft.of(a.task, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
    }

    private static Tasks.Spec at(String hhmm) {
        return task("과제", d(18)).at(hhmm);
    }

    /** 창에 보이는 값. */
    private static String shown(TimeEditor w) {
        return w.start.getValue() + " " + w.minutes.getValue() + (w.askedDay.isVisible() ? " " + w.askedDay.getText() : "");
    }

    private String saved() {
        Task t = new Run().task;
        return (t.period() ? t.getStartDay().getDayOfMonth() + "~" + t.getDueDate().getDayOfMonth() + " " : "") + t.getDate().getDayOfMonth() + " " + t.getStartTime()
                + " " + t.getDurationMinutes();
    }

    /** 건드리지 않은 칸만 새 값이다. 보고 고친 칸은 덮은 칸이 아니고 건드린 칸은 덮은 칸이다. 날짜는 보이지 않고 저장할 때 합친다(S357). */
    @Test
    void T_LIVE_110_untouched() throws Exception {
        TimeEditor w = open(at("14:00"));
        int[] fitted = {0};
        w.relayout = () -> fitted[0]++;
        w.follow();
        assertEquals(0, fitted[0]);
        other(task("과제", d(19)).at("15:00").minutes(90));
        w.follow();
        assertEquals("15:00 90", shown(w));
        w.minutes.setValue(120);
        w.start.setValue("16:00");
        w.save.doClick();
        assertEquals(List.of("19 16:00 120", List.of(), List.of("닫음")), List.of(saved(), covered, closed));
        w = open(at("14:00"));
        w.start.setValue("16:00");
        other(at("15:00").minutes(90));
        w.follow();
        assertEquals("16:00 90", shown(w));
        w.save.doClick();
        assertEquals(List.of("18 16:00 90", 1), List.of(saved(), covered.size()));
    }

    /** 다른 앱이 놓은 기간 할 일의 시작과 다음 날 새벽의 시작도 보인다. */
    @Test
    void T_LIVE_111_placedPlan() throws Exception {
        TimeEditor w = open(plan().at("14:00"));
        other(plan().at("15:00").minutes(90));
        w.follow();
        assertEquals("15:00 90", shown(w));
        w.save.doClick();
        assertEquals(List.of("18~22 18 15:00 90", List.of()), List.of(saved(), covered));
        w = open(at("14:00"));
        other(at("01:30").nextDay());
        w.follow();
        assertEquals(List.of("01:30(다음 날) 30", "(목 01:30)"), List.of(shown(w), w.realTime.getText()));
    }

    private static Tasks.Spec plan() {
        return task("과제", d(18)).period(d(18), d(22));
    }

    /** 이 창이 고치지 않은 시각과 날은 따라간 뒤 저장해도 따라가지 않은 때와 같이 남는다(S303). 시각 없이 열어 보지 못한 시각은 덮은 글이 있다. */
    @Test
    void T_LIVE_112_notLost() throws Exception {
        Tasks.Spec moved = task("과제", d(20)).period(d(18), d(22)).at("10:00").minutes(60);
        Tasks.Spec[][] changes = {{at("14:00"), moved}, {at("14:00"), plan().minutes(60)}, {plan().at("14:00"), moved}, {plan(), moved},
            {plan().at("14:00"), task("과제", d(19)).at("15:00").minutes(60)}, {task("과제", d(18)), at("15:00").minutes(60)},
            {at("14:00"), task("과제", d(19)).minutes(60)}, {at("14:00"), task("과제", d(19)).at("01:30").nextDay().minutes(60)}};
        for (Tasks.Spec[] c : changes) {
            for (boolean longer : new boolean[] {false, true}) {
                List<String> ends = new ArrayList<>();
                for (boolean follows : new boolean[] {false, true}) {
                    TimeEditor w = open(c[0]);
                    w.askOverlap = o -> true;
                    other(c[1]);
                    if (follows) {
                        w.follow();
                    }
                    if (longer) {
                        w.minutes.setValue(120);
                    }
                    w.save.doClick();
                    ends.add(saved() + (c[0].task().timed() ? "" : covered.size()));
                }
                assertEquals(ends.get(0), ends.get(1));
            }
        }
    }
}
