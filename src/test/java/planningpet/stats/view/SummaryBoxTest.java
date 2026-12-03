package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;
import java.text.DecimalFormatSymbols;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.pet.model.PetKind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.stats.model.Period;
import planningpet.stats.model.Rate;
import planningpet.stats.model.Stats;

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

    /** 최소 창의 186x172 상자. 안 폭 182, 띠 높이 42, 몸 위 50, 몸 높이 116, 가운데 cy 108, 반 폭 91이다. */
    private static BufferedImage small(boolean monthly, Rate rate, int points) {
        return painted(monthly, monthly ? MONTH : WEEK, rate, points, 186, 172);
    }

    /** x0~x1, y0~y1에서 color 점(칸마다 tol 안)의 상자(왼쪽, 위, 오른쪽 끝 + 1, 아래 끝 + 1). */
    private static int[] inside(BufferedImage img, int x0, int y0, int x1, int y1, Color color, int tol) {
        int[] b = KindBarsTest.box(img.getSubimage(x0, y0, x1 - x0, y1 - y0), color, tol);
        return new int[] {x0 + b[0], y0 + b[1], x0 + b[2], y0 + b[3]};
    }

    /** 260x172 상자는 띠 높이 42, 띠가 x 9부터 폭 242이고 가운데가 x 130이다. */
    @Test
    void eSum1BandColors() {
        BufferedImage week = painted(false, WEEK, new Rate(1, 2), 0, 260, 172);
        BufferedImage month = painted(true, MONTH, new Rate(1, 2), 0, 260, 172);
        assertEquals(Theme.MINT_PALE.getRGB(), week.getRGB(130, 10), "이번 주 띠");
        assertEquals(SummaryBox.MONTH_BAND.getRGB(), month.getRGB(130, 10), "이번 달 띠");
        assertEquals(Theme.CARD_TOP.getRGB(), week.getRGB(130, 56), "띠 아래 카드 바탕");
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

    @Test
    void eSum3RateAndCount() {
        BufferedImage img = small(false, new Rate(1, 2), 0);
        int[] pct = inside(img, 2, 52, 92, 113, Theme.INK, 40);
        assertEquals(47.5, (pct[0] + pct[2]) / 2.0, 3, "50% 가운데 " + pct[0] + "~" + pct[2]);
        assertEquals(112, pct[3], 1, "50% 바닥선 cy + 4");
        int[] count = inside(img, 2, 114, 92, 160, Theme.INK_SUB, 12);
        assertEquals(47.5, (count[0] + count[2]) / 2.0, 3, "(1 / 2) 가운데 " + count[0] + "~" + count[2]);
        assertTrue(count[1] > 114 && count[3] <= 136, "(1 / 2) 높이 " + count[1] + "~" + count[3]);
    }

    @Test
    void eSum4NoTasks() {
        FontMetrics fm = new SummaryBox(false).getFontMetrics(Theme.font(12));
        int need = fm.stringWidth(StatsArt.NONE) + 16;
        assertArrayEquals(new String[] {StatsArt.NONE}, SummaryBox.noneLines(fm, need), "든다");
        assertArrayEquals(new String[] {"아직 셀 일정이", "없어요"}, SummaryBox.noneLines(fm, need - 1), "들지 않는다");
        int[] two = inside(small(false, new Rate(0, 0), 0), 2, 52, 92, 160, Theme.INK_SUB, 12);
        assertTrue(two[3] - two[1] > 20, "186 상자는 두 줄 " + two[1] + "~" + two[3]);
        int[] one = inside(wide(false, new Rate(0, 0), 0), 2, 52, 129, 160, Theme.INK_SUB, 20);
        assertTrue(one[3] - one[1] < 16, "260 상자는 한 줄 " + one[1] + "~" + one[3]);
        assertEquals(66, (one[0] + one[2]) / 2.0, 2, "한 줄 가운데 " + one[0] + "~" + one[2]);
    }

    @Test
    void T_STAT_6_noTasksSummary() {
        AppData data = Apps.data("2026-11-17T12:00");
        Rate rate = new Stats(data).rate(Period.week(data.today(), data.getWeekStart()));
        BufferedImage img = small(false, rate, 0);
        assertFalse(has(img, 2, 52, 92, 160, Theme.INK, 20), "달성률 글 없음");
        int[] none = inside(img, 2, 52, 92, 160, Theme.INK_SUB, 12);
        assertTrue(none[3] - none[1] > 20, "빈 글 두 줄 " + none[1] + "~" + none[3]);
    }

    @Test
    void eSum6Divider() {
        BufferedImage img = small(false, new Rate(1, 2), 0);
        for (int y : new int[] {80, 108, 136}) {
            int[] line = inside(img, 93, y, 94, y + 1, Theme.CARD_EDGE, 12);
            assertTrue(line[2] > 93, "세로 선 (93, " + y + ")");
        }
        assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(93, 76), "선 위 끝 79 위");
        assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(93, 140), "선 아래 끝 137 아래");
    }

    /** 날짜 day(11월)에 끝내고 10P를 받은 할 일. */
    private static Task rewarded(String title, int day) {
        return Tasks.task(title, Tasks.d(day)).done(Tasks.d(day)).reward(10, 10, Tasks.d(day), PetKind.CAT).task();
    }

    @Test
    void T_STAT_5_weekPoints() {
        AppData data = Apps.data("2026-11-17T12:00", rewarded("a", 16), rewarded("b", 17), rewarded("c", 17));
        data.setAttendDays(Set.of(Tasks.d(16), Tasks.d(17)));
        Period week = Period.week(data.today(), data.getWeekStart());
        int points = new Stats(data).points(week);
        assertEquals("+70P", SummaryBox.pointText(points));
        BufferedImage img = small(false, new Stats(data).rate(week), points);
        int[] p = inside(img, 95, 100, 184, 140, Theme.INK, 40);
        assertEquals(138.5, (p[0] + p[2]) / 2.0, 3, "+70P 가운데 " + p[0] + "~" + p[2]);
    }

    @Test
    void eSum5PointWords() {
        assertEquals("+0P", SummaryBox.pointText(0));
        char comma = DecimalFormatSymbols.getInstance().getGroupingSeparator();
        assertEquals("+1" + comma + "234P", SummaryBox.pointText(1234));
        BufferedImage img = wide(false, new Rate(0, 0), 70);
        assertTrue(has(img, 131, 100, 254, 140, Theme.INK, 40), "셀 일정이 없어도 포인트 글");
        int[] coin = inside(small(false, new Rate(1, 2), 0), 95, 52, 184, 108, Theme.COIN, 12);
        assertEquals(138.5, (coin[0] + coin[2]) / 2.0, 2, "동전 가운데 " + coin[0] + "~" + coin[2]);
        assertTrue(coin[1] >= 76 && coin[3] <= 106, "동전 30은 cy - 32부터 " + coin[1] + "~" + coin[3]);
    }

    @Test
    void eSum7SmallBox() {
        assertEquals(42, SummaryBox.bandHeight(166));
        assertEquals(20, SummaryBox.bandHeight(60));
        assertEquals(0, SummaryBox.bandHeight(2));
        assertDoesNotThrow(() -> painted(false, WEEK, new Rate(0, 0), 0, 0, 0));
        assertDoesNotThrow(() -> painted(true, MONTH, new Rate(1, 2), 1234, 30, 20));
    }

    /** 최소 창 186 상자의 띠(x 9~177, 폭 168). 덩이 폭은 Pretendard로 165, 175, 162다. */
    @Test
    void eSum8NarrowBand() {
        for (String range : new String[] {WEEK, "(10/24 ~ 10/30)"}) {
            BufferedImage img = painted(false, range, new Rate(1, 2), 0, 186, 172);
            int[] m = marks(img, Theme.MINT_PALE, 168);
            assertFalse(has(img, 12, 18, 48, 40, Theme.ICON, 6), range + " 달력을 뺀다");
            assertTrue(m[0] > 12 && m[1] < 174, range + " 띠 안 " + m[0] + "~" + m[1]);
            assertEquals(93, (m[0] + m[1]) / 2.0, 3, range + " 가운데 " + m[0] + "~" + m[1]);
        }
        BufferedImage month = painted(true, "(2030년 10월)", new Rate(1, 2), 0, 186, 172);
        assertTrue(has(month, 12, 18, 174, 40, Theme.SATURDAY, 12), "162인 달은 달력이 남는다");
    }

    /** 164 상자의 띠는 폭 146이라 달력을 빼도 "(10/24 ~ 10/30)"(145)의 양옆이 모자란다. */
    @Test
    void eSum8SmallerWords() {
        int[] full = marks(painted(false, "(10/24 ~ 10/30)", new Rate(1, 2), 0, 186, 172), Theme.MINT_PALE, 168);
        BufferedImage img = painted(false, "(10/24 ~ 10/30)", new Rate(1, 2), 0, 164, 172);
        int[] small = marks(img, Theme.MINT_PALE, 146);
        assertFalse(has(img, 0, 18, 48, 40, Theme.ICON, 6), "달력을 뺀다");
        assertTrue(small[1] - small[0] < full[1] - full[0] - 5, "한 단계 작은 글 " + small[0] + "~" + small[1]);
        assertTrue(small[0] > 12 && small[1] < 152, "띠 안 " + small[0] + "~" + small[1]);
    }

    /** 최소 창 186 상자의 오른쪽 반은 x 93~184(폭 91)이고 카드 테두리는 x 183이다. 아주 굵은 22로는 "+1,000P"(92)부터 넘는다. */
    @Test
    void eSum9NarrowPoints() {
        int[] roomy = inside(small(true, new Rate(1, 2), 70), 95, 100, 184, 140, Theme.INK, 40);
        int[] full = inside(wide(true, new Rate(1, 2), 70), 131, 100, 254, 140, Theme.INK, 40);
        assertEquals(full[2] - full[0], roomy[2] - roomy[0], "+70P는 22 그대로");
        int[] wide = inside(wide(true, new Rate(1, 2), 1000), 131, 100, 254, 140, Theme.INK, 40);
        for (int points : new int[] {1000, 2000}) {
            int[] p = inside(small(true, new Rate(1, 2), points), 93, 100, 186, 140, Theme.INK, 40);
            assertTrue(p[0] >= 96 && p[2] <= 181, points + " 세로 선과 테두리 안 " + p[0] + "~" + p[2]);
            assertTrue(p[3] - p[1] < wide[3] - wide[1], points + " 작은 글 " + p[1] + "~" + p[3]);
        }
    }
}
