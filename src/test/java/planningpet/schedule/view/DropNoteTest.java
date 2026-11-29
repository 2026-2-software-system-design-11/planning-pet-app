package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JViewport;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;

/** 놓은 자리 옆 글 상자. 번호는 docs/porting/drag.md C2c 2절. 부모 판은 752 x 1232(시간표 높이)이고 보이는 칸은 y 440부터 높이 400이다. */
class DropNoteTest {
    private static final String TEXT = "11/18 14:00~14:30에 놓았어요";
    private final DropNote note = new DropNote();
    private final List<String> heard = new ArrayList<>();
    /** 글 상자의 폭과 높이, 오른쪽 끝과 보이는 아래 끝에서 상자 왼쪽 위가 갈 수 있는 가장 큰 자리. */
    private final int w;
    private final int h;
    private final int maxX;
    private final int maxY;

    DropNoteTest() {
        JPanel table = new JPanel(null);
        table.setPreferredSize(new Dimension(752, TimetablePanel.HOUR * TimetablePanel.HOURS));
        table.add(note);
        JViewport port = new JViewport();
        port.setView(table);
        Snap.layOut(port, 752, 400);
        port.setViewPosition(new Point(0, 440));
        note.text.setText(TEXT);
        w = note.getPreferredSize().width;
        h = note.getPreferredSize().height;
        maxX = 752 - w - 2;
        maxY = 840 - h - 2;
    }

    /** "되돌리기"가 있는 상자를 열고 자리를 돌려준다. */
    private Point open(int x, int y, int right, Rectangle block) {
        note.open(TEXT, () -> heard.add("되돌리기"), x, y, right, block);
        return note.getLocation();
    }

    @Test
    void eNote1Right() {
        assertEquals(new Point(300, 500), open(300, 500, 250, new Rectangle(201, 500, 98, 22)));
        assertEquals(new Dimension(w, h), note.getSize());
    }

    /** 오른쪽 자리가 하나라도 모자라면 right에 오른쪽 끝을 맞춘다. */
    @Test
    void eNote2Left() {
        assertEquals(new Point(maxX, 500), open(maxX, 500, 600, null));
        assertEquals(new Point(600 - w, 500), open(maxX + 1, 500, 600, new Rectangle(501, 500, 98, 22)));
    }

    /** 양쪽에 다 자리가 없으면 블록 바로 아래 2px에 블록 왼쪽 끝을 맞춘다. */
    @Test
    void eNote3Below() {
        assertEquals(new Point(101, 524), open(maxX + 1, 500, w - 1, new Rectangle(101, 500, 98, 22)));
        assertEquals(new Point(0, 500), open(maxX + 1, 500, w, new Rectangle(101, 500, 98, 22)));
    }

    /** 아래 보이는 칸 안에 자리가 없으면 블록 바로 위 2px에 뜨고, 판 위 끝을 넘으면 0이다. */
    @Test
    void eNote4Above() {
        Rectangle low = new Rectangle(101, maxY - 24, 98, 22);
        assertEquals(new Point(101, maxY), open(maxX + 1, low.y, 0, low));
        Rectangle lower = new Rectangle(101, maxY - 23, 98, 22);
        assertEquals(new Point(101, maxY - 23 - h - 2), open(maxX + 1, lower.y, 0, lower));
        assertEquals(new Point(101, 0), open(maxX + 1, 10, 0, new Rectangle(101, 10, 98, 1222)));
    }

    /** 블록 왼쪽 끝이 오른쪽 끝을 넘으면 판 안으로 민다. 블록이 없는 까닭 글은 왼쪽 끝 0에서 멈춘다. */
    @Test
    void eNote5PushIn() {
        assertEquals(new Point(maxX, 524), open(maxX + 1, 500, 0, new Rectangle(maxX + 40, 500, 98, 22)));
        note.open("지난 날에는 놓을 수 없어요", null, 760, 500, 10, null);
        assertEquals(new Point(0, 500), note.getLocation());
    }

    /** 보이는 칸 아래 끝에서는 상자 아래 끝이 보이는 칸 아래 끝 2px 위에 오게 올린다. */
    @Test
    void eNote6Lift() {
        assertEquals(new Point(300, maxY), open(300, maxY, 250, null));
        assertEquals(new Point(300, maxY), open(300, 1200, 250, null));
    }

    /** 되돌리기가 있으면 5초, 없으면 3초. 상자나 "되돌리기" 위에 올린 동안 멈추고 떼면 처음부터 다시, 다 되면 닫힌다. */
    @Test
    void eNote7Timer() {
        open(300, 500, 250, null);
        assertEquals(List.of(5000, true, true), List.of(note.timer.getInitialDelay(), note.timer.isRunning(), note.undo.isVisible()));
        for (JComponent c : List.of(note, note.undo)) {
            Input.mouse(c, MouseEvent.MOUSE_ENTERED);
            assertFalse(note.timer.isRunning());
            Input.mouse(c, MouseEvent.MOUSE_EXITED);
            assertTrue(note.timer.isRunning());
        }
        note.timer.getActionListeners()[0].actionPerformed(null);
        assertFalse(note.isVisible() || note.timer.isRunning());
        Input.mouse(note, MouseEvent.MOUSE_EXITED);
        assertFalse(note.timer.isRunning());
        note.open("지난 날에는 놓을 수 없어요", null, 300, 500, 250, null);
        assertEquals(List.of(3000, true, false), List.of(note.timer.getInitialDelay(), note.timer.isRunning(), note.undo.isVisible()));
    }

    /** "되돌리기"는 상자를 닫은 뒤 그 상자의 되돌리기를 한 번 부른다. 다시 연 상자는 새 되돌리기만 부른다. */
    @Test
    void eNote8Undo() {
        note.open(TEXT, () -> heard.add("앞 " + note.isVisible()), 300, 500, 250, null);
        open(300, 500, 250, null);
        note.undo.doClick();
        assertEquals(List.of("되돌리기"), heard);
        assertFalse(note.isVisible() || note.timer.isRunning());
        note.open(TEXT, () -> heard.add("닫힘 " + (note.isVisible() || note.timer.isRunning())), 300, 500, 250, null);
        note.undo.doClick();
        assertEquals(List.of("되돌리기", "닫힘 false"), heard);
    }
}
