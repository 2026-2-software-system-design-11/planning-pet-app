package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.controller.AppController;
import planningpet.app.view.AppWindow;
import planningpet.common.view.Card;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;
import planningpet.pet.view.PetArt;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Task;
import planningpet.stats.model.Period;
import planningpet.stats.model.Rate;
import planningpet.stats.model.Stats;

/** 통계 화면. 번호는 docs/porting/stats-screen.md S9h, S9i, S9j 2절. 그림을 견주지 않고 배치, 글, 점 색, 부품이 받은 값을 본다. */
@ExtendWith(ThemeOn.class)
class StatsScreenTest {
    /** 일정 tasks가 있는 앱 데이터의 화면. 지금은 11-17(화) 12:00, 한 주 시작 월요일이다. 값은 refresh 뒤에 들어간다. */
    private static StatsScreen open(Task... tasks) {
        return new StatsScreen(Apps.data("2026-11-17T12:00", tasks));
    }

    /** 06 29번 T-STAT-1의 일정: 11-16 끝낸 할 일(운동), 11-16 할 일(기타), 11-17 할 일, 11-18 할 일. */
    private static Task[] stat1() {
        return new Task[] {task("a", d(16)).category(Category.EXERCISE).done(d(16)).task(), task("b", d(16)).task(),
            task("c", d(17)).task(), task("d", d(18)).task()};
    }

    /** 지금 now(앱 데이터의 시각)의 빈 화면. */
    private static StatsScreen at(String now) {
        return new StatsScreen(Apps.data(now));
    }

    private static String text(StatsScreen s) {
        return StatsScreen.periodText(s.period());
    }

    /** 카드 판 w x h의 화면(여백 8, 8, 8, 12)을 창 없이 배치한다. */
    private static StatsScreen screen(int w, int h) {
        StatsScreen s = open();
        Snap.layOut(s, w + 20, h + 16);
        return s;
    }

    private static Card[] cards(StatsScreen s) {
        return new Card[] {s.rateCard, s.trendCard, s.kindCard, s.summaryCard};
    }

    /** 카드의 제목 줄(BorderLayout 위). */
    private static JPanel title(Card c) {
        return (JPanel) ((BorderLayout) c.getLayout()).getLayoutComponent(BorderLayout.NORTH);
    }

    private static Component east(Card c) {
        return ((BorderLayout) title(c).getLayout()).getLayoutComponent(BorderLayout.EAST);
    }

    /** 제목 줄 왼쪽 묶음의 제목 글(0)과 "?"(1). */
    private static JLabel left(Card c, int i) {
        JPanel row = title(c);
        return (JLabel) ((JPanel) ((BorderLayout) row.getLayout()).getLayoutComponent(BorderLayout.WEST)).getComponent(i);
    }

    @Test
    void E_SBOARD_1_cardsSplitTheBoard() {
        StatsScreen s = screen(784, 540);
        Rectangle[] small = {new Rectangle(8, 8, 351, 280), new Rectangle(371, 8, 420, 280),
            new Rectangle(8, 300, 351, 247), new Rectangle(371, 300, 420, 247)};
        StatsScreen big = screen(1200, 800);
        Rectangle[] wide = {new Rectangle(8, 8, 534, 423), new Rectangle(554, 8, 653, 423),
            new Rectangle(8, 443, 534, 364), new Rectangle(554, 443, 653, 364)};
        StatsScreen none = open();
        assertDoesNotThrow(() -> Snap.layOut(none, 0, 0));
        for (int i = 0; i < 4; i++) {
            assertEquals(small[i], cards(s)[i].getBounds());
            assertEquals(wide[i], cards(big)[i].getBounds());
            assertEquals(new Rectangle(0, 0, 0, 0), cards(none)[i].getBounds());
            assertEquals(new Dimension(100, 100), cards(s)[i].getPreferredSize());
            assertEquals(new Dimension(100, 100), cards(s)[i].getMinimumSize());
        }
    }

