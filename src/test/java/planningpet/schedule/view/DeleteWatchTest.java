package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 한 파일을 읽은 두 앱. B의 삭제 창이 떠 있는 동안 A가 바꾼다(06 5번, D-145). 창은 띄우지 않고 타이머가 부르는 일을 부른다. */
@ExtendWith(ThemeOn.class)
class DeleteWatchTest {
    private static final String NOW = "2026-11-18T10:00";
    @TempDir
    Path folder;
    private Run a;
    private JOptionPane pane;
    private Runnable tick;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, e -> { });
        final RewardController reward = new RewardController(data, app);
        final TaskController tasks = new TaskController(data, app);
        final Task task = data.getBook().getTasks().get(0);
    }

    private void start() throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, task("통계 과제", d(18)).task()));
        a = new Run();
        Run b = new Run();
        pane = TaskDialog.deletePane(b.task);
        tick = TaskDialog.follow(pane, b.task, () -> b.tasks.latest(b.task));
    }

    /** 0.5초 뒤의 글. */
    private String ticked() {
        tick.run();
        return text(pane);
    }

    private static String text(Container in) {
        String out = "";
        for (Component c : in.getComponents()) {
            out += c instanceof JLabel l && l.getText() != null ? l.getText() : c instanceof Container k ? text(k) : "";
        }
        return out;
    }

    @Test
    void tDel5TwoRuns() throws Exception {
        start();
        a.reward.complete(a.task);
        assertEquals("'통계 과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요? 받은 10P는 남아요", ticked());
        a.reward.uncomplete(a.task);
        assertEquals("'통계 과제'를 삭제할까요?", ticked());
        a.tasks.update(a.task, TaskDraft.of(a.task, d(18)), task("과제", d(18)).draft(), o -> true, () -> EditScope.ONLY_THIS);
        a.reward.complete(a.task);
        assertEquals("'통계 과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요? 받은 10P는 남아요", ticked());
    }

    @Test
    void tDel7Locked() throws Exception {
        start();
        a.reward.complete(a.task);
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("planningpet.db"))) {
            held.createStatement().execute("BEGIN EXCLUSIVE");
            long from = System.nanoTime();
            assertEquals("'통계 과제'를 삭제할까요?", ticked());
            assertTrue(System.nanoTime() - from < 1_500_000_000L);
        }
        assertEquals("'통계 과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요? 받은 10P는 남아요", ticked());
    }
}
