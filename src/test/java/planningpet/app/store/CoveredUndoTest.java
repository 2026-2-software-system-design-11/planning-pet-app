package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 덮은 칸의 되돌리기(06 4번, D-148). 한 파일을 읽은 두 실행 A와 B다. B가 A의 값을 덮고 되돌린다. 화면은 없다. */
class CoveredUndoTest {
    private static final String NOW = "2026-11-16T10:00";
    private static final String OTHER = "다른 일 기타 18 09:00 30";
    @TempDir
    Path folder;
    private Run a;
    private Run b;
    private Covered c;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));

        Task task(String id) {
            return data.getBook().find(id);
        }

        /** "가"를 연 창에서 opened를 wrote로 바꿔 저장한다. */
        boolean save(Tasks.Spec opened, Tasks.Spec wrote) {
            return tasks.update(task("가"), draft(opened), draft(wrote), o -> true, () -> EditScope.ONLY_THIS);
        }
    }

    private static TaskDraft draft(Tasks.Spec spec) {
        return TaskDraft.of(spec.task(), d(16));
    }

    /** 창을 함께 연 할 일. 11-18, 30분. */
    private static Tasks.Spec plan() {
        return task("가", d(18));
    }

    private static Tasks.Spec at(String hhmm) {
        return plan().at(hhmm);
    }

    private void start(Tasks.Spec... specs) throws IOException {
        AppData first = Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new));
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
        c = null;
        b.tasks.setOnCovered(v -> c = v);
    }

    /** 칸 하나짜리 일과 다른 일에서 A가 one을, B가 two를 저장해 B가 덮는다. */
    private void cover(Tasks.Spec opened, Tasks.Spec one, Tasks.Spec two) throws IOException {
        start(opened, task("다른 일", d(18)).seq(2).at("09:00"));
        assertTrue(a.save(opened, one) && b.save(opened, two));
    }

    private String undo() {
        return b.tasks.undoCovered(c);
    }

    /** 새로 읽은 일의 제목, 유형, 날짜, 시작, 걸리는 시간, 메모. */
    private List<String> plans() {
        return new Run().data.getBook().getTasks().stream().map(t -> (t.getTitle() + " " + t.getCategory().label() + " "
                + t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getDurationMinutes()
                + " " + t.getMemo()).strip()).toList();
    }

    /** 되돌린 글이 text이고 저장된 "가"가 saved이며 다른 일은 그대로다. */
    private void undone(String text, String saved) {
        assertEquals(text, undo());
        assertEquals(List.of(saved, OTHER), plans());
    }

    /** 여러 칸이면 모두 다른 앱의 값이다(S277). */
    @Test
    void T_TWO_109_many() throws IOException {
        cover(at("14:00"), task("2장", d(18)).at("15:00").minutes(90), task("3장", d(18)).at("16:00").minutes(120).memo("초안"));
        undone(null, "2장 기타 18 15:00 90 초안");
    }
}
