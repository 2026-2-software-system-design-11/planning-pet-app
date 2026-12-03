package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.Examples;
import planningpet.app.model.MemoryStore;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Placement;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDiff;
import planningpet.schedule.model.TaskDraft;

/** 06 22번 "변경의 결과"의 일정 몫. 더함, 지움, 고침과 고치기 전 값은 최신 값에서 잰다. 한 파일을 읽은 두 실행 A와 B이고 화면은 없다. */
class TaskResultTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private Run a;
    private Run b;

    private static final class Run {
        final AppData data;
        final TaskController tasks;
        final RewardController reward;

        Run(AppData data, DataStore store) {
            this.data = data;
            AppController app = new AppController(data, store, e -> { });
            tasks = new TaskController(data, app);
            reward = new RewardController(data, app);
        }

        Task task(String id) {
            return data.getBook().find(id);
        }

        TaskDraft opened(String id) {
            return TaskDraft.of(task(id), d(16));
        }

        /** 연 값에서 시작 시각만 at으로 저장한다. */
        TaskSave at(String id, String at) {
            TaskDraft opened = opened(id);
            return tasks.update(task(id), opened, opened.at(LocalTime.parse(at)), o -> true, () -> EditScope.THIS_AND_AFTER);
        }

        TaskSave place(String id, int day, int hour) {
            return tasks.placeAt(task(id), d(day), hour * 60, o -> true, () -> EditScope.ONLY_THIS);
        }
    }

    /** 할 일 "가"와 매일 할 일 셋(16, 17, 18일). */
    private static AppData data() {
        return Apps.data(NOW, Stream.concat(Stream.of(task("가", d(16)).at("12:00").task()), Stream.of(16, 17, 18)
                .map(n -> task("매일" + n, d(n)).at("20:00").series("s", Repeat.DAILY).task())).toArray(Task[]::new));
    }

    private Run read() {
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        return new Run(store.load().data(), store);
    }

    @BeforeEach
    void start() throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(data());
        a = read();
        b = read();
    }

    /** 저장이 늘 실패하는 실행. */
    private static Run failing() {
        return failing(data());
    }

    private static Run failing(AppData data) {
        MemoryStore store = new MemoryStore();
        store.failing = true;
        return new Run(data, store);
    }

    /** 더한 날, 지운 id, 고친 일의 앞과 뒤 시각. */
    private static String text(TaskDiff diff) {
        return "+" + diff.added().stream().map(t -> t.getTitle() + t.getDate().getDayOfMonth()).toList()
                + " -" + diff.removed().stream().map(Task::getId).toList()
                + " " + diff.edited().stream().map(e -> e.before().getId() + " " + e.before().getStartTime() + ">" + e.after().getStartTime()).toList();
    }

    private static String text(Change<TaskDiff> c) {
        return c.failed() ? "실패" : c.changed() ? text(c.value()) : "그대로";
    }

    private static String text(TaskSave s) {
        return s.how() + " " + text(s.diff()) + (s.text() == null ? "" : " " + s.text());
    }

    @Test
    void T_SAVE_16_add() {
        TaskDraft three = task("운동", d(16)).series(null, Repeat.DAILY).until(d(18)).draft();
        assertEquals("SAVED +[운동16, 운동17, 운동18] -[] []", text(a.tasks.add(three, o -> true)));
        assertEquals("INVALID +[] -[] []", text(a.tasks.add(task("", d(16)).draft(), o -> true)));
        assertEquals("CANCELED +[] -[] []", text(a.tasks.add(task("나", d(16)).at("12:00").draft(), o -> false)));
        assertEquals("NOT_SAVED +[] -[] []", text(failing().tasks.add(three, o -> true)));
    }

    /** 앞 시각은 다른 앱이 바꾼 최신 값이고, 같은 값의 저장은 고친 것이 없다. 다른 앱이 지운 일의 저장은 더한 것이다. */
    @Test
    void T_SAVE_17_update() {
        a.at("가", "13:00");
        assertEquals("SAVED +[] -[] [가 13:00>14:00]", text(b.at("가", "14:00")));
        assertEquals("SAVED +[] -[] []", text(b.at("가", "14:00")));
        assertEquals("SAVED +[] -[] [매일17 20:00>21:00, 매일18 20:00>21:00]", text(a.at("매일17", "21:00")));
        TaskDraft opened = b.opened("가");
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        assertEquals("SAVED +[가16] -[] []", text(b.tasks.update(b.task("가"), opened, opened, o -> true, () -> null)));
        assertEquals("CANCELED +[] -[] []", text(b.tasks.update(b.task("매일16"), b.opened("매일16"), b.opened("매일16"), o -> true, () -> null)));
        assertEquals("NOT_SAVED +[] -[] []", text(failing().at("가", "13:00")));
    }

    /** 다른 앱이 먼저 빼거나 지우거나 끝냈으면 그대로다. 지운 일에는 끝냈는지와 보상이 최신 값으로 있다. */
    @Test
    void T_SAVE_18_clearTimeAndDelete() {
        assertEquals("+[] -[] [매일16 20:00>null, 매일17 20:00>null, 매일18 20:00>null]",
                text(a.tasks.clearTime(a.task("매일16"), EditScope.THIS_AND_AFTER)));
        assertEquals("그대로", text(b.tasks.clearTime(b.task("매일16"), EditScope.THIS_AND_AFTER)));
        a.reward.complete(a.task("가"));
        assertEquals("그대로", text(b.tasks.clearTime(b.task("가"), EditScope.ONLY_THIS)));
        Change<TaskDiff> gone = b.tasks.delete(b.task("가"), DeleteScope.ONLY_THIS);
        assertEquals("+[] -[가] []", text(gone));
        assertEquals(List.of(true, 10), List.of(gone.value().removed().get(0).isDone(), gone.value().removed().get(0).getRewardPoints()));
        assertEquals("그대로", text(a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS)));
        assertEquals("+[] -[매일17, 매일18] []", text(a.tasks.delete(a.task("매일17"), DeleteScope.THIS_AND_AFTER)));
        Run full = failing();
        assertEquals("실패", text(full.tasks.clearTime(full.task("가"), EditScope.ONLY_THIS)));
        assertEquals("실패", text(full.tasks.delete(full.task("가"), DeleteScope.ONLY_THIS)));
    }

    /** 놓을 수 없음, 취소, 저장 실패를 가르고 놓은 일의 앞 시각은 최신 값이다. 되돌리기는 돌린 일이고, 다시 누르면 고친 것이 없다. */
    @Test
    void T_SAVE_19_placeAndUndo() {
        a.at("가", "13:00");
        assertEquals("SAVED +[] -[] [가 13:00>15:00] 11/16 15:00~15:30에 놓았어요", text(b.place("가", 16, 15)));
        assertEquals("INVALID +[] -[] [] 지난 날에는 놓을 수 없어요", text(b.place("가", 15, 15)));
        assertEquals("SAVED +[] -[] [가 15:00>13:00]", text(b.tasks.undoPlace()));
        assertEquals("SAVED +[] -[] []", text(b.tasks.undoPlace()));
        assertEquals("CANCELED +[] -[] []", text(b.tasks.placeAt(b.task("가"), d(16), 20 * 60, o -> false, () -> null)));
        assertEquals("CANCELED +[] -[] []", text(b.tasks.placeAt(b.task("매일16"), d(16), 18 * 60, o -> true, () -> null)));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        assertEquals("INVALID +[] -[] []", text(b.place("가", 16, 15)));
        Run full = failing();
        assertEquals("NOT_SAVED +[] -[] []", text(full.place("가", 16, 15)));
        assertEquals("NOT_SAVED +[] -[] []", text(full.tasks.undoPlace()));
    }

    /** 덮은 칸의 되돌리기는 다른 앱의 값으로 돌린 일이다. 다시 누르면 돌릴 것이 없다. */
    @Test
    void T_SAVE_20_undoCovered() {
        List<Covered> covered = new ArrayList<>();
        b.tasks.setOnCovered(covered::add);
        TaskDraft opened = b.opened("가");
        a.at("가", "13:00");
        b.tasks.update(b.task("가"), opened, opened.at(LocalTime.of(14, 0)), o -> true, () -> null);
        assertEquals("SAVED +[] -[] [가 14:00>13:00]", text(b.tasks.undoCovered(covered.get(0), o -> true)));
        assertEquals("INVALID +[] -[] []", text(b.tasks.undoCovered(covered.get(0), o -> true)));
    }

    /** 예시 지우기는 지운 수와 고쳐서 남은 수다. 다른 앱이 먼저 지웠거나 취소했으면 그대로다. */
    @Test
    void T_SAVE_21_clearSamples() throws IOException {
        AppData first = Apps.data(NOW);
        Examples.fill(first);
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = read();
        b = read();
        Task sample = a.data.getBook().getTasks().stream().filter(t -> t.getSeriesId() == null).findFirst().orElseThrow();
        int all = Examples.samples(a.data).size();
        TaskDraft opened = TaskDraft.of(sample, d(16));
        a.tasks.update(sample, opened, opened.at(LocalTime.of(5, 0)), o -> true, () -> null);
        assertEquals(Change.none(), b.tasks.clearSamples(q -> false));
        assertEquals(new Change<>(false, new TaskController.Cleared(all - 1, 1)), b.tasks.clearSamples(q -> true));
        assertEquals(Change.none(), a.tasks.clearSamples(q -> true));
        AppData kept = Apps.data(NOW);
        Examples.fill(kept);
        assertEquals(new Change<>(true, null), failing(kept).tasks.clearSamples(q -> true));
    }

    /** 자동 배치는 놓은 일의 앞과 뒤이고, 저장 실패와 최신 값으로 놓을 수 없음을 가른다. */
    @Test
    void T_SAVE_22_applyPlacement() throws IOException {
        AppData first = Apps.data(NOW, task("가", d(16)).task());
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = read();
        b = read();
        Placement plan = AutoPlacer.place(b.data.getBook(), d(16), b.data.now());
        TaskController.Applied done = a.tasks.applyPlacement(AutoPlacer.place(a.data.getBook(), d(16), a.data.now()));
        assertEquals(List.of("가"), done.made().value().edited().stream().filter(e -> !e.before().timed() && e.after().timed())
                .map(e -> e.after().getId()).toList());
        TaskController.Applied again = b.tasks.applyPlacement(plan);
        assertEquals(List.of(false, Change.none()), List.of(again.saved(), again.made()));
        Run full = failing(Apps.data(NOW, task("가", d(16)).task()));
        assertEquals(new Change<>(true, null), full.tasks.applyPlacement(AutoPlacer.place(full.data.getBook(), d(16), full.data.now())).made());
    }
}