    @Test
    void E_SBOARD_2_titleRows() {
        StatsScreen s = open();
        String[] names = {"계획 달성률", "날짜별 일정 완료 추이", "일정 유형별 달성률", "주간과 월간 요약"};
        String[] helps = {StatsScreen.HELP_RATE, StatsScreen.HELP_TREND, StatsScreen.HELP_KIND, StatsScreen.HELP_SUM};
        for (int i = 0; i < 4; i++) {
            JLabel label = left(cards(s)[i], 0);
            JLabel q = left(cards(s)[i], 1);
            assertEquals(names[i], label.getText());
            assertEquals(Theme.heavy(21), label.getFont());
            assertEquals(30, label.getIcon().getIconWidth());
            assertEquals(10, label.getIconTextGap());
            assertEquals(20, q.getIcon().getIconWidth());
            assertEquals("<html><div style='width:250px'>" + helps[i] + "</div></html>", q.getToolTipText());
            assertEquals(names[i] + " 설명", q.getAccessibleContext().getAccessibleName());
        }
        assertEquals("끝낸 수 / 셀 일정 수예요. 셀 일정은 고른 기간 안에서 오늘까지인 날의 할 일과 고정 일정이고, 앞날의 일정은 세지 않아요.",
                StatsScreen.HELP_RATE);
    }

