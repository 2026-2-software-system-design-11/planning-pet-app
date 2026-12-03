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
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.view.CoveredNotes;

/** 덮은 저장의 짧은 글과 되돌리기(06 4번, D-148). 한 파일을 읽은 앱 A와 B이고 글은 B의 것이다. 글의 시계를 손으로 옮기려고 여기에 둔다. */
@ExtendWith(ThemeOn.class)
class CoveredNotesTest {
    private static final String NOW = "2026-11-16T10:00";
    private static final String FIFTEEN = "다른 창에서 15:00으로 바꾼 것을 16:00으로 바꿨어요";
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

    private void coverStart() throws IOException {
        start(at("14:00"), task("나", d(18)).seq(2).at("20:00"));
        cover(at("14:00"), at("15:00"), at("16:00"));
    }

    private static Tasks.Spec at(String hhmm) {
        return task("가", d(18)).at(hhmm);
    }

    private List<List<String>> texts() {
        return notes.notes.stream().map(n -> n.lines).toList();
    }

    private void after(double seconds) {
        now += Math.round(seconds * 1e9);
        notes.tick();
    }

    private void press() {
        notes.notes.get(0).button.doClick(0);
    }

    /** 파일의 일. */
    private List<String> file() {
        return new Run().data.getBook().getTasks().stream()
                .map(t -> t.getTitle() + " " + t.getStartTime() + " " + t.getDurationMinutes() + (t.isDone() ? " 끝" : "")).toList();
    }

    /** 창이 닫힌 뒤 글과 단추가 10초 보이고, 누르면 그 칸만 A의 값이 되고 글이 없어진다(S250). */
    @Test
    void T_TWO_122_oneColumn() throws IOException {
        coverStart();
        assertEquals(List.of(List.of(FIFTEEN)), texts());
        assertEquals("15:00으로 되돌리기", notes.notes.get(0).button.getText());
        assertEquals(List.of("가 16:00 30", "나 20:00 30"), file());
        after(9.999);
        press();
        assertEquals(List.of(), texts());
        assertEquals(List.of("가 15:00 30", "나 20:00 30"), file());
        coverStart();
        after(10);
        assertEquals(List.of(), texts());
        covered.open(() -> { });
        assertEquals(List.of(), texts());
        assertEquals(List.of("가 16:00 30", "나 20:00 30"), file());
    }

    /** 여러 칸이면 칸마다 한 줄이고 하나의 단추가 모두 되돌린다(S277). */
    @Test
    void T_TWO_123_lines() throws IOException {
        start(at("14:00"));
        cover(at("14:00"), at("15:00").minutes(90), at("16:00").minutes(120));
        assertEquals(List.of(List.of("시작 시각: 15:00을 16:00으로", "걸리는 시간: 90분을 120분으로")), texts());
        assertEquals("되돌리기", notes.notes.get(0).button.getText());
        press();
        assertEquals(List.of("가 15:00 90"), file());
    }

    /** 다른 앱이 또 바꾸거나 끝내거나 지웠으면 되돌리지 않은 까닭이 3초 보인다(S416, S418, S419). */
    @Test
    void T_TWO_124_whyNot() throws IOException {
        coverStart();
        a.app.refresh();
        a.save(at("16:00"), at("17:00"));
        why("17:00으로 바꿔서", "가 17:00 30");
        coverStart();
        a.app.refresh();
        new RewardController(a.data, a.app).complete(a.task("가"));
        why("끝내서", "가 16:00 30 끝");
        coverStart();
        a.app.refresh();
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        why("지워서", null);
    }

    private void why(String why, String saved) {
        press();
        assertEquals(List.of(List.of("그 사이 다른 창에서 " + why + " 되돌리지 않았어요")), texts());
        assertEquals(saved == null ? List.of("나 20:00 30") : List.of(saved, "나 20:00 30"), file());
        after(2.999);
        assertEquals(1, texts().size());
        after(0.001);
        assertEquals(List.of(), texts());
    }
}
