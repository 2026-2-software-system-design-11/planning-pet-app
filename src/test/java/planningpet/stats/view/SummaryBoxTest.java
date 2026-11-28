package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    /** 260x172 상자는 띠 높이 42, 띠가 x 9부터 폭 242이고 가운데가 x 130이다. */
    @Test
    void eSum1BandColors() {
        BufferedImage week = painted(false, WEEK, new Rate(1, 2), 0, 260, 172);
        BufferedImage month = painted(true, MONTH, new Rate(1, 2), 0, 260, 172);
        assertEquals(Theme.MINT_PALE.getRGB(), week.getRGB(130, 10), "이번 주 띠");
        assertEquals(SummaryBox.MONTH_BAND.getRGB(), month.getRGB(130, 10), "이번 달 띠");
        assertEquals(Color.WHITE.getRGB(), week.getRGB(130, 56), "띠 아래 흰 카드");
    }
}
