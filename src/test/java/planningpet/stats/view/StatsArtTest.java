package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import javax.swing.Icon;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.schedule.model.Category;

/** 통계 화면만 쓰는 그림. 번호는 docs/porting/stats-screen.md S9a 2절. 그림을 프로토타입과 견주지 않고 칠한 상자와 색을 본다. */
class StatsArtTest {
    /** 종마다 24 칸 격자에서 선 굵기의 반을 더한 칠한 상자(왼쪽, 위, 오른쪽, 아래). 굵기는 2, 2.2, 2.4, 1.9, 2.8이다. */
    private static final Map<StatsArt.Kind, double[]> GRID_BOX = Map.of(
            StatsArt.Kind.TARGET, new double[] {1.4, 1.4, 22.6, 22.6},
            StatsArt.Kind.PIE, new double[] {2, 2, 22, 22},
            StatsArt.Kind.SWAP, new double[] {1.8, 2.8, 22.2, 21.2},
            StatsArt.Kind.HELP, new double[] {1.55, 1.55, 22.45, 22.45},
            StatsArt.Kind.LEFT, new double[] {6.6, 4.1, 15.9, 19.9},
            StatsArt.Kind.RIGHT, new double[] {8.1, 4.1, 17.4, 19.9},
            StatsArt.Kind.RING, new double[] {1.3, 1.3, 22.7, 22.7});

