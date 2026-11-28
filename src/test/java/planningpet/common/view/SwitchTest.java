package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/** 켜고 끄는 스위치. 번호는 docs/porting/room.md S7c2 2절. 그림을 프로토타입과 견주지 않고 크기와 칠한 색을 본다. */
class SwitchTest {
    private static Switch sw(boolean on, boolean enabled, boolean rollover) {
        Switch s = new Switch("미리보기", Icons.Kind.EYE, on);
        s.setEnabled(enabled);
        s.getModel().setRollover(rollover);
        return s;
    }

    private static BufferedImage paint(Switch s) {
        Dimension d = s.getPreferredSize();
        return Snap.paint(s, d.width, d.height);
    }

    /** 트랙 왼쪽 위 (트랙 x, 트랙 y). 높이 40이면 트랙 y는 10이다. */
    private static int tx(Switch s) {
        return s.getPreferredSize().width - 12 - Switch.TRACK_W;
    }

    /** 바라는 크기는 글 폭 + 102와 40이고 글꼴은 굵은 13이다. */
    @Test
    void eSwitch1Size() {
        Switch s = sw(true, true, false);
        assertEquals(Theme.bold(13), s.getFont());
        int text = s.getFontMetrics(Theme.bold(13)).stringWidth("미리보기");
        assertEquals(new Dimension(text + 102, 40), s.getPreferredSize());
    }

    /** 켜면 트랙이 MINT_TOP에서 MINT_DEEP으로 칠해지고 테두리가 MINT_DEEP, 흰 손잡이 16이 오른쪽이다. */
    @Test
    void eSwitch2On() {
        Switch s = sw(true, true, false);
        BufferedImage im = paint(s);
        int x = tx(s);
        BufferedImage col = new BufferedImage(1, 40, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = col.createGraphics();
        g.setPaint(new GradientPaint(0, 10, Theme.MINT_TOP, 0, 30, Theme.MINT_DEEP));
        g.fillRect(0, 0, 1, 40);
        g.dispose();
        assertEquals(col.getRGB(0, 20), im.getRGB(x + 8, 20), "트랙 가운데 높이");
        assertEquals(Theme.MINT_DEEP.getRGB(), im.getRGB(x + 18, 10), "테두리 위");
        assertEquals(Color.WHITE.getRGB(), im.getRGB(x + 26, 20), "손잡이 오른쪽");
    }

    /** 끄면 트랙이 TRACK, 테두리가 CARD_LINE, 손잡이가 왼쪽이다. */
    @Test
    void eSwitch3Off() {
        Switch s = sw(false, true, false);
        BufferedImage im = paint(s);
        int x = tx(s);
        assertEquals(Theme.TRACK.getRGB(), im.getRGB(x + 26, 20), "손잡이가 없는 오른쪽");
        assertEquals(Theme.CARD_LINE.getRGB(), im.getRGB(x + 18, 10), "테두리 위");
        assertEquals(Color.WHITE.getRGB(), im.getRGB(x + 10, 20), "손잡이 왼쪽");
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
