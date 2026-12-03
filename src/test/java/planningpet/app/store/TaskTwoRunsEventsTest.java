package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.controller.TaskController.SamplePlace;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.usage.MemoryUsageLog;

/** 한 파일을 읽은 두 앱에서 일정을 고치고 지운 것과 예시 지우기의 사용 기록(docs/data/events-d.md). */
class TaskTwoRunsEventsTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private Run a;
    private Run b;

    private static final class Run {
        final AppData data;
        final MemoryUsageLog log;
        final TaskController tasks;

        Run(SqliteDataStore store) {
            data = store.load().data();
            log = MemoryUsageLog.on(data, Apps.clock(NOW));
            tasks = new TaskController(data, new AppController(data, store, e -> { }));
        }

        Task first() {
            return data.getBook().getTasks().get(0);
        }

        TaskDraft opened() {
            return TaskDraft.of(first(), d(16));
        }

        void save(TaskDraft opened, int hour) {
            tasks.update(first(), opened, opened.at(LocalTime.of(hour, 0)), o -> true, () -> null);
        }
    }

    private void open(AppData data) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(data);
        a = new Run(new SqliteDataStore(folder, Apps.clock(NOW)));
        b = new Run(new SqliteDataStore(folder, Apps.clock(NOW)));
    }

    @BeforeEach
    void start() throws IOException {
        open(Apps.data(NOW, task("가", d(16)).at("12:00").task()));
    }

    private static List<Object> of(Map<String, Object> got, String... keys) {
        return List.of(keys).stream().map(k -> got.getOrDefault(k, "없음")).toList();
    }

    /** 앞 값은 다른 앱이 저장한 최신 값이고, 같은 값의 저장은 없다. */
    @Test
    void latest() {
        TaskDraft opened = b.opened();
        a.save(a.opened(), 13);
        b.save(opened, 15);
        b.save(b.opened(), 15);
        assertEquals(120L, b.log.only("task_updated").get("start_shift_minutes"));
    }

    /** 다른 앱이 지운 일의 저장은 되살림이고 앞 값이 없다. */
    @Test
    void revived() {
        Task held = b.first();
        TaskDraft opened = b.opened();
        a.tasks.delete(a.first(), DeleteScope.ONLY_THIS);
        b.tasks.update(held, opened, opened.at(LocalTime.of(15, 0)), o -> true, () -> null);
        assertEquals(List.of(true, List.of(), 0L, 900L, "없음"),
                of(b.log.only("task_updated"), "revived", "changed", "series_affected", "start_after", "date_shift_days"));
        assertEquals(List.of(), b.log.all("task_added"));
    }

    /** 다른 앱이 이미 지운 일을 지우면 없다. */
    @Test
    void deletedFirst() {
        Task held = b.first();
        a.tasks.delete(a.first(), DeleteScope.ONLY_THIS);
        b.tasks.delete(held, DeleteScope.ONLY_THIS);
        assertEquals(List.of(), b.log.names());
        assertEquals(1, a.log.all("task_deleted").size());
    }

    @Test
    void covered() {
        List<Covered> covered = new ArrayList<>();
        b.tasks.setOnCovered(covered::add);
        TaskDraft opened = b.opened();
        a.save(a.opened(), 13);
        b.save(opened, 14);
        b.tasks.undoCovered(covered.get(0), o -> true);
        b.tasks.undoCovered(covered.get(0), o -> true);
        assertEquals(List.of(List.of("dialog", 60L), List.of("covered", -60L)),
                b.log.all("task_updated").stream().map(m -> of(m, "via", "start_shift_minutes")).toList());
    }

    /** 지운 수는 저장할 때의 수이고, 취소하거나 다른 앱이 먼저 지웠으면 없다. */
    @Test
    void samples() throws IOException {
        AppData first = Apps.data(NOW);
        Examples.fill(first);
        open(first);
        int all = Examples.samples(a.data).size();
        b.tasks.clearSamples(q -> false, SamplePlace.SETTINGS);
        b.tasks.clearSamples(q -> {
            a.tasks.clearSamples(x -> true, SamplePlace.HOME);
            return true;
        }, SamplePlace.SETTINGS);
        assertEquals(Map.of("place", "home", "deleted_count", (long) all, "kept_edited", 0L), a.log.only("samples_cleared"));
        assertEquals(List.of(), b.log.names());
        assertEquals(List.of(), a.log.all("task_deleted"));
    }
}
