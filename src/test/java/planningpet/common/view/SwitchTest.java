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

    /** 두 픽셀의 RGB가 채널마다 2 안쪽인지. 반투명하게 덮인 가장자리 픽셀은 섞을 때 반올림으로 1, 2씩 어긋난다. */
    private static boolean near(int a, int b) {
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)) > 2) {
                return false;
            }
        }
        return true;
    }

    /**
     * 상자 (x0, y0)부터 w x h 안에서 가장 진하게 칠한 픽셀의 알파가 color와 같고 RGB가 near인지. 그보다 진한 픽셀이 없다는 뜻이다.
     * 가장자리의 옅은 픽셀은 섞을 때 반올림으로 색이 더 어긋나 보지 않는다.
     */
    private static void inkOnly(BufferedImage im, int x0, int y0, int w, int h, Color color) {
        int most = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                most = im.getRGB(x, y) >>> 24 > most >>> 24 ? im.getRGB(x, y) : most;
            }
        }
        assertEquals(color.getAlpha(), most >>> 24);
        assertTrue(near(color.getRGB(), most), Integer.toHexString(most));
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

    /**
     * 마우스를 올리면 MINT_PALE 알약 바탕이 뜬다. 비활성이면 바탕이 없고 아이콘과 글이 INK_DIM, 켜져 있어도 트랙이 TRACK이다. 테두리와
     * 손잡이는 켬 그대로다.
     */
    @Test
    void eSwitch4RolloverAndDisabled() {
        Switch over = sw(false, true, true);
        assertEquals(Theme.MINT_PALE.getRGB(), paint(over).getRGB(tx(over) / 2, 4));
        assertEquals(0, paint(sw(false, true, false)).getRGB(tx(over) / 2, 4));
        inkOnly(paint(sw(true, true, false)), 14, 10, 20, 20, Theme.ICON);
        Switch off = sw(true, false, true);
        BufferedImage im = paint(off);
        int x = tx(off);
        assertEquals(0, im.getRGB(x / 2, 4), "바탕 없음");
        inkOnly(im, 14, 10, 20, 20, Theme.INK_DIM);
        inkOnly(im, 42, 4, x - 54, 32, Theme.INK_DIM);
        assertEquals(Theme.TRACK.getRGB(), im.getRGB(x + 8, 20));
        assertEquals(Theme.MINT_DEEP.getRGB(), im.getRGB(x + 18, 10));
        assertEquals(Color.WHITE.getRGB(), im.getRGB(x + 26, 20));
    }

    /** 초점이 있으면 (1, 3)부터 폭 - 3, 높이 - 7의 고리(Theme.FOCUS_RING)다. 비활성이면 없다. 손 커서이고 누르면 켬과 끔이 바뀐다. */
    @Test
    void eSwitch5FocusCursorAndToggle() {
        Switch s = sw(false, true, false);
        Switch off = sw(false, false, false);
        try (Input.Focus focus = Input.focus()) {
            assertEquals(0, paint(s).getRGB(tx(s) / 2, 3));
            focus.own(s);
            int ring = paint(s).getRGB(tx(s) / 2, 3);
            assertEquals(Theme.FOCUS_RING.getAlpha(), ring >>> 24);
            assertTrue(near(Switch.FOCUS.getRGB(), ring), Integer.toHexString(ring));
            focus.own(off);
            assertEquals(0, paint(off).getRGB(tx(off) / 2, 3));
        }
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
