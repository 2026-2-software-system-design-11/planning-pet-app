package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;

/** 계획 달성률 도넛. 번호는 docs/porting/stats-screen.md S9b 2절. 그림을 견주지 않고 셈한 값과 점 색을 본다. */
class DonutTest {
    private static int rgb(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) & 0xFFFFFF;
    }

    @Test
    void eDonut3Size() {
        assertEquals(150, Donut.side(158, 158));
        assertEquals(21, Donut.ring(150), 1e-9);
        assertEquals(152, Donut.side(240, 160));
        assertEquals(21.28, Donut.ring(152), 1e-9);
        assertEquals(92, Donut.side(100, 100));
        assertEquals(14, Donut.ring(92), 1e-9);
        BufferedImage wide = Snap.paint(new Donut(), 240, 160);
        assertEquals(0, wide.getRGB(42, 80) >>> 24, "가로 가운데라 왼쪽 44까지 비어 있다");
        assertEquals(Theme.TRACK.getRGB() & 0xFFFFFF, rgb(wide, 54, 80), "고리 왼쪽");
    }

    @Test
    void eDonut5TinyCells() {
        assertDoesNotThrow(() -> Snap.paint(new Donut(), 0, 0));
        assertDoesNotThrow(() -> Snap.paint(new Donut(), 20, 20));
    }
}