    @Test
    void E_SBOARD_3_pawsOnAllFourCards() {
        StatsScreen s = screen(784, 540);
        for (Card c : cards(s)) {
            assertEquals(new Dimension(46, 34), east(c).getSize());
            assertEquals(34, title(c).getHeight());
        }
        BufferedImage img = Snap.paint((JComponent) east(s.rateCard));
        int[] b = KindBarsTest.box(img, Theme.MINT_SELECTED, 0);
        assertTrue(b[0] >= 4 && b[1] >= 0 && b[2] <= 40 && b[3] <= 32);
        assertTrue(KindBarsTest.box(img.getSubimage(4, 14, 18, 18), Theme.MINT_SELECTED, 0)[2] > 0);
        assertTrue(KindBarsTest.box(img.getSubimage(26, 0, 14, 10), Theme.MINT_SELECTED, 0)[2] > 0);
        int alpha = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                alpha = Math.max(alpha, img.getRGB(x, y) >>> 24);
            }
        }
        assertEquals(150, alpha);
    }

    @Test
    void E_SBOARD_4_donutAndRows() {
        StatsScreen s = open();
        Container rows = s.doneRow.getParent();
        Snap.layOut(s.rateData, 317, 204);
        assertEquals(new Rectangle(0, 23, 158, 158), s.donut.getBounds());
        assertEquals(new Rectangle(168, 35, 149, 134), rows.getBounds());
        Snap.layOut(s.rateData, 150, 204);
        assertEquals(new Rectangle(0, 52, 100, 100), s.donut.getBounds());
        assertEquals(new Rectangle(110, 35, 40, 134), rows.getBounds());
        Snap.layOut(s.rateData, 317, 100);
        assertEquals(new Rectangle(0, 0, 100, 100), s.donut.getBounds());
        assertEquals(new Rectangle(110, 0, 207, 100), rows.getBounds());
        assertDoesNotThrow(() -> Snap.layOut(s.rateData, 0, 0));
        assertEquals(new Rectangle(110, 0, 0, 0), rows.getBounds());
    }

    @Test
    void E_SBOARD_5_dataFirstThenEmptyText() {
        StatsScreen s = screen(784, 540);
        assertTrue(s.rateData.isVisible());
        assertFalse(s.rateEmpty.isVisible());
        assertEquals(StatsArt.NONE, s.rateEmpty.getText());
        assertEquals(Theme.font(14), s.rateEmpty.getFont());
        assertEquals(Theme.INK_SUB, s.rateEmpty.getForeground());
        s.rateCards.show(s.rateBody, "empty");
        assertFalse(s.rateData.isVisible());
        assertTrue(s.rateEmpty.isVisible());
    }

    @Test
    void E_SBOARD_6_onlyCardsPaintAfterClear() {
        StatsScreen s = screen(784, 540);
        Theme.clear(s);
        BufferedImage img = Snap.paint(s);
        for (int[] p : new int[][] {{4, 4}, {365, 100}, {100, 294}, {800, 552}}) {
            assertEquals(0, img.getRGB(p[0], p[1]) >>> 24, p[0] + ", " + p[1]);
        }
        for (Card c : cards(s)) {
            assertEquals(255, img.getRGB(c.getX() + 30, c.getY() + c.getHeight() - 30) >>> 24);
        }
    }

    @Test
    void T_STAT_1_valuesOfThisWeek() {
        StatsScreen s = open(stat1());
        s.refresh();
        assertEquals(new Rate(1, 2), s.donut.rate);
        assertEquals("50%", Donut.percent(s.donut.rate));
        assertEquals("(1 / 2)", Donut.count(s.donut.rate));
        assertEquals(List.of("1개", "1개", "2개"), List.of(s.doneRow.value, s.leftRow.value, s.totalRow.value));
        assertTrue(s.rateData.isVisible());
        assertFalse(s.rateEmpty.isVisible());
    }

    @Test
    void E_SPER_1_firstPeriodIsThisWeek() {
        assertEquals("11/16 ~ 11/22", text(open()));
        assertFalse(open().period().monthly());
        assertEquals("11/16 ~ 11/22", text(at("2026-11-23T03:59")));
        assertEquals("11/23 ~ 11/29", text(at("2026-11-23T04:00")));
    }

    @Test
    void E_SPER_2_stepBackAndForth() {
        StatsScreen s = open();
        s.step(1);
        assertEquals("11/23 ~ 11/29", text(s));
        s.step(-2);
        assertEquals("11/9 ~ 11/15", text(s));
        StatsScreen m = open();
        m.setMonthly(true);
        m.step(1);
        assertEquals("2026년 12월", text(m));
        m.step(1);
        assertEquals("2027년 1월", text(m));
        m.step(-3);
        assertEquals("2026년 10월", text(m));
    }

    @Test
    void E_SPER_3_weekToMonthUsesTodayOrFirstDay() {
        String[] months = {"2026년 11월", "2026년 11월", "2026년 12월"};
        int[] steps = {0, 2, 3};
        for (int i = 0; i < 3; i++) {
            StatsScreen s = open();
            s.step(steps[i]);
            s.setMonthly(true);
            assertEquals(months[i], text(s));
            assertTrue(s.period().monthly());
        }
    }

    @Test
    void E_SPER_4_monthToWeekUsesTodayOrFirstDay() {
        String[] weeks = {"11/16 ~ 11/22", "11/30 ~ 12/6", "9/28 ~ 10/4"};
        int[] steps = {0, 1, -1};
        for (int i = 0; i < 3; i++) {
            StatsScreen s = open();
            s.setMonthly(true);
            s.step(steps[i]);
            s.setMonthly(false);
            assertEquals(weeks[i], text(s));
        }
    }

    @Test
    void E_SPER_6_sameModeKeepsPeriod() {
        StatsScreen s = open();
        s.step(-1);
        s.setMonthly(false);
        assertEquals("11/9 ~ 11/15", text(s));
        s.setMonthly(true);
        s.step(1);
        s.setMonthly(true);
        assertEquals("2026년 12월", text(s));
    }

    @Test
    void T_STAT_6_emptyTextInFourPlaces() {
        StatsScreen s = open();
        s.refresh();
        assertTrue(s.rateEmpty.isVisible());
        assertFalse(s.rateData.isVisible());
        assertTrue(s.trend.empty());
        assertEquals(Map.of(), s.kinds.rates);
        assertEquals(new Rate(0, 0), s.weekBox.rate);
        assertEquals(new Rate(0, 0), s.monthBox.rate);
    }

    @Test
    void T_STAT_9_previousWeekIsEmpty() {
        StatsScreen s = open(task("P", d(9)).period(d(9), d(16)).task(), task("Q", d(16)).period(d(16), d(22)).task(),
                task("R", d(10)).period(d(10), d(20)).done(d(16)).task());
        s.refresh();
        assertEquals(new Rate(1, 2), s.donut.rate);
        assertTrue(s.rateData.isVisible());
        s.step(-1);
        assertEquals("11/9 ~ 11/15", text(s));
        assertEquals(new Rate(0, 0), s.donut.rate);
        assertTrue(s.rateEmpty.isVisible());
    }

    @Test
    void T_STAT_10_sundayStart() {
        AppData data = Apps.data("2026-11-17T12:00");
        data.setWeekStart(DayOfWeek.SUNDAY);
        StatsScreen s = new StatsScreen(data);
        s.refresh();
        assertEquals("11/15 ~ 11/21", text(s));
        assertEquals(7, s.trend.buckets.size());
        s.setMonthly(true);
        assertEquals("2026년 11월", text(s));
        assertEquals(5, s.trend.buckets.size());
    }

    @Test
    void E_SPER_5_weekStartChangeMovesTheWeek() {
        AppData data = Apps.data("2026-11-17T12:00");
        StatsScreen s = new StatsScreen(data);
        StatsScreen m = new StatsScreen(data);
        m.setMonthly(true);
        data.setWeekStart(DayOfWeek.SUNDAY);
        s.refresh();
        m.refresh();
        assertEquals("11/15 ~ 11/21", text(s));
        assertEquals(DayOfWeek.SUNDAY, s.period().from().getDayOfWeek());
        assertEquals("2026년 11월", text(m));
    }

    /** T-STAT-1 일정에 11-16 출석이 있는 앱 데이터. */
    private static AppData attended() {
        AppData data = Apps.data("2026-11-17T12:00", stat1());
        data.setAttendDays(Set.of(d(16)));
        return data;
    }

    @Test
    void E_SBOARD_7_partsGetValuesOfThePeriod() {
        AppData data = attended();
        Stats stats = new Stats(data);
        StatsScreen s = new StatsScreen(data);
        for (boolean monthly : new boolean[] {false, true}) {
            s.setMonthly(monthly);
            Period p = s.period();
            assertEquals(stats.trend(p), s.trend.buckets);
            assertEquals(d(17), s.trend.today);
            assertEquals(monthly, s.trend.monthly);
            assertEquals(stats.byCategory(p), s.kinds.rates);
            Rate r = stats.rate(p);
            assertEquals(r, s.donut.rate);
            assertEquals(List.of(r.done() + "개", (r.total() - r.done()) + "개", r.total() + "개"),
                    List.of(s.doneRow.value, s.leftRow.value, s.totalRow.value));
        }
    }

    @Test
    void E_SBOARD_8_summaryIsThisWeekAndThisMonth() {
        AppData data = attended();
        Stats stats = new Stats(data);
        Period week = Period.week(d(17), DayOfWeek.MONDAY);
        Period month = Period.month(d(17));
        StatsScreen s = new StatsScreen(data);
        s.step(-1);
        StatsScreen m = new StatsScreen(data);
        m.setMonthly(true);
        m.step(-1);
        for (StatsScreen x : new StatsScreen[] {s, m}) {
            assertEquals(List.of("이번 주", "(11/16 ~ 11/22)"), List.of(x.weekBox.name, x.weekBox.range));
            assertEquals(stats.rate(week), x.weekBox.rate);
            assertEquals(20, x.weekBox.points);
            assertEquals(List.of("이번 달", "(2026년 11월)"), List.of(x.monthBox.name, x.monthBox.range));
            assertEquals(stats.rate(month), x.monthBox.rate);
            assertEquals(stats.points(month), x.monthBox.points);
        }
        assertEquals(new Rate(1, 2), s.weekBox.rate);
    }

    @Test
    void E_SPER_7_shownGoesBackToThisWeek() {
        StatsScreen m = new StatsScreen(attended());
        m.setMonthly(true);
        m.step(-2);
        m.shown();
        assertFalse(m.period().monthly());
        assertEquals("11/16 ~ 11/22", text(m));
        assertEquals(new Rate(1, 2), m.donut.rate);
        StatsScreen s = open();
        s.step(3);
        s.shown();
        assertEquals("11/16 ~ 11/22", text(s));
    }

    /** 머리 오른쪽을 알맞은 크기(516x64)로 배치한 화면. 값은 refresh로 넣는다. */
    private static StatsScreen head(Task... tasks) {
        StatsScreen s = open(tasks);
        s.refresh();
        Snap.layOut(s.headControls(), 516, 64);
        return s;
    }

    /** 단추의 (5, 5)를 왼쪽 단추로 한 번 누르고 뗀다. */
    private static void press(AbstractButton b) {
        Input.mouse(b, MouseEvent.MOUSE_PRESSED);
        Input.mouse(b, MouseEvent.MOUSE_RELEASED);
    }

    /** 아이콘을 18x18 그림에 그린 점들. */
    private static int[] dots(Icon icon) {
        BufferedImage img = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return Snap.pixels(img);
    }

    /** 아이콘의 다 칠한 점의 색. */
    private static int ink(Icon icon) {
        return Arrays.stream(dots(icon)).filter(p -> p >>> 24 == 255).findFirst().orElse(0);
    }

    @Test
    void E_SHEAD_1_peekingCat() {
        BufferedImage face = new BufferedImage(128, 112, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = face.createGraphics();
        PetArt.drawFace(g, PetKind.CAT, Set.of(WearId.BASIC_NECKLACE), 64, 60, 112);
        g.dispose();
        assertArrayEquals(Snap.pixels(face), Snap.pixels(StatsArt.PEEK_CAT));
        JComponent peek = (JComponent) head().headControls().getComponent(0);
        assertEquals(new Dimension(73, 64), peek.getSize());
        // 상자가 36 높아지면 그림의 가장 아랫점도 36 내려간다(그림을 상자 아래에 붙임).
        assertEquals(lowest(Snap.paint(peek, 73, 64)) + 36, lowest(Snap.paint(peek, 73, 100)));
    }

    /** 그림에서 칠한 점이 있는 가장 아래 줄. */
    private static int lowest(BufferedImage img) {
        int low = -1;
        for (int i = 0; i < img.getWidth() * img.getHeight(); i++) {
            low = img.getRGB(i % img.getWidth(), i / img.getWidth()) >>> 24 > 0 ? i / img.getWidth() : low;
        }
        return low;
    }

    private static List<Boolean> pressed(StatsScreen s) {
        return List.of(s.weekButton.isSelected(), s.monthButton.isSelected());
    }

    @Test
    void E_SHEAD_2_weekAndMonthButtons() {
        StatsScreen s = head();
        for (JToggleButton b : new JToggleButton[] {s.weekButton, s.monthButton}) {
            assertEquals(Theme.bold(15), b.getFont());
            assertEquals(Theme.ICON.getRGB(), ink(b.getIcon()));
            assertEquals(Color.WHITE.getRGB(), ink(b.getSelectedIcon()));
            assertEquals(7, b.getIconTextGap());
            assertEquals(new Insets(8, 16, 11, 18), b.getInsets());
        }
        assertEquals(List.of("주간", "월간"), List.of(s.weekButton.getText(), s.monthButton.getText()));
        assertEquals("한 주씩 봐요. 한 주는 설정의 한 주 시작 요일부터예요", s.weekButton.getToolTipText());
        assertEquals("한 달씩 봐요", s.monthButton.getToolTipText());
        assertEquals(List.of(true, false), pressed(s));
        s.monthButton.doClick();
        assertEquals(List.of(false, true), pressed(s));
        s.shown();
        assertEquals(List.of(true, false), pressed(s));
        s.setMonthly(true);
        assertEquals(List.of(false, true), pressed(s));
    }

    @Test
    void E_SHEAD_3_arrowButtons() {
        StatsScreen s = head();
        JButton[] arrows = {s.prevButton, s.nextButton};
        StatsArt.Kind[] kinds = {StatsArt.Kind.LEFT, StatsArt.Kind.RIGHT};
        String[] names = {"이전 기간", "다음 기간"};
        for (int i = 0; i < 2; i++) {
            assertArrayEquals(dots(StatsArt.icon(kinds[i], 18, Theme.ICON)), dots(arrows[i].getIcon()));
            assertEquals(18, arrows[i].getIcon().getIconWidth());
            assertEquals(new Insets(8, 9, 11, 9), arrows[i].getInsets());
            assertEquals(names[i], arrows[i].getToolTipText());
            assertEquals(names[i], arrows[i].getAccessibleContext().getAccessibleName());
        }
        press(s.prevButton);
        assertEquals("11/9 ~ 11/15", text(s));
        press(s.nextButton);
        press(s.nextButton);
        assertEquals("11/23 ~ 11/29", text(s));
    }

    @Test
    void E_SHEAD_4_periodText() {
        StatsScreen s = head();
        JLabel l = s.periodLabel;
        assertEquals(Theme.heavy(17), l.getFont());
        assertEquals(Theme.INK, l.getForeground());
        assertEquals(SwingConstants.CENTER, l.getHorizontalAlignment());
        FontMetrics fm = l.getFontMetrics(l.getFont());
        Dimension size = new Dimension(Math.max(fm.stringWidth("2026년 12월"), fm.stringWidth("12/21 ~ 12/27")) + 20, 38);
        assertEquals(List.of("11/16 ~ 11/22", "기간 11/16 ~ 11/22", size),
                List.of(l.getText(), l.getAccessibleContext().getAccessibleName(), l.getPreferredSize()));
        s.setMonthly(true);
        assertEquals(List.of("2026년 11월", "기간 2026년 11월", size),
                List.of(l.getText(), l.getAccessibleContext().getAccessibleName(), l.getPreferredSize()));
        // 2026~2099년의 주(두 한 주 시작)와 달의 글이 모두 칸 폭 안이다. 가장 넓은 "10/20 ~ 10/26"은 118, 칸은 131(Pretendard).
        for (Period p : new Period[] {Period.week(d(16), DayOfWeek.MONDAY), Period.week(d(16), DayOfWeek.SUNDAY),
            Period.month(d(16))}) {
            for (; p.from().getYear() < 2100; p = p.step(1)) {
                assertTrue(fm.stringWidth(StatsScreen.periodText(p)) <= size.width, StatsScreen.periodText(p));
            }
        }
    }

    @Test
    void E_SHEAD_5_whitePlates() {
        JComponent row = head().headControls();
        assertEquals(List.of(new Dimension(73, 64), new Dimension(186, 48), new Dimension(217, 48)),
                Arrays.stream(row.getComponents()).map(Component::getPreferredSize).toList());
        assertEquals(new Rectangle(10, 0, 73, 64), row.getComponent(0).getBounds());
        for (int i = 1; i <= 2; i++) {
            JComponent plate = (JComponent) row.getComponent(i);
            assertFalse(plate.isOpaque());
            assertEquals(new Insets(4, 5, 6, 5), plate.getInsets());
            BufferedImage img = Snap.paint(plate);
            Color inside = new Color(img.getRGB(4, 22), true);
            assertTrue(inside.getAlpha() >= 235 && inside.getRed() >= 245 && inside.getBlue() >= 245, inside.toString());
            assertEquals(Theme.CARD_EDGE.getRGB(), img.getRGB(plate.getWidth() / 2, 1) | 0xFF000000);
            assertEquals(0, img.getRGB(0, 0) >>> 24);
        }
    }

    @Test
    void E_SHEAD_6_buttonsChangePeriodAndValues() {
        StatsScreen s = head(stat1());
        press(s.monthButton);
        assertEquals(List.of("2026년 11월", new Rate(1, 2), true), List.of(s.periodLabel.getText(), s.donut.rate,
                s.trend.monthly));
        press(s.prevButton);
        assertEquals(List.of("2026년 10월", new Rate(0, 0)), List.of(s.periodLabel.getText(), s.donut.rate));
        assertTrue(s.rateEmpty.isVisible());
        press(s.weekButton);
        assertEquals(List.of("9/28 ~ 10/4", "기간 9/28 ~ 10/4", false), List.of(s.periodLabel.getText(),
                s.periodLabel.getAccessibleContext().getAccessibleName(), s.trend.monthly));
        press(s.nextButton);
        assertEquals("10/5 ~ 10/11", s.periodLabel.getText());
    }

    /** 05 창 구조의 통계 부제. */
    private static final String SUB = "나의 계획 실천과 일정 완료 추이를 한눈에 확인해요!";

    private static JLabel subtitle(Component c) {
        if (c instanceof JLabel l && String.valueOf(l.getText()).contains("한눈에")) {
            return l;
        }
        for (Component k : c instanceof Container box ? box.getComponents() : new Component[0]) {
            JLabel l = subtitle(k);
            if (l != null) {
                return l;
            }
        }
        return null;
    }

    @Test
    void E_SHEAD_7_headWidthShrinksSubtitle() {
        assertEquals(new Dimension(516, 64), open().headControls().getPreferredSize());
        AppData data = Apps.data("2026-11-17T12:00");
        AppWindow w = new AppWindow(data, new AppController(data, new MemoryStore(), e -> { }));
        StatsScreen s = new StatsScreen(data);
        w.addScreen("통계", SUB, s, s.headControls());
        Snap.layOut(w.root(), 1000, 680);
        JLabel sub = subtitle(w.root());
        assertEquals(List.of(222, 12, "<html>나의 계획 실천과 일정 완료<br>추이를 한눈에 확인해요!</html>"),
                List.of(sub.getWidth(), sub.getFont().getSize(), sub.getText()));
        assertEquals(null, sub.getIcon());
        assertEquals(516, s.headControls().getWidth());
    }
}