    /** (at, at)에 size로 그린 그림. */
    private static BufferedImage drawn(StatsArt.Kind kind, int at, int size, Color color) {
        BufferedImage img = new BufferedImage(size + 2 * at, size + 2 * at, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        StatsArt.draw(g, kind, at, at, size, color);
        g.dispose();
        return img;
    }

    /** 알파가 min 이상인 픽셀의 상자(왼쪽, 위, 오른쪽 끝 + 1, 아래 끝 + 1). 없으면 null. */
    private static int[] box(BufferedImage img, int min) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (img.getRGB(x, y) >>> 24 >= min) {
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.min(b[1], y);
                    b[2] = Math.max(b[2], x + 1);
                    b[3] = Math.max(b[3], y + 1);
                }
            }
        }
        return b[2] < 0 ? null : b;
    }

    /** 칠한 픽셀이 모두 (at, at)에서 size 상자 안이고 RGB가 color다. 칠한 픽셀 수를 돌려준다. */
    private static int paintedInBox(BufferedImage img, int at, int size, Color color, String name) {
        int painted = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                if (argb >>> 24 == 0) {
                    continue;
                }
                painted++;
                assertTrue(x >= at && y >= at && x < at + size && y < at + size, name + " 상자 밖 (" + x + ", " + y + ")");
                assertEquals(color.getRGB() & 0xFFFFFF, argb & 0xFFFFFF, name + " 색");
            }
        }
        return painted;
    }

    @Test
    void eSart1KindsScaleGridWithStroke() {
        assertEquals(EnumSet.range(StatsArt.Kind.TARGET, StatsArt.Kind.RING), GRID_BOX.keySet());
        for (StatsArt.Kind k : GRID_BOX.keySet()) {
            BufferedImage img = drawn(k, 3, 480, Color.RED);
            assertTrue(paintedInBox(img, 3, 480, Color.RED, k.toString()) > 0, k + " 칠함");
            int[] got = box(img, 128);
            double[] want = GRID_BOX.get(k);
            for (int i = 0; i < 4; i++) {
                assertEquals(want[i] * 20, got[i] - 3, 1, k + " 상자 " + i);
            }
        }
    }

    @Test
    void eSart5CategoryIconsInBox() {
        for (StatsArt.Kind k : EnumSet.range(StatsArt.Kind.BOOK, StatsArt.Kind.TAG)) {
            BufferedImage img = drawn(k, 3, 480, Color.RED);
            assertTrue(paintedInBox(img, 3, 480, Color.RED, k.toString()) > 0, k + " 칠함");
            int[] got = box(img, 128);
            assertTrue(got[2] - got[0] > 200 && got[3] - got[1] > 200, k + " 크기만큼 늘림 " + Arrays.toString(got));
        }
    }

    /** 유형 모양 표(E-KIND-2). 값은 디자인 시스템 10절과 같다. */
    @Test
    void eKind2CategoryLooks() {
        Map<Category, StatsArt.Look> want = Map.of(
                Category.STUDY, look(StatsArt.Kind.BOOK, 0x3A8EDB, 0x62E2B6, 0x2CC490),
                Category.EXERCISE, look(StatsArt.Kind.DUMBBELL, 0xE55C64, 0x6CBBFF, 0x3A8EF0),
                Category.PROJECT, look(StatsArt.Kind.LAPTOP, 0x8F55DD, 0xC390FF, 0x9B5DE5),
                Category.PERSONAL, look(StatsArt.Kind.CUP, 0xEE9A1C, 0xFFDA55, 0xF6B921),
                Category.OTHER, look(StatsArt.Kind.TAG, 0xA64DB8, 0xE794F7, 0xC760DB));
        for (Category c : Category.values()) {
            assertEquals(want.get(c), StatsArt.look(c), c.label());
        }
    }

    private static StatsArt.Look look(StatsArt.Kind icon, int ink, int top, int bottom) {
        return new StatsArt.Look(icon, new Color(ink), new Color(top), new Color(bottom));
    }

    @Test
    void eSart2VerySmallSizes() {
        for (StatsArt.Kind k : StatsArt.Kind.values()) {
            for (int size : new int[] {7, 1, 0}) {
                int painted = paintedInBox(drawn(k, 2, size, Color.RED), 2, size, Color.RED, k + " " + size);
                assertEquals(size == 0, painted == 0, k + " " + size + " 칠한 픽셀 " + painted);
            }
        }
    }

    @Test
    void eSart3CallerStateKept() {
        Graphics2D g = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB).createGraphics();
        g.setColor(Color.RED);
        g.setStroke(new BasicStroke(5f));
        g.translate(3, 4);
        AffineTransform before = g.getTransform();
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        for (StatsArt.Kind k : StatsArt.Kind.values()) {
            StatsArt.draw(g, k, 1, 1, 30, Theme.ICON);
        }
        assertEquals(Color.RED, g.getColor());
        assertEquals(5f, ((BasicStroke) g.getStroke()).getLineWidth());
        assertEquals(before, g.getTransform());
        assertSame(aa, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
        g.dispose();
    }

    @Test
    void eSart3SmoothSetsHintsOnGiven() {
        Graphics2D g = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB).createGraphics();
        StatsArt.smooth(g);
        assertSame(RenderingHints.VALUE_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
        assertSame(RenderingHints.VALUE_TEXT_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING));
        assertSame(RenderingHints.VALUE_STROKE_PURE, g.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL));
        g.dispose();
    }

    @Test
    void eSart4IconSizeAndPlace() {
        for (StatsArt.Kind k : StatsArt.Kind.values()) {
            Icon icon = StatsArt.icon(k, 20, Theme.MINT_DEEP);
            assertEquals(20, icon.getIconWidth());
            assertEquals(20, icon.getIconHeight());
            BufferedImage painted = new BufferedImage(30, 30, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = painted.createGraphics();
            icon.paintIcon(null, g, 6, 4);
            g.dispose();
            BufferedImage want = new BufferedImage(30, 30, BufferedImage.TYPE_INT_ARGB);
            g = want.createGraphics();
            StatsArt.draw(g, k, 6, 4, 20, Theme.MINT_DEEP);
            g.dispose();
            assertArrayEquals(Snap.pixels(want), Snap.pixels(painted), k.toString());
        }
        assertEquals(0, StatsArt.icon(StatsArt.Kind.RING, 0, Theme.MINT_DEEP).getIconWidth());
    }

    /**
     * 자는 고양이는 300x200 투명 그림에 바깥 방석 0x9CC9EA와 안쪽 방석 0xC6E2F5를 깔고 그 위(y 136 위)에 고양이를 그린다. 통계 화면이 같은
     * 그림을 넘긴다(stats-screen.md S9k E-BACK-9).
     */
    @Test
    void eBack9SleepingCat() {
        BufferedImage im = StatsArt.SLEEP_CAT;
        long cat = 0;
        for (int y = 0; y < 136; y++) {
            for (int x = 0; x < 300; x++) {
                cat += im.getRGB(x, y) >>> 24 == 255 ? 1 : 0;
            }
        }
        assertEquals("300x200 0 9CC9EA C6E2F5 true", im.getWidth() + "x" + im.getHeight() + " " + (im.getRGB(0, 0) >>> 24) + " "
                + Integer.toHexString(im.getRGB(30, 166) & 0xFFFFFF).toUpperCase() + " "
                + Integer.toHexString(im.getRGB(45, 150) & 0xFFFFFF).toUpperCase() + " " + (cat > 5000));
        assertSame(im, StatsScreen.sleepingCat());
    }
}
