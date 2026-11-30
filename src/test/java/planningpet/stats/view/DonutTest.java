package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.stats.model.Rate;

/** 계획 달성률 도넛. 번호는 docs/porting/stats-screen.md S9b 2절. 그림을 견주지 않고 셈한 값과 점 색을 본다. */
class DonutTest {
    /** 158x158 칸의 고리 가운데는 (79, 79)이고 고리 한가운데까지 64.5, 고리는 가운데에서 54~75다. */
    private static final int C = 79;

    private static BufferedImage painted(int done, int total, int w, int h) {
        Donut d = new Donut();
        d.set(new Rate(done, total));
        return Snap.paint(d, w, h);
    }

    /** 고리 위의 점이 청록 몫인지(빨강이 작다). 바탕 고리 TRACK은 빨강이 0xD7이다. */
    private static boolean mint(BufferedImage img, int x, int y) {
        return (img.getRGB(x, y) >> 16 & 0xFF) < 0x80;
    }

    private static int rgb(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) & 0xFFFFFF;
    }

    @Test
    void eDonut1CenterWords() {
        assertEquals("50%", Donut.percent(new Rate(1, 2)));
        assertEquals("(1 / 2)", Donut.count(new Rate(1, 2)));
        assertEquals("0%", Donut.percent(new Rate(0, 0)));
        assertEquals("(0 / 0)", Donut.count(new Rate(0, 0)));
        assertEquals("100%", Donut.percent(new Rate(3, 3)));
        assertEquals("(3 / 3)", Donut.count(new Rate(3, 3)));
        BufferedImage img = painted(1, 2, 158, 158);
        int ink = 0;
        for (int y = C - 30; y < C + 30; y++) {
            for (int x = C - 30; x < C + 30; x++) {
                ink += rgb(img, x, y) == (Theme.INK.getRGB() & 0xFFFFFF) ? 1 : 0;
            }
        }
        assertTrue(ink > 0, "흰 원판 가운데의 INK 글");
        assertEquals(Theme.CARD_TOP.getRGB() & 0xFFFFFF, rgb(img, C, C - 40), "글 위의 흰 원판");
    }

    @Test
    void eDonut2Fill() {
        int track = Theme.TRACK.getRGB() & 0xFFFFFF;
        BufferedImage none = painted(0, 4, 158, 158);
        for (int[] p : new int[][] {{C, 15}, {144, C}, {C, 144}, {15, C}}) {
            assertEquals(track, rgb(none, p[0], p[1]), "0이면 바탕 고리만");
        }
        BufferedImage quarter = painted(1, 4, 158, 158);
        assertTrue(mint(quarter, C + 45, C - 45), "1/4 오른쪽 위");
        assertTrue(mint(quarter, C - 6, 15), "1/4 위 끝 왼쪽의 둥근 끝");
        assertEquals(track, rgb(quarter, C, 144), "1/4 아래");
        assertEquals(track, rgb(quarter, 15, C), "1/4 왼쪽");
        BufferedImage half = painted(2, 4, 158, 158);
        assertTrue(mint(half, C + 45, C + 45), "1/2 오른쪽 아래");
        assertEquals(track, rgb(half, C - 45, C - 45), "1/2 왼쪽 위");
        BufferedImage full = painted(4, 4, 158, 158);
        for (int[] p : new int[][] {{C, 15}, {144, C}, {C, 144}, {15, C}, {C - 6, 15}}) {
            assertTrue(mint(full, p[0], p[1]), "1이면 원 전체 (" + p[0] + ", " + p[1] + ")");
        }
    }

    @Test
    void eDonut3Size() {
        assertEquals(150, Donut.side(158, 158));
        assertEquals(21, Donut.ring(150), 1e-9);
        assertEquals(152, Donut.side(240, 160));
        assertEquals(21.28, Donut.ring(152), 1e-9);
        assertEquals(92, Donut.side(100, 100));
        assertEquals(14, Donut.ring(92), 1e-9);
        BufferedImage wide = painted(0, 0, 240, 160);
        assertEquals(0, wide.getRGB(42, 80) >>> 24, "가로 가운데라 왼쪽 44까지 비어 있다");
        assertEquals(Theme.TRACK.getRGB() & 0xFFFFFF, rgb(wide, 54, 80), "고리 왼쪽");
    }

    @Test
    void eDonut4WordSizes() {
        int[][] want = {{158, 31, 13}, {300, 61, 24}, {100, 22, 13}};
        for (int[] s : want) {
            int big = Donut.big(Donut.inner(Donut.side(s[0], s[0])));
            assertEquals(s[1], big, s[0] + " 큰 글");
            assertEquals(s[2], Donut.small(big), s[0] + " 작은 글");
        }
        assertEquals(105.9, Donut.inner(150), 1e-9);
    }

    @Test
    void eDonut5TinyCells() {
        assertDoesNotThrow(() -> painted(1, 2, 0, 0));
        assertDoesNotThrow(() -> painted(1, 2, 20, 20));
    }

    @Test
    void eDonut6ShadowBelowDisc() {
        BufferedImage img = painted(0, 4, 158, 158);
        Color above = new Color(img.getRGB(C, C - 55));
        Color below = new Color(img.getRGB(C, C + 55));
        assertEquals(Theme.TRACK, above, "원판 위 고리는 TRACK 그대로");
        assertTrue(below.getRed() < above.getRed() && below.getGreen() < above.getGreen(), "원판 아래 고리는 그림자로 어둡다");
    }
}
