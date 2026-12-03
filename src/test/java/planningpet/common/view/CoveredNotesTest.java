package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.view.CoveredNotes;

/** 덮은 저장의 짧은 글과 되돌리기(06 4번, D-148). 한 파일을 읽은 앱 A와 B이고 글은 B의 것이다. 글의 시계를 손으로 옮기려고 여기에 둔다. */
@ExtendWith(ThemeOn.class)
class CoveredNotesTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> errors = new ArrayList<>();
    private long now = 7_000_000_000L;
    private final ShortNotes notes = new ShortNotes(() -> now);
    private CoveredNotes covered;
    private Run a;
    private Run b;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final planningpet.app.model.AppData data = store.load().data();
        final AppController app = new AppController(data, store, errors::add);
        final TaskController tasks = new TaskController(data, app);

        Task task(String id) {
            return data.getBook().find(id);
        }

        void save(Tasks.Spec opened, Tasks.Spec wrote) {
            Task t = opened.task();
            tasks.update(task(t.getId()), TaskDraft.of(t, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
        }
    }

    private void start(Tasks.Spec... specs) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new)));
        notes.timer.setInitialDelay(Integer.MAX_VALUE);
        notes.clear();
        a = new Run();
        b = new Run();
        covered = new CoveredNotes(b.tasks, notes);
        b.data.onChange(covered::refresh);
    }

    /** 앱 둘이 opened를 연 사이 A가 one을, B가 two를 저장한다. 창이 떠 있는 동안에는 새 글이 없다. */
    private void cover(Tasks.Spec opened, Tasks.Spec one, Tasks.Spec two) {
        a.app.refresh();
        a.save(opened, one);
        List<List<String>> before = texts();
        covered.open(() -> {
            b.save(opened, two);
            assertTrue(notes.held());
            assertEquals(before, texts());
        });
    }

    private static Tasks.Spec at(String hhmm) {
        return task("가", d(18)).at(hhmm);
    }

    private List<List<String>> texts() {
        return notes.notes.stream().map(n -> n.lines).toList();
    }

    /** 여러 칸이면 칸마다 한 줄이고 하나의 단추가 모두 되돌린다(S277). */
    @Test
    void T_TWO_123_lines() throws IOException {
        start(at("14:00"));
        cover(at("14:00"), at("15:00").minutes(90), at("16:00").minutes(120));
        assertEquals(List.of(List.of("시작 시각: 15:00을 16:00으로", "걸리는 시간: 90분을 120분으로")), texts());
        assertEquals("되돌리기", notes.notes.get(0).button.getText());
    }
}
