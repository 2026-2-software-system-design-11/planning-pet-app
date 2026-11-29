package planningpet.schedule.view;

import static java.awt.event.MouseEvent.MOUSE_DRAGGED;
import static java.awt.event.MouseEvent.MOUSE_PRESSED;
import static java.awt.event.MouseEvent.MOUSE_RELEASED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Point;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;

/**
 * 목록 줄 끌기. 번호는 docs/porting/drag.md C2f 2절. 앱 창 1000x680의 일정관리(804 x 564)를 뿌리 판에 넣어 배치하고 시간표 맨 위는
 * 13:00이다. 굴림 타이머가 끼어들지 않게 이벤트 스레드에서 한 번에 본다. 놓기는 C2b라 받은 값을 적는 가짜 놓기 함수를 넣는다.
 */
@ExtendWith(ThemeOn.class)
class TaskRowDragTest {
    private AppData data;
    private ScheduleScreen screen;
    private JRootPane root;

    /** 앱 시각 now의 일정관리를 뿌리 판에 넣어 804 x 564로 배치하고 시간표 맨 위를 13:00에 둔다. */
    private void open(String now, Task... tasks) {
        data = Apps.data(now, tasks);
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        screen = new ScheduleScreen(data, app, new RewardController(data, app), Apps.clock(now));
        root = new JRootPane();
        root.setContentPane(screen);
        Snap.layOut(root, 804, 564);
        screen.refresh();
        Snap.layOut(root, 804, 564);
        screen.scroll.getViewport().setViewPosition(new Point(0, 572));
    }

    private JComponent row(int i) {
        return (JComponent) screen.untimed.getComponent(i);
    }

    /** i번째 줄의 제목 칸. */
    private JComponent title(int i) {
        return (JComponent) ((BorderLayout) row(i).getLayout()).getLayoutComponent(BorderLayout.CENTER);
    }

    /** day일 칸의 가운데, 14:08 자리(시간표 좌표, 앱 하루의 분 848). */
    private static Point at(int day) {
        return new Point(52 + (day - 16) * 62 + 31, 622);
    }

    /** c를 (10, 10)에서 누르고 시간표 좌표 to로 끈다. */
    private void drag(Component c, Point... to) {
        Input.mouse(c, MOUSE_PRESSED, 10, 10);
        for (Point p : to) {
            move(c, MOUSE_DRAGGED, p);
        }
    }

    /** 시간표 좌표 p를 c의 좌표로 바꿔 마우스 사건 하나를 보낸다. */
    private void move(Component c, int id, Point p) {
        Point q = SwingUtilities.convertPoint(screen.table, p, c);
        Input.mouse(c, id, q.x, q.y);
    }

    /** 진한(알파 255) 화소가 있는가. 흐린 줄은 겹쳐 그린 칸마다 알파 0.4라 255에 닿지 않는다. */
    private static boolean dark(JComponent c) {
        return Arrays.stream(Snap.pixels(Snap.paint(c))).anyMatch(p -> p >>> 24 == 255);
    }

    private static void edt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    /** 기간 할 일의 첫날 줄을 끌면 마감 날 줄도 흐리다. */
    @Test
    void eDrag1BothPeriodRows() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("P", d(17)).period(d(17), d(20)).task());
            drag(title(0), at(18));
            assertEquals(List.of(false, false), List.of(dark(row(0)), dark(row(1))));
            move(title(0), MOUSE_RELEASED, new Point(100, 562));
        });
    }
}
