package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Theme;

/** 통계 화면만 쓰는 그림. 번호는 docs/porting/stats-screen.md S9a 2절. 그림을 프로토타입과 견주지 않고 칠한 상자와 색을 본다. */
class StatsArtTest {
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
}
