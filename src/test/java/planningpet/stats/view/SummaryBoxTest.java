package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.stats.model.Rate;

/** 주간과 월간 요약 상자. 번호는 docs/porting/stats-screen.md S9g 2절. 그림을 견주지 않고 셈한 값과 점 색을 본다. */
class SummaryBoxTest {
    private static final String WEEK = "(11/16 ~ 11/22)";
    private static final String MONTH = "(2026년 11월)";

    private static BufferedImage painted(boolean monthly, String range, Rate rate, int points, int w, int h) {
        SummaryBox box = new SummaryBox(monthly);
        box.set(monthly ? "이번 달" : "이번 주", range, rate, points);
        return Snap.paint(box, w, h);
    }

    /** 260x172 상자의 이번 주나 이번 달. */
    private static BufferedImage wide(boolean monthly, Rate rate, int points) {
        return painted(monthly, monthly ? MONTH : WEEK, rate, points, 260, 172);
    }

    /** 띠 줄(y 8~50)에서 띠 색과 다른 점의 왼쪽과 오른쪽 끝 + 1. */
    private static int[] marks(BufferedImage img, Color band, int bandW) {
        int[] b = {Integer.MAX_VALUE, -1};
        for (int y = 10; y < 48; y++) {
            for (int x = 12; x < 9 + bandW - 3; x++) {
                Color c = new Color(img.getRGB(x, y));
                if (Math.abs(c.getRed() - band.getRed()) + Math.abs(c.getGreen() - band.getGreen())
                        + Math.abs(c.getBlue() - band.getBlue()) > 30) {
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.max(b[1], x + 1);
                }
            }
        }
        return b;
    }

    private static boolean has(BufferedImage img, int x0, int y0, int x1, int y1, Color color, int tol) {
        return KindBarsTest.box(img.getSubimage(x0, y0, x1 - x0, y1 - y0), color, tol)[2] > 0;
    }

    /** 260x172 상자는 띠 높이 42, 띠가 x 9부터 폭 242이고 가운데가 x 130이다. */
    @Test
    void eSum1BandColors() {
        BufferedImage week = painted(false, WEEK, new Rate(1, 2), 0, 260, 172);
        BufferedImage month = painted(true, MONTH, new Rate(1, 2), 0, 260, 172);
        assertEquals(Theme.MINT_PALE.getRGB(), week.getRGB(130, 10), "이번 주 띠");
        assertEquals(SummaryBox.MONTH_BAND.getRGB(), month.getRGB(130, 10), "이번 달 띠");
        assertEquals(Color.WHITE.getRGB(), week.getRGB(130, 56), "띠 아래 흰 카드");
    }

    @Test
    void eSum1CalendarColors() {
        BufferedImage week = wide(false, new Rate(1, 2), 0);
        BufferedImage month = wide(true, new Rate(1, 2), 0);
        int left = marks(week, Theme.MINT_PALE, 242)[0];
        assertTrue(has(week, left, 18, left + 22, 40, Theme.ICON, 12), "이번 주 달력 ICON");
        assertFalse(has(week, left, 18, left + 22, 40, Theme.SATURDAY, 12), "이번 주 달력에 SATURDAY 없음");
        int mLeft = marks(month, SummaryBox.MONTH_BAND, 242)[0];
        assertTrue(has(month, mLeft, 18, mLeft + 22, 40, Theme.SATURDAY, 12), "이번 달 달력 SATURDAY");
    }

    @Test
    void eSum2BandWordsCentered() {
        for (boolean monthly : new boolean[] {false, true}) {
            BufferedImage img = wide(monthly, new Rate(1, 2), 0);
            int[] m = marks(img, monthly ? SummaryBox.MONTH_BAND : Theme.MINT_PALE, 242);
            assertEquals(130, (m[0] + m[1]) / 2.0, 3, monthly + " 가운데 " + m[0] + "~" + m[1]);
            assertTrue(has(img, m[0] + 30, 10, m[1], 48, Theme.INK, 40), monthly + " INK 이름");
            assertEquals(!monthly, has(img, m[0] + 30, 10, m[1], 48, Theme.TASK_TEXT, 12), monthly + " TASK_TEXT 기간 글");
        }
    }
}
