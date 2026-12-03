package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 06 22번 "다른 실행의 저장을 따라가기"(D-157). 창은 띄우지 않는다. */
class BusyTest {
    private final Busy busy = new Busy();

    @AfterEach
    void closeMenus() {
        MenuSelectionManager.defaultManager().clearSelectedPath();
    }

    private boolean after(int id, int held) {
        busy.eventDispatched(new MouseEvent(new JPanel(), id, 0, held, 0, 0, 1, false, MouseEvent.BUTTON1));
        return busy.now();
    }

    /** 마우스를 쓴 적이 없으면 없고 쓰면 그 뒤의 초다(#791). */
    @Test
    void idleSeconds() {
        assertNull(busy.idleSeconds());
        after(MouseEvent.MOUSE_MOVED, 0);
        assertTrue(busy.idleSeconds() < 5);
    }

    /** 어느 단추든 누르는 동안과 끄는 동안이고, 떼면 아니다. 둘을 누르면 둘 다 떼야 한다. */
    @Test
    void T_LIVE_6_pressed() {
        int left = InputEvent.BUTTON1_DOWN_MASK;
        int middle = InputEvent.BUTTON2_DOWN_MASK;
        int right = InputEvent.BUTTON3_DOWN_MASK;
        assertEquals(List.of(false, true, true, false, true, true, true, false), List.of(busy.now(),
                after(MouseEvent.MOUSE_PRESSED, left), after(MouseEvent.MOUSE_DRAGGED, left | InputEvent.SHIFT_DOWN_MASK),
                after(MouseEvent.MOUSE_RELEASED, InputEvent.SHIFT_DOWN_MASK), after(MouseEvent.MOUSE_PRESSED, middle),
                after(MouseEvent.MOUSE_PRESSED, middle | right), after(MouseEvent.MOUSE_RELEASED, right),
                after(MouseEvent.MOUSE_RELEASED, 0)));
    }

    /** 떼는 사건을 놓쳐도 다음 움직임에 풀린다. */
    @Test
    void T_LIVE_7_missedRelease() {
        assertEquals(List.of(true, false), List.of(after(MouseEvent.MOUSE_PRESSED, InputEvent.BUTTON1_DOWN_MASK),
                after(MouseEvent.MOUSE_MOVED, 0)));
    }

    @Test
    void T_LIVE_8_menu() {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem edit = menu.add(new JMenuItem("수정"));
        MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[] {menu, edit});
        assertEquals(true, busy.now());
        MenuSelectionManager.defaultManager().clearSelectedPath();
        assertEquals(false, busy.now());
    }
}
