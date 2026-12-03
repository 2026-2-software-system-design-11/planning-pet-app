package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.MemoryStore;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.controller.TaskSave;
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

        Run(AppData data, DataStore store) {
            this.data = data;
            AppController app = new AppController(data, store, e -> { });
            tasks = new TaskController(data, app);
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
        MemoryStore store = new MemoryStore();
        store.failing = true;
        return new Run(data(), store);
    }

    /** 더한 날, 지운 id, 고친 일의 앞과 뒤 시각. */
    private static String text(TaskDiff diff) {
        return "+" + diff.added().stream().map(t -> t.getTitle() + t.getDate().getDayOfMonth()).toList()
                + " -" + diff.removed().stream().map(Task::getId).toList()
                + " " + diff.edited().stream().map(e -> e.before().getId() + " " + e.before().getStartTime() + ">" + e.after().getStartTime()).toList();
    }

    private static String text(TaskSave s) {
        return s.how() + " " + text(s.diff());
    }

    @Test
    void T_SAVE_16_add() {
        TaskDraft three = task("운동", d(16)).series(null, Repeat.DAILY).until(d(18)).draft();
        assertEquals("SAVED +[운동16, 운동17, 운동18] -[] []", text(a.tasks.add(three, o -> true)));
        assertEquals("INVALID +[] -[] []", text(a.tasks.add(task("", d(16)).draft(), o -> true)));
        assertEquals("CANCELED +[] -[] []", text(a.tasks.add(task("나", d(16)).at("12:00").draft(), o -> false)));
        assertEquals("NOT_SAVED +[] -[] []", text(failing().tasks.add(three, o -> true)));
    }
}
