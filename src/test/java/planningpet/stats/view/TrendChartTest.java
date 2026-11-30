package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Task;
import planningpet.stats.model.Bucket;
import planningpet.stats.model.Period;
import planningpet.stats.model.Rate;
import planningpet.stats.model.Stats;

/**
 * 추이 칸. 번호는 docs/porting/stats-screen.md S9c, S9d, S9e 2절. 따로 적지 않으면 칸은 397x200이다.
 * 그림을 프로토타입과 견주지 않고, S9c는 적힌 값으로 그린 글과 자리를, S9d와 S9e는 적힌 자리의 점 색을 본다.
 */
class TrendChartTest {
    private static final int W = 397;
    private static final int H = 200;
    /** 바닥선. */
    private static final int Y1 = H - 44;
    /** 바닥선 아래 "0%" 글 오른쪽, 날짜 글과 오늘 칸 알약만 그리는 자리. */
    private static final Rectangle BELOW = new Rectangle(40, Y1 + 2, W - 36, H + 2 - Y1);
    private static final String NOW = "2026-11-17T12:00";
    private static final Period THIS_WEEK = Period.week(d(16), DayOfWeek.MONDAY);
    private static final int[] WEEK_CX = {70, 119, 167, 216, 265, 313, 362};
    private static final int[] MONTH_CX = {74, 131, 188, 244, 301, 358};
    private static final String[] NOV_TOP = {"11/1", "11/2", "11/9", "11/16", "11/23", "11/30"};
    private static final String[] NOV_BOTTOM = {"", "~ 11/8", "~ 11/15", "~ 11/22", "~ 11/29", ""};

    /** now에 멈춘 앱 데이터에서 기간 p의 추이를 넣은 칸. 오늘은 그 앱 데이터의 오늘이다. */
    private static TrendChart chart(String now, Period p, Task... tasks) {
        AppData data = Apps.data(now, tasks);
        TrendChart c = new TrendChart();
        c.set(new Stats(data).trend(p), data.today(), p.monthly());
        return c;
    }

    /** 06 29번 T-STAT-1의 일정: 11-16 끝낸 운동 할 일, 11-16 할 일, 11-17 할 일, 11-18 할 일. */
    private static Task[] stat1() {
        return new Task[] {task("a", d(16)).category(Category.EXERCISE).done(d(16)).task(), task("b", d(16)).task(),
            task("c", d(17)).task(), task("d", d(18)).task()};
    }

    private static BufferedImage blank() {
        return new BufferedImage(W + 4, H + 4, BufferedImage.TYPE_INT_ARGB);
    }

    /** 칸처럼 매끄럽게 그리고 칸 안으로 자르는 그래픽. */
    private static Graphics2D pen(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.clipRect(0, 0, W, H);
        StatsArt.smooth(g);
        return g;
    }

    /** 두 그림이 r 안에서 픽셀이 모두 같다. */
    private static void same(BufferedImage want, BufferedImage got, Rectangle r, String name) {
        assertArrayEquals(want.getRGB(r.x, r.y, r.width, r.height, null, 0, r.width),
                got.getRGB(r.x, r.y, r.width, r.height, null, 0, r.width), name);
    }

    /** 칸 가운데 cx에 날짜 글 두 줄(12). 첫 줄 기준선은 바닥선 + 4 + 글 위 끝 + 2, 둘째 줄은 글 위 끝 두 배 + 5다. */
    private static void date(Graphics2D g, int cx, String top, Color topInk, String bottom, Color bottomInk) {
        g.setFont(Theme.font(12));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(topInk);
        g.drawString(top, cx - fm.stringWidth(top) / 2, Y1 + 4 + fm.getAscent() + 2);
        g.setColor(bottomInk);
        g.drawString(bottom, cx - fm.stringWidth(bottom) / 2, Y1 + 4 + fm.getAscent() * 2 + 5);
    }

