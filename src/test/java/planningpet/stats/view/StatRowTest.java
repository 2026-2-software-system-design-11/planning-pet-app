package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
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
    void eSrow3PreferredSize() {
        assertEquals(new Dimension(150, 38), new StatRow(StatRow.TOTAL, "총 일정").getPreferredSize());
    }
}
