package planningpet.schedule.view;

import static java.awt.event.MouseEvent.MOUSE_DRAGGED;
import static java.awt.event.MouseEvent.MOUSE_PRESSED;
import static java.awt.event.MouseEvent.MOUSE_RELEASED;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;

/** 끌고 있는 일을 다른 앱이 지움(D-157, #885). 한 파일을 읽은 앱 A와 B이고 B의 일정관리다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class DragGoneTest {
    private static final String NOW = "2026-11-17T10:00";
    private static final Point ON_TABLE = new Point(52 + 2 * 62 + 31, 622);
    @TempDir Path folder;
    private final List<String> placed = new ArrayList<>();
    private ScheduleScreen screen;
    private JRootPane root;
    private Component held;

    /** 11-18 과제와 11-19 빨래가 있고 과제 줄을 잡아 시간표 좌표 to로 끈다. */
    private void drag(Point to) throws IOException {
        SqliteDataStore one = new SqliteDataStore(folder, Apps.clock(NOW));
        one.save(Apps.data(NOW, task("과제", d(18)).id("과제").task(), task("빨래", d(19)).id("빨래").seq(2).task()));
        SqliteDataStore two = new SqliteDataStore(folder, Apps.clock(NOW));
        AppData data = two.load().data();
        AppController b = new AppController(data, two, e -> { });
        screen = new ScheduleScreen(data, b, new RewardController(data, b), Apps.clock(NOW));
        screen.onPlace = (t, day, minute) -> {
            placed.add(t.getTitle());
            return null;
        };
        data.onChange(screen::refresh);
        root = new JRootPane();
        root.setContentPane(screen);
        Snap.layOut(root, 804, 564);
        screen.refresh();
        Snap.layOut(root, 804, 564);
        screen.scroll.getViewport().setViewPosition(new Point(0, 572));
        held = ((BorderLayout) ((Container) screen.untimed.getComponent(0)).getLayout()).getLayoutComponent(BorderLayout.CENTER);
        Input.mouse(held, MOUSE_PRESSED, 10, 10);
        move(MOUSE_DRAGGED, to);
    }

    private void move(int id, Point p) {
        Point q = SwingUtilities.convertPoint(screen.table, p, held);
        Input.mouse(held, id, q.x, q.y);
    }

    private static void edt(Code code) throws Exception {
        FutureTask<Void> f = new FutureTask<>(() -> {
            code.run();
            return null;
        });
        SwingUtilities.invokeAndWait(f);
        f.get();
    }

    private interface Code {
        void run() throws Exception;
    }

    /** 끄는 동안만 본다. 누르기만 했거나 놓은 뒤에는 보지 않는다. 1초 안에 두 번 본다. */
    @Test
    void T_LIVE_72_whileDragging() throws Exception {
        edt(() -> {
            drag(ON_TABLE);
            assertTrue(screen.untimed.watching.isRunning() && screen.untimed.watching.getDelay() * 2 <= 1000
                    && screen.untimed.watching.getInitialDelay() * 2 <= 1000);
            move(MOUSE_RELEASED, ON_TABLE);
            assertNull(screen.untimed.watching);
            Input.mouse(held, MOUSE_PRESSED, 10, 10);
            assertNull(screen.untimed.watching);
        });
    }
}