    private static Color fade(Color c) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), 102);
    }

    /** 11월 first일부터 일곱 날의 주간 날짜 글. 요일 글은 days 차례이고 dimFrom번째 칸부터 흐리다. */
    private static void week(Graphics2D g, int first, String days, int dimFrom) {
        for (int i = 0; i < 7; i++) {
            char day = days.charAt(i);
            Color ink = day == '토' ? Theme.SATURDAY : day == '일' ? Theme.SUNDAY : Theme.INK;
            boolean dim = i >= dimFrom;
            date(g, WEEK_CX[i], "11/" + (first + i), dim ? Theme.INK_DIM : Theme.INK, "(" + day + ")", dim ? fade(ink) : ink);
        }
    }

    /** 칸 가운데 cx[i]에 월간 날짜 글 top[i]와 bottom[i]. dimFrom번째 칸부터 흐리다. */
    private static void month(Graphics2D g, int[] cx, String[] top, String[] bottom, int dimFrom) {
        for (int i = 0; i < cx.length; i++) {
            boolean dim = i >= dimFrom;
            date(g, cx[i], top[i], dim ? Theme.INK_DIM : Theme.INK, bottom[i], dim ? fade(Theme.INK) : Theme.INK);
        }
    }

    /** 칸 가운데 cx에 깐 폭 pw의 오늘 칸 알약(위 바닥선 + 4, 높이 38, 모서리 14). */
    private static void pill(Graphics2D g, int cx, int pw) {
        g.setColor(Theme.NAV_PILL);
        g.fill(new RoundRectangle2D.Double(cx - pw / 2.0, Y1 + 4, pw, 38, 14, 14));
    }

    /** 알약 세로 가운데 줄에서 left부터 right 앞까지의 끝 픽셀은 NAV_PILL이고 그 바깥 픽셀은 비었다. */
    private static void pillAt(BufferedImage img, int left, int right, String name) {
        int y = Y1 + 23;
        assertEquals(Theme.NAV_PILL.getRGB(), img.getRGB(left, y), name + " 왼쪽 끝");
        assertEquals(Theme.NAV_PILL.getRGB(), img.getRGB(right - 1, y), name + " 오른쪽 끝");
        assertEquals(0, img.getRGB(left - 1, y) >>> 24, name + " 왼쪽 밖");
        assertEquals(0, img.getRGB(right, y) >>> 24, name + " 오른쪽 밖");
    }

    /** 왼쪽 백분율 눈금(11, INK_SUB, 오른쪽 끝 36), GRID_LINE 눈금선 다섯, TRACK 1.4 세로선과 바닥선. */
    private static void scale(Graphics2D g) {
        g.setFont(Theme.font(11));
        FontMetrics fm = g.getFontMetrics();
        int[] ys = {156, 134, 111, 89, 66, 44};
        for (int k = 0; k < ys.length; k++) {
            String s = k * 20 + "%";
            g.setColor(Theme.INK_SUB);
            g.drawString(s, 36 - fm.stringWidth(s), ys[k] + fm.getAscent() / 2 - 1);
            if (k > 0) {
                g.setColor(Theme.GRID_LINE);
                g.drawLine(47, ys[k], 387, ys[k]);
            }
        }
        g.setColor(Theme.TRACK);
        g.setStroke(new BasicStroke(1.4f));
        g.drawLine(46, 38, 46, 156);
        g.drawLine(46, 156, 387, 156);
    }

    @Test
    void eTrend1WeekDatesAndDayColors() {
        BufferedImage want = blank();
        Graphics2D g = pen(want);
        week(g, 16, "월화수목금토일", 7);
        g.dispose();
        same(want, Snap.paint(chart("2026-11-25T12:00", THIS_WEEK), W, H), BELOW, "월요일 시작");
        want = blank();
        g = pen(want);
        week(g, 15, "일월화수목금토", 7);
        g.dispose();
        same(want, Snap.paint(chart("2026-11-25T12:00", Period.week(d(16), DayOfWeek.SUNDAY)), W, H), BELOW, "일요일 시작");
    }

    @Test
    void eTrend2MonthDatesTStat4() {
        BufferedImage want = blank();
        Graphics2D g = pen(want);
        month(g, MONTH_CX, NOV_TOP, NOV_BOTTOM, 6);
        g.dispose();
        same(want, Snap.paint(chart("2026-12-05T12:00", Period.month(d(1))), W, H), BELOW, "2026년 11월");
        want = blank();
        g = pen(want);
        month(g, new int[] {88, 173, 259, 344}, new String[] {"2/1", "2/8", "2/15", "2/22"},
                new String[] {"~ 2/7", "~ 2/14", "~ 2/21", "~ 2/28"}, 4);
        g.dispose();
        same(want, Snap.paint(chart("2027-03-05T12:00", Period.month(LocalDate.of(2027, 2, 1))), W, H), BELOW, "2027년 2월");
    }

    @Test
    void eTrend3LaterColumnsDimTStat3() {
        BufferedImage want = blank();
        Graphics2D g = pen(want);
        pill(g, 119, 42);
        week(g, 16, "월화수목금토일", 2);
        g.dispose();
        same(want, Snap.paint(chart(NOW, THIS_WEEK, stat1()), W, H), BELOW, "주간");
        want = blank();
        g = pen(want);
        pill(g, 244, 50);
        month(g, MONTH_CX, NOV_TOP, NOV_BOTTOM, 4);
        g.dispose();
        same(want, Snap.paint(chart(NOW, Period.month(d(1)), stat1()), W, H), BELOW, "월간");
    }

    @Test
    void eTrend4TodayPill() {
        pillAt(Snap.paint(chart(NOW, THIS_WEEK), W, H), 98, 140, "주간");
        pillAt(Snap.paint(chart(NOW, Period.month(d(1))), W, H), 219, 269, "월간");
        pillAt(Snap.paint(chart(NOW, THIS_WEEK), 600, H), 133, 191, "넓은 칸");
        BufferedImage img = Snap.paint(chart("2026-11-25T12:00", THIS_WEEK), W, H);
        for (int y = BELOW.y; y < H; y++) {
            for (int x = 0; x < W; x++) {
                assertTrue(img.getRGB(x, y) != Theme.NAV_PILL.getRGB(), "기간 밖 오늘 (" + x + ", " + y + ")");
            }
        }
    }

    @Test
    void eTrend5ScaleAndBaseline() {
        BufferedImage want = blank();
        Graphics2D g = pen(want);
        scale(g);
        g.dispose();
        BufferedImage got = Snap.paint(chart(NOW, THIS_WEEK, stat1()), W, H);
        same(want, got, new Rectangle(0, 0, 55, Y1 + 2), "눈금 글과 왼쪽 끝");
        same(want, got, new Rectangle(376, 42, W + 4 - 376, Y1 + 2 - 42), "오른쪽 끝");
    }

    @Test
    void eTrend6EmptyTextTStat6() {
        TrendChart none = chart(NOW, THIS_WEEK);
        assertTrue(none.empty());
        BufferedImage want = blank();
        Graphics2D g = pen(want);
        scale(g);
        g.dispose();
        Rectangle middle = new Rectangle(140, 46, 160, 108);
        TrendChart some = chart(NOW, THIS_WEEK, stat1());
        assertFalse(some.empty());
        same(want, Snap.paint(some, W, H), middle, "셀 일정이 있으면 글 없음");
        g = pen(want);
        g.setFont(Theme.font(14));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.INK_SUB);
        g.drawString("아직 셀 일정이 없어요", (46 + 387 - fm.stringWidth("아직 셀 일정이 없어요")) / 2, 100 + fm.getAscent() / 2);
        pill(g, 119, 42);
        week(g, 16, "월화수목금토일", 2);
        g.dispose();
        BufferedImage got = Snap.paint(none, W, H);
        same(want, got, middle, "빈 글");
        same(want, got, new Rectangle(0, 0, 57, Y1 + 2), "눈금 글");
        same(want, got, BELOW, "날짜 글");
    }

    @Test
    void eTrend7SmallSizes() {
        TrendChart c = chart(NOW, THIS_WEEK, stat1());
        assertEquals(new Dimension(320, 200), c.getPreferredSize());
        assertEquals(new Dimension(200, 150), c.getMinimumSize());
        assertDoesNotThrow(() -> Snap.paint(c, 40, 60));
        assertDoesNotThrow(() -> Snap.paint(c, 0, 0));
    }

    /** 칸 i의 날짜 글이 칸 폭 안에 있고 칠한 가로 범위의 가운데가 cx[i]다. */
    @Test
    void eTrend8ColumnWidth() {
        for (Period p : new Period[] {THIS_WEEK, Period.month(d(1))}) {
            int[] cx = p.monthly() ? MONTH_CX : WEEK_CX;
            BufferedImage img = Snap.paint(chart("2026-12-05T12:00", p), W, H);
            double col = (W - 56.0) / cx.length;
            for (int i = 0; i < cx.length; i++) {
                int left = Integer.MAX_VALUE;
                int right = -1;
                for (int y = BELOW.y; y < H; y++) {
                    for (int x = (int) (46 + col * i); x < 46 + col * (i + 1); x++) {
                        if (img.getRGB(x, y) >>> 24 > 0) {
                            left = Math.min(left, x);
                            right = Math.max(right, x + 1);
                        }
                    }
                }
                assertEquals(cx[i], (left + right) / 2.0, 1.5, (p.monthly() ? "월간 " : "주간 ") + i);
            }
        }
    }

    /** 11-16(월)부터 일곱 날 칸을 700x200에 그린다. rates는 칸마다 끝낸 수와 셀 일정 수이고 모자란 칸은 0 / 0이다. */
    private static BufferedImage bars(LocalDate today, int... rates) {
        return Snap.paint(barChart(today, rates), 700, H);
    }

    private static TrendChart barChart(LocalDate today, int... rates) {
        List<Bucket> list = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            Rate r = 2 * i < rates.length ? new Rate(rates[2 * i], rates[2 * i + 1]) : new Rate(0, 0);
            list.add(new Bucket(d(16 + i), d(16 + i), r));
        }
        TrendChart c = new TrendChart();
        c.set(list, today, false);
        return c;
    }

    /** 700 폭 칸 i의 가운데. 칸 폭은 92, 막대 폭은 44다. */
    private static int cx(int i) {
        return 92 + 92 * i;
    }

    /** 점이 c와 채널마다 3 안으로 같고 불투명하다. */
    private static boolean near(Color c, int argb) {
        return argb >>> 24 == 255 && Math.abs((argb >> 16 & 0xFF) - c.getRed()) <= 3
                && Math.abs((argb >> 8 & 0xFF) - c.getGreen()) <= 3 && Math.abs((argb & 0xFF) - c.getBlue()) <= 3;
    }

    /** 점이 두 색 a, b 사이(채널마다 2 여유)이고 불투명하다. */
    private static boolean between(int rgb, Color a, Color b) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int bl = rgb & 0xFF;
        return rgb >>> 24 == 255
                && r >= Math.min(a.getRed(), b.getRed()) - 2 && r <= Math.max(a.getRed(), b.getRed()) + 2
                && g >= Math.min(a.getGreen(), b.getGreen()) - 2 && g <= Math.max(a.getGreen(), b.getGreen()) + 2
                && bl >= Math.min(a.getBlue(), b.getBlue()) - 2 && bl <= Math.max(a.getBlue(), b.getBlue()) + 2;
    }

    /** 막대 채움(CHART_BAR_TOP에서 CHART_BAR_BOTTOM) 사이의 불투명한 색이다. */
    private static boolean bar(BufferedImage img, int x, int y) {
        return between(img.getRGB(x, y), Theme.CHART_BAR_TOP, Theme.CHART_BAR_BOTTOM);
    }

    /** r 안에 argb와 똑같은 점이 있다. */
    private static boolean has(BufferedImage img, Rectangle r, int argb) {
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int x = r.x; x < r.x + r.width; x++) {
                if (img.getRGB(x, y) == argb) {
                    return true;
                }
            }
        }
        return false;
    }

    /** r 안에 c와 채널마다 3 안으로 같고 불투명한 점이 있다. */
    private static boolean hasNear(BufferedImage img, Rectangle r, Color c) {
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int x = r.x; x < r.x + r.width; x++) {
                if (near(c, img.getRGB(x, y))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int alpha(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) >>> 24;
    }

    @Test
    void eTrend9BarHeight() {
        BufferedImage img = bars(d(22), 1, 1, 2, 4, 4, 4, 0, 4);
        double[] tops = {137.52, 119.04, 82.08};
        for (int i = 0; i < tops.length; i++) {
            assertTrue(bar(img, cx(i) - 11, (int) tops[i] + 2), "막대 " + i + " 위 끝 아래");
            assertEquals(0, alpha(img, cx(i) - 11, (int) tops[i] - 2), "막대 " + i + " 위 끝 위");
        }
        BufferedImage none = bars(d(22), 0, 3, 0, 2);
        for (int y = 45; y < 150; y++) {
            for (int x = 47; x < 690; x++) {
                assertFalse(bar(none, x, y), "끝낸 수가 모두 0 (" + x + ", " + y + ")");
            }
        }
    }

    @Test
    void eTrend10BarColors() {
        BufferedImage img = bars(d(17), 2, 2, 2, 2);
        assertTrue(near(Theme.CHART_BAR_BOTTOM, img.getRGB(cx(0) - 11, 155)), "다른 칸 아래");
        assertTrue(near(Theme.CHART_BAR_TOP, img.getRGB(cx(0) - 11, 84)), "다른 칸 위");
        assertTrue(near(Theme.MINT_DEEP, img.getRGB(cx(1) - 11, 155)), "오늘 칸 아래");
        assertTrue(near(Theme.MINT_TOP, img.getRGB(cx(1) - 11, 84)), "오늘 칸 위");
    }

    @Test
    void eTrend11CountText() {
        int ink = Theme.INK.getRGB();
        BufferedImage low = bars(d(22), 1, 1, 2, 4, 4, 4, 0, 4);
        assertTrue(has(low, new Rectangle(cx(0) - 6, 118, 13, 15), ink), "낮은 막대 위");
        assertFalse(has(low, new Rectangle(cx(0) - 6, 139, 13, 17), ink), "낮은 막대 안");
        assertTrue(has(low, new Rectangle(cx(1) - 6, 134, 13, 13), ink), "36.96 막대 안");
        assertTrue(has(low, new Rectangle(cx(2) - 6, 128, 13, 15), ink), "높은 막대 안");
        assertTrue(has(bars(d(22), 1, 2, 3, 3), new Rectangle(cx(0) - 6, 139, 13, 14), ink), "24.64 막대 안");
        BufferedImage today = bars(d(17), 2, 2, 2, 2);
        assertTrue(has(today, new Rectangle(cx(0) - 6, 128, 13, 15), ink), "다른 칸 막대 안");
        assertTrue(has(today, new Rectangle(cx(1) - 6, 128, 13, 15), Theme.ON_PRIMARY.getRGB()), "오늘 칸 막대 안의 글");
        assertFalse(has(today, new Rectangle(cx(1) - 6, 128, 13, 15), ink), "오늘 칸 막대 안에 INK 없음");
    }

    @Test
    void eTrend12CountMovesOffPoint() {
        assertEquals(136, TrendChart.countMiddle(60, 156, 44), 1e-9, "점과 멀면 아래쪽");
        assertEquals(110, TrendChart.countMiddle(60, 156, 136), 1e-9, "막대 위쪽으로");
        assertEquals(146, TrendChart.countMiddle(60, 156, 123), 1e-9, "바닥 쪽으로");
        assertEquals(146, TrendChart.countMiddle(40, 156, 137), 1e-9, "모두 가까우면 가장 먼 자리");
        assertEquals(143.4, TrendChart.countMiddle(30, 156, 100), 1e-9, "낮은 막대 아래쪽");
        assertEquals(146, TrendChart.countMiddle(30, 156, 130), 1e-9, "낮은 막대는 위쪽 자리가 없음");
    }

    @Test
    void eTrend13LineSkipsEmptyColumns() {
        BufferedImage img = bars(d(19), 1, 2, 0, 0, 2, 2, 1, 2);
        Color line = Theme.CHART_LINE;
        assertTrue(near(line, img.getRGB(cx(1), 71)), "0 / 0 칸을 건너 이은 선");
        assertEquals(0, alpha(img, cx(1), 150), "0 / 0 칸의 점 없음");
        for (int y = 20; y < 155; y++) {
            int c = img.getRGB(414, y);
            assertTrue(c >>> 24 == 0 || (Math.abs(((c >> 16) & 0xFF) - Theme.GRID_LINE.getRed()) <= 4 && Math.abs(((c >> 8) & 0xFF) - Theme.GRID_LINE.getGreen()) <= 4 && Math.abs((c & 0xFF) - Theme.GRID_LINE.getBlue()) <= 4), "오늘 뒤로 잇지 않음 " + y);
        }
        assertEquals(0, alpha(img, cx(4), 39), "오늘 뒤 칸의 점 없음");
    }

    @Test
    void eTrend14PointsAndPercent() {
        BufferedImage img = bars(d(19), 1, 2, 0, 0, 2, 2, 1, 2);
        assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(cx(0), 100), "점 안");
        assertTrue(near(Theme.CHART_LINE, img.getRGB(cx(0) - 5, 100)), "점 테두리");
        Rectangle text = new Rectangle(cx(0) - 16, 76, 32, 14);
        assertTrue(has(img, text, Theme.INK.getRGB()), "점 위 50% 글");
        assertTrue(hasNear(img, text, Theme.CARD_TOP), "카드 바탕 테두리");
    }

    @Test
    void eTrend15ZeroDoneOnlyPoint() {
        BufferedImage img = bars(d(22), 1, 1, 2, 4, 4, 4, 0, 4);
        assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(cx(3), 156), "0% 점");
        assertEquals(0, alpha(img, cx(3) - 11, 153), "막대 없음");
        for (int y = 146; y < 149; y++) {
            for (int x = cx(3) - 2; x <= cx(3) + 2; x++) {
                assertEquals(0, alpha(img, x, y), "끝낸 수 글 없음 (" + x + ", " + y + ")");
            }
        }
    }

    /** 오른쪽 끝이 right인 범례의 점은 (right - 153, 5)에서 10x10이다(글 폭 49와 56, Pretendard). */
    @Test
    void eTrend16Legend() {
        Color line = Theme.CHART_LINE;
        for (TrendChart c : new TrendChart[] {chart(NOW, THIS_WEEK, stat1()), chart(NOW, THIS_WEEK)}) {
            BufferedImage img = Snap.paint(c, W, H);
            assertTrue(near(line, img.getRGB(235, 10)), "점");
            assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(239, 10), "점 안의 바탕 점");
            assertEquals(0, alpha(img, 233, 10), "점 왼쪽");
            assertTrue(bar(img, 319, 10), "막대 네모");
            int right = -1;
            for (int y = 0; y < 20; y++) {
                for (int x = 0; x < W; x++) {
                    right = alpha(img, x, y) > 0 ? Math.max(right, x) : right;
                }
            }
            assertTrue(right > 380 && right < 387, "글 오른쪽 끝 " + right);
        }
        BufferedImage narrow = Snap.paint(chart(NOW, THIS_WEEK), 150, H);
        for (int x = 0; x < 150; x++) {
            assertFalse(near(line, narrow.getRGB(x, 10)), "왼쪽으로 나간 점 " + x);
        }
    }

    /** 지난 주(오늘 11-25) 11-16이 든 주의 T-STAT-1 칸을 397x200에 둔다. */
    private static TrendChart past() {
        TrendChart c = chart("2026-11-25T12:00", THIS_WEEK, stat1());
        c.setSize(W, H);
        return c;
    }

    /** 칸의 (x, y)로 마우스를 움직인 뒤 올린 칸. */
    private static int moveTo(TrendChart c, int x, int y) {
        Input.mouse(c, MouseEvent.MOUSE_MOVED, x, y);
        return c.hover();
    }

    @Test
    void eTip3ColumnUnderMouse() {
        TrendChart c = past();
        for (int y : new int[] {0, 100, 199}) {
            assertEquals(-1, moveTo(c, 45, y), "왼쪽 46 안 " + y);
            assertEquals(0, moveTo(c, 46, y), "첫 칸 왼쪽 끝 " + y);
            assertEquals(0, moveTo(c, 94, y), "첫 칸 오른쪽 끝 " + y);
            assertEquals(1, moveTo(c, 95, y), "둘째 칸 " + y);
            assertEquals(6, moveTo(c, 386, y), "끝 칸 " + y);
            assertEquals(-1, moveTo(c, 387, y), "오른쪽 10 안 " + y);
        }
        TrendChart none = new TrendChart();
        none.setSize(W, H);
        assertEquals(-1, moveTo(none, 200, 100), "칸이 없을 때");
    }

    @Test
    void eTip5ClearOnExitAndSet() {
        TrendChart c = past();
        assertEquals(2, moveTo(c, 167, 100));
        Input.mouse(c, MouseEvent.MOUSE_EXITED, 400, 100);
        assertEquals(-1, c.hover(), "나감");
        assertEquals(2, moveTo(c, 167, 100));
        c.set(new Stats(Apps.data("2026-11-25T12:00", stat1())).trend(THIS_WEEK), d(25), false);
        assertEquals(-1, c.hover(), "set");
    }

    /** 700 폭 (1/1), (20/20)의 첫 칸 점은 (92, 44)이고 막대 위 끝은 152.3이다. */
    @Test
    void eTip6HoverPointAndDash() {
        TrendChart c = barChart(d(22), 1, 1, 20, 20);
        BufferedImage off = Snap.paint(c, 700, H);
        c.setHover(0);
        BufferedImage on = Snap.paint(c, 700, H);
        assertEquals(Theme.CARD_TOP.getRGB(), on.getRGB(cx(0), 44), "점 안");
        assertTrue(near(Theme.CHART_LINE, on.getRGB(cx(0) - 7, 44)), "반지름 6.5의 굵은 테두리");
        assertEquals(50, alpha(on, cx(0) - 10, 46), 3, "바깥 원");
        assertEquals(0, alpha(off, cx(0) - 10, 46), "올리지 않으면 바깥 원 없음");
        Rectangle text = new Rectangle(cx(0) - 16, 20, 32, 14);
        assertTrue(has(off, text, Theme.INK.getRGB()), "올리지 않으면 백분율 글");
        assertFalse(has(on, text, Theme.INK.getRGB()), "올린 점은 백분율 글 없음");
        int dash = 0;
        int gap = 0;
        for (int y = 130; y < 151; y++) {
            int argb = on.getRGB(cx(0), y);
            dash += argb >>> 24 > 0 && near(Theme.MINT_LINE, argb | 0xFF000000) ? 1 : 0;
            gap += argb == off.getRGB(cx(0), y) ? 1 : 0;
            assertFalse(near(Theme.MINT_LINE, off.getRGB(cx(0), y) | 0xFF000000), "올리지 않으면 점선 없음 " + y);
        }
        assertTrue(dash > 0 && gap > 0, "점선 " + dash + ", " + gap);
    }

    @Test
    void eTip1FirstLine() {
        assertEquals("11/20 (금)", past().tip(4).get(0), "주간");
        assertEquals("11/15 (일)", chart("2026-11-25T12:00", Period.week(d(16), DayOfWeek.SUNDAY)).tip(0).get(0), "일요일 시작");
        TrendChart nov = chart("2026-12-05T12:00", Period.month(d(1)));
        assertEquals("11/16 ~ 11/22", nov.tip(3).get(0), "월간");
        assertEquals("11/1", nov.tip(0).get(0), "하루짜리 첫 칸");
        assertEquals("11/30", nov.tip(5).get(0), "하루짜리 끝 칸");
    }

    @Test
    void eTip2TextLines() {
        TrendChart c = past();
        assertEquals(List.of("11/16 (월)", "완료 1개 / 전체 2개", "완료율 50%"), c.tip(0));
        assertEquals(List.of("11/17 (화)", "완료 0개 / 전체 1개", "완료율 0%"), c.tip(1));
        assertEquals(List.of("11/19 (목)", "셀 일정이 없어요"), c.tip(3), "셀 일정이 없는 지난 칸");
    }

    /** 칸 i에 올려 w 폭에 그리면 r이 말풍선 상자다. 안쪽 네 끝은 CARD_TOP, 바깥은 CARD_TOP이 아니고 테두리는 CARD_LINE과 CARD_TOP 사이다. */
    private static void bubbleAt(TrendChart c, int i, int w, Rectangle r, String name) {
        c.setHover(i);
        BufferedImage img = Snap.paint(c, w, H);
        int fill = Theme.CARD_TOP.getRGB();
        int x = r.x + r.width - 3;
        int y = r.y + r.height / 2;
        assertEquals(fill, img.getRGB(r.x + 2, y), name + " 왼쪽 안");
        assertEquals(fill, img.getRGB(x, y), name + " 오른쪽 안");
        assertEquals(fill, img.getRGB(x, r.y + 3), name + " 위 안");
        assertEquals(fill, img.getRGB(x, r.y + r.height - 4), name + " 아래 안");
        assertTrue(img.getRGB(r.x - 2, y) != fill && img.getRGB(r.x + r.width + 1, y) != fill, name + " 양옆 밖");
        assertTrue(img.getRGB(x, r.y - 2) != fill && img.getRGB(x, r.y + r.height + 1) != fill, name + " 위아래 밖");
        int edge = img.getRGB(r.x, y);
        assertTrue(edge != fill && between(edge, Theme.CARD_LINE, Theme.CARD_TOP), name + " 테두리");
        assertTrue(has(img, new Rectangle(r.x + 12, r.y + 7, 20, 13), Theme.INK.getRGB()), name + " 첫 줄 글");
    }

    @Test
    void eTip4BubblePlace() {
        Graphics2D g = pen(blank());
        FontMetrics fm = g.getFontMetrics(Theme.font(12));
        g.dispose();
        bubbleAt(barChart(d(22), 1, 2), 0, 700, new Rectangle(36, 21, 112, 59), "점 위");
        bubbleAt(barChart(d(22), 1, 1), 0, 700, new Rectangle(37, 64, 110, 59), "점 아래");
        TrendChart c = barChart(d(22), 9, 13);
        c.setSize(700, H);
        assertEquals(new Rectangle(32, 0, 119, 59), c.tipBox(fm, c.tip(0), 92, 79), "69% 점 79는 위");
        assertEquals(new Rectangle(32, 98, 119, 59), c.tipBox(fm, c.tip(0), 92, 78), "70% 점 78은 아래");
        TrendChart narrow = past();
        bubbleAt(narrow, 0, 200, new Rectangle(2, 21, 112, 59), "왼쪽 끝 2");
        bubbleAt(narrow, 6, 200, new Rectangle(98, 92, 100, 44), "오른쪽 끝 198, 바닥선 위");
        narrow.setHover(-1);
        assertFalse(has(Snap.paint(narrow, 200, H), new Rectangle(98, 92, 100, 44), Theme.CARD_TOP.getRGB()), "올리지 않으면 없음");
    }

    /** 프로토타입과 일부러 다름(05 통계): 오늘 뒤 칸과 셀 일정이 없는 기간에도 말풍선을 보인다. */
    @Test
    void eTip7LaterColumnsAndEmptyPeriod() {
        TrendChart later = chart(NOW, THIS_WEEK, stat1());
        later.setSize(W, H);
        assertEquals(3, moveTo(later, 216, 100), "오늘 뒤 칸에 올림");
        assertEquals(List.of("11/19 (목)", "셀 일정이 없어요"), later.tip(3));
        bubbleAt(later, 3, W, new Rectangle(166, 92, 100, 44), "오늘 뒤 칸");
        TrendChart none = chart(NOW, THIS_WEEK);
        none.setSize(W, H);
        assertEquals(0, moveTo(none, 60, 100), "빈 기간의 첫 칸에 올림");
        assertEquals(List.of("11/16 (월)", "셀 일정이 없어요"), none.tip(0));
        bubbleAt(none, 0, W, new Rectangle(20, 92, 100, 44), "빈 기간");
    }
}
