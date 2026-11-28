package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.common.view.Card;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;

/** 통계 화면 틀. 번호는 docs/porting/stats-screen.md S9h 2절. 그림을 견주지 않고 배치, 글, 점 색을 본다. */
@ExtendWith(ThemeOn.class)
class StatsScreenTest {
    /** 카드 판 w x h의 화면(여백 8, 8, 8, 12)을 창 없이 배치한다. */
    private static StatsScreen screen(int w, int h) {
        StatsScreen s = new StatsScreen();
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
        StatsScreen none = new StatsScreen();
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
        StatsScreen s = new StatsScreen();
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
    void E_SBOARD_3_pawsOnThreeCards() {
        StatsScreen s = screen(784, 540);
        for (Card c : new Card[] {s.rateCard, s.kindCard, s.summaryCard}) {
            assertEquals(new Dimension(46, 34), east(c).getSize());
            assertEquals(34, title(c).getHeight());
        }
        assertNull(east(s.trendCard));
        assertEquals(30, title(s.trendCard).getHeight());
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
        StatsScreen s = new StatsScreen();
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
}
