package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Icons;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;

/** 도넛 오른쪽의 한 줄. 번호는 docs/porting/stats-screen.md S9b 2절. 그림을 견주지 않고 점 색과 글 자리를 본다. */
class StatRowTest {
    /** 글 없이 150x38로 그린 줄. */
    private static BufferedImage bare(int kind) {
        return Snap.paint(new StatRow(kind, ""), 150, 38);
    }

    private static BufferedImage row(int kind, String name, String value, int w) {
        StatRow r = new StatRow(kind, name);
        r.value = value;
        return Snap.paint(r, w, 38);
    }

    /** INK 글의 픽셀(세 값이 모두 0x80 아래)이 놓인 상자(왼쪽, 위, 오른쪽 끝 + 1, 아래 끝 + 1). */
    private static int[] ink(BufferedImage img) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                Color c = new Color(img.getRGB(x, y), true);
                if (c.getAlpha() == 255 && Math.abs(c.getRed() - Theme.INK.getRed()) <= 45 && Math.abs(c.getGreen() - Theme.INK.getGreen()) <= 45 && Math.abs(c.getBlue() - Theme.INK.getBlue()) <= 45) {
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.min(b[1], y);
                    b[2] = Math.max(b[2], x + 1);
                    b[3] = Math.max(b[3], y + 1);
                }
            }
        }
        return b;
    }

    /** 아이콘 자리(10, 8, 20, 20)에 청록 픽셀이 있는지. */
    private static boolean mintIcon(BufferedImage img) {
        for (int y = 8; y < 28; y++) {
            for (int x = 10; x < 30; x++) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getGreen() - c.getRed() >= 25 && Math.abs(c.getRed() - Theme.MINT_DEEP.getRed()) <= 25 && Math.abs(c.getGreen() - Theme.MINT_DEEP.getGreen()) <= 25 && Math.abs(c.getBlue() - Theme.MINT_DEEP.getBlue()) <= 25) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 줄 바탕 위 (10, 8)에 크기 20으로 그린 아이콘의 픽셀. */
    private static int[] icon(Icons.Kind icon, StatsArt.Kind art, Color color) {
        BufferedImage img = new BufferedImage(154, 42, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        StatsArt.smooth(g);
        g.setColor(StatRow.FILL);
        g.fillRect(10, 8, 20, 20);
        if (icon != null) {
            Icons.draw(g, icon, 10, 8, 20, color);
        } else {
            StatsArt.draw(g, art, 10, 8, 20, color);
        }
        g.dispose();
        return img.getRGB(10, 8, 20, 20, null, 0, 20);
    }

    @Test
    void eSrow1IconPerKind() {
        assertArrayEquals(icon(Icons.Kind.CHECK, null, Theme.MINT_DEEP),
                bare(StatRow.DONE).getRGB(10, 8, 20, 20, null, 0, 20), "완료");
        assertArrayEquals(icon(null, StatsArt.Kind.RING, Theme.MINT_DEEP),
                bare(StatRow.LEFT).getRGB(10, 8, 20, 20, null, 0, 20), "미완료");
        assertArrayEquals(icon(Icons.Kind.CALENDAR, null, Theme.SATURDAY),
                bare(StatRow.TOTAL).getRGB(10, 8, 20, 20, null, 0, 20), "총");
    }

    @Test
    void eSrow2Fill() {
        BufferedImage bare = bare(StatRow.DONE);
        assertEquals(StatRow.FILL.getRGB(), bare.getRGB(75, 19), "바탕");
        Color edge = new Color(bare.getRGB(75, 0), true);
        assertTrue(edge.getAlpha() > 0 && Math.abs(edge.getRed() - Theme.CARD_EDGE.getRed()) <= 2
                && Math.abs(edge.getBlue() - Theme.CARD_EDGE.getBlue()) <= 2, "위 테두리 CARD_EDGE " + edge);
    }

    @Test
    void eSrow2NameAndValue() {
        int[] name = ink(row(StatRow.DONE, "완료한 일정", "", 150));
        assertTrue(name[0] >= 37 && name[0] <= 39, "이름 왼쪽 " + name[0]);
        assertTrue(name[1] >= 9 && name[3] <= 24, "이름 높이 " + name[1] + "~" + name[3]);
        int[] value = ink(row(StatRow.DONE, "", "12개", 150));
        assertTrue(value[2] >= 136 && value[2] <= 138, "값 오른쪽 끝 " + value[2]);
        assertTrue(value[1] >= 9 && value[3] <= 24, "값 높이 " + value[1] + "~" + value[3]);
    }

    @Test
    void eSrow3PreferredSize() {
        assertEquals(new Dimension(150, 38), new StatRow(StatRow.TOTAL, "총 일정").getPreferredSize());
    }

    @Test
    void eSrow4NarrowRow() {
        int[] alone = ink(row(StatRow.DONE, "완료한 일정", "", 149));
        BufferedImage roomy = row(StatRow.DONE, "완료한 일정", "120개", 149);
        assertTrue(mintIcon(roomy), "120개는 아이콘이 남는다");
        assertEquals(alone[0], ink(roomy)[0], "120개는 이름 자리가 그대로");
        for (String v : List.of("200개", "1000개")) {
            BufferedImage img = row(StatRow.DONE, "완료한 일정", v, 149);
            int start = ink(img)[0];
            assertFalse(mintIcon(img), v + "는 아이콘을 뺀다");
            assertTrue(start >= 10 && start <= 12, v + " 이름 왼쪽 " + start);
            assertTrue(start + alone[2] - alone[0] < ink(row(StatRow.DONE, "", v, 149))[0], v + " 이름과 값이 떨어진다");
        }
    }

    @Test
    void eSrow5SmallerWords() {
        int[] full = ink(row(StatRow.DONE, "완료한 일정", "1000개", 149));
        BufferedImage img = row(StatRow.DONE, "완료한 일정", "1000개", 130);
        int[] small = ink(img);
        assertFalse(mintIcon(img), "아이콘을 뺀다");
        assertTrue(small[0] >= 10 && small[0] <= 12, "이름 왼쪽 " + small[0]);
        assertTrue(small[3] - small[1] < full[3] - full[1], "한 단계 작은 글");
        boolean gap = false;
        for (int x = small[0] + 45; x < small[2] - 40; x++) {
            BufferedImage col = img.getSubimage(x, 0, 1, img.getHeight());
            gap |= ink(col)[2] < 0;
        }
        assertTrue(gap, "작게 한 이름과 값 사이에 빈 칸이 있다");
    }
}
