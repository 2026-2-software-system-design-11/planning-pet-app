package planningpet.schedule.view;

import static java.awt.event.MouseEvent.MOUSE_DRAGGED;
import static java.awt.event.MouseEvent.MOUSE_PRESSED;
import static java.awt.event.MouseEvent.MOUSE_RELEASED;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;
import javax.swing.JLayeredPane;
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
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.TaskBook;
import planningpet.usage.MemoryUsageLog;

/** 끌고 있는 일을 다른 앱이 지움(D-157, #885). 한 파일을 읽은 앱 A와 B이고 B의 일정관리다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class DragGoneTest {
    private static final String NOW = "2026-11-17T10:00";
    private static final Point ON_TABLE = new Point(52 + 2 * 62 + 31, 622);
    @TempDir Path folder;
    private final List<String> placed = new ArrayList<>();
    private AppData other;
    private AppController a;
    private AppData data;
    private MemoryUsageLog log;
    private ScheduleScreen screen;
    private JRootPane root;
    private Component held;

    /** 11-18 과제와 11-19 빨래가 있고 과제 줄을 잡아 시간표 좌표 to로 끈다. */
    private void drag(Point to) throws IOException {
        SqliteDataStore one = new SqliteDataStore(folder, Apps.clock(NOW));
        one.save(Apps.data(NOW, task("과제", d(18)).id("과제").task(), task("빨래", d(19)).id("빨래").seq(2).task()));
        other = one.load().data();
        a = new AppController(other, one, e -> { });
        SqliteDataStore two = new SqliteDataStore(folder, Apps.clock(NOW));
        data = two.load().data();
        log = MemoryUsageLog.on(data, Apps.clock(NOW));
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

    private void edit(Consumer<TaskBook> edit) {
        assertTrue(a.change("바꾸기", () -> edit.accept(other.getBook())));
    }

    private void delete(String id) {
        edit(book -> book.delete(book.find(id), DeleteScope.ONLY_THIS));
    }

    /** 끄는 동안의 0.5초가 한 번 지남. */
    private void tick() {
        Arrays.stream(screen.untimed.watching.getActionListeners()).forEach(l -> l.actionPerformed(null));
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

    private boolean dragging() {
        return screen.untimed.lifted != null && screen.untimed.rolling != null && screen.untimed.watching != null;
    }

    /** 상자와 줄이 없어지고 글이 마우스 오른쪽 아래에 3초 보인다. 시간표 밖에서도 같다. 더 움직이거나 떼도 아무 일이 없다(S248). */
    @Test
    void T_LIVE_70_gone() throws Exception {
        for (Point to : List.of(ON_TABLE, new Point(-30, 600))) {
            edt(() -> {
                drag(to);
                assertTrue(dragging());
                delete("과제");
                tick();
                assertEquals("gone", log.only("task_drag_ended").get("outcome"));
                DropNote note = screen.untimed.lost;
                Point at = SwingUtilities.convertPoint(screen.table, to, root.getLayeredPane());
                assertEquals(List.of(true, "다른 창에서 지운 할 일이에요", false, 3000, root.getLayeredPane(), new Point(at.x + 12, at.y + 12)),
                        List.of(note.isVisible(), note.text.getText(), note.undo.isVisible(), note.timer.getInitialDelay(), note.getParent(), note.getLocation()));
                assertNull(screen.untimed.lifted);
                assertNull(screen.untimed.rolling);
                assertNull(screen.untimed.watching);
                assertNull(screen.table.dragText());
                assertEquals(List.of(1, 0), List.of(screen.untimed.getComponentCount(),
                        root.getLayeredPane().getComponentsInLayer(JLayeredPane.DRAG_LAYER).length));
                move(MOUSE_DRAGGED, ON_TABLE);
                move(MOUSE_RELEASED, ON_TABLE);
                assertEquals(List.of(List.of(), false, true), List.of(placed, dragging(), note.isVisible()));
                note.close();
            });
        }
    }

    /** 창 밖으로 끌어도 글이 창 안에 보인다. 오른쪽 밖은 오른쪽 끝 2px 안이고 왼쪽, 위, 아래 밖과 창 안의 자리는 전과 같다(S248). */
    @Test
    void T_LIVE_140_outside() throws Exception {
        Point right = new Point(1200, 600);
        Point inside = new Point(500, 622);
        for (Point to : List.of(right, new Point(-900, 600), new Point(52, 100), new Point(52, 2000), ON_TABLE, inside)) {
            edt(() -> {
                drag(to);
                delete("과제");
                tick();
                DropNote note = screen.untimed.lost;
                Point at = SwingUtilities.convertPoint(screen.table, to, root.getLayeredPane());
                int maxX = 804 - note.getWidth() - 2;
                int maxY = 564 - note.getHeight() - 2;
                int x = to == right ? maxX : at.x + 12 > maxX ? at.x - 12 - note.getWidth() : Math.max(0, at.x + 12);
                assertEquals(List.of(true, new Point(x, Math.max(0, Math.min(at.y + 12, maxY)))), List.of(note.isVisible(), note.getLocation()), to.toString());
                note.close();
            });
        }
    }

    /** 다른 앱이 그 일을 끝냄, 놓음, 옮김, 다른 일을 지움이면 끌기가 이어지고 줄과 값이 그대로다. 앱 하나도 같다. */
    @Test
    void T_LIVE_71_goesOn() throws Exception {
        List<Consumer<TaskBook>> edits = List.of(book -> { }, book -> book.find("과제").finish(d(17), 0, 0, null),
                book -> book.placeAt(book.find("과제"), d(18), 20 * 60, EditScope.ONLY_THIS),
                book -> book.update(book.find("과제"), task("과제", d(20)).draft(), EditScope.ONLY_THIS),
                book -> book.delete(book.find("빨래"), DeleteScope.ONLY_THIS));
        for (Consumer<TaskBook> e : edits) {
            edt(() -> {
                drag(ON_TABLE);
                Component row = screen.untimed.getComponent(0);
                edit(e);
                tick();
                assertEquals(List.of(true, true, 2, false), List.of(dragging(), screen.untimed.getComponent(0) == row, data.getBook().getTasks().size(),
                        screen.untimed.lost.isVisible()));
                move(MOUSE_RELEASED, ON_TABLE);
            });
        }
        assertEquals(5, placed.size());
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

    /** 다시 끌거나 다른 화면으로 가면 글을 닫는다. */
    @Test
    void T_LIVE_73_closes() throws Exception {
        edt(() -> {
            drag(ON_TABLE);
            delete("과제");
            tick();
            held = ((BorderLayout) ((Container) screen.untimed.getComponent(0)).getLayout()).getLayoutComponent(BorderLayout.CENTER);
            Input.mouse(held, MOUSE_PRESSED, 10, 10);
            move(MOUSE_DRAGGED, ON_TABLE);
            assertEquals(List.of(true, false), List.of(dragging(), screen.untimed.lost.isVisible()));
            delete("빨래");
            tick();
            assertTrue(screen.untimed.lost.isVisible());
            screen.shown = () -> false;
            screen.refresh();
            assertEquals(false, screen.untimed.lost.isVisible());
        });
    }
}
