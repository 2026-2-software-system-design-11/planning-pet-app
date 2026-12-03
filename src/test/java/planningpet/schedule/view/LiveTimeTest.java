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
}
