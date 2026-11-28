package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Cursor;
import java.awt.Dimension;
import org.junit.jupiter.api.Test;

/** 켜고 끄는 스위치. 번호는 docs/porting/room.md S7c2 2절. 그림을 프로토타입과 견주지 않고 크기와 칠한 색을 본다. */
class SwitchTest {
    private static Switch sw(boolean on, boolean enabled, boolean rollover) {
        Switch s = new Switch("미리보기", Icons.Kind.EYE, on);
        s.setEnabled(enabled);
        s.getModel().setRollover(rollover);
        return s;
    }

    /** 바라는 크기는 글 폭 + 102와 40이고 글꼴은 굵은 13이다. */
    @Test
    void eSwitch1Size() {
        Switch s = sw(true, true, false);
        assertEquals(Theme.bold(13), s.getFont());
        int text = s.getFontMetrics(Theme.bold(13)).stringWidth("미리보기");
        assertEquals(new Dimension(text + 102, 40), s.getPreferredSize());
    }

    /** 바탕과 테두리, 기본 초점을 그리지 않는다. 손 커서이고 누르면 켬과 끔이 바뀐다. */
    @Test
    void eSwitch5CursorAndToggle() {
        Switch s = sw(false, true, false);
        assertFalse(s.isOpaque());
        assertFalse(s.isContentAreaFilled());
        assertFalse(s.isBorderPainted());
        assertFalse(s.isFocusPainted());
        assertTrue(s.isRolloverEnabled());
        assertEquals(Cursor.HAND_CURSOR, s.getCursor().getType());
        s.doClick();
        assertTrue(s.isSelected());
        s.doClick();
        assertFalse(s.isSelected());
    }
}
