package planningpet.stats.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import planningpet.common.view.Card;
import planningpet.common.view.Theme;

/**
 * 통계(05 통계, UC-24, D-55). 배치는 2026-11-23 통계 예시를 따른다(디자인 시스템 10절). 위 줄은 계획 달성률과 날짜별 일정 완료 추이,
 * 아래 줄은 일정 유형별 달성률(D-54)과 주간과 월간 요약이다. 값 채우기와 기간은 docs/porting/stats-screen.md S9i, 머리 오른쪽은 S9j다.
 */
public final class StatsScreen extends JPanel {
    final Donut donut = new Donut();
    final StatRow doneRow = new StatRow(StatRow.DONE, "완료한 일정");
    final StatRow leftRow = new StatRow(StatRow.LEFT, "미완료 일정");
    final StatRow totalRow = new StatRow(StatRow.TOTAL, "총 일정");
    /** 계획 달성률 카드 몸. 데이터 판("data")과 빈 글 판("empty")을 바꾼다. */
    final CardLayout rateCards = new CardLayout();
    final JPanel rateBody = new JPanel(rateCards);
    final JPanel rateData = rateData();
    final JLabel rateEmpty = empty();
    final TrendChart trend = new TrendChart();
    final KindBars kinds = new KindBars();
    final SummaryBox weekBox = new SummaryBox(false);
    final SummaryBox monthBox = new SummaryBox(true);
    final Card rateCard = rateCard();
    final Card trendCard = trendCard();
    final Card kindCard = kindCard();
    final Card summaryCard = summaryCard();

    public StatsScreen() {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 12));
        place(rateCard, 0, 0, 0.44, 0.55);
        place(trendCard, 1, 0, 0.56, 0.55);
        place(kindCard, 0, 1, 0.44, 0.45);
        place(summaryCard, 1, 1, 0.56, 0.45);
    }

    private void place(JComponent c, int x, int y, double wx, double wy) {
        GridBagConstraints k = new GridBagConstraints();
        k.gridx = x;
        k.gridy = y;
        k.weightx = wx;
        k.weighty = wy;
        k.fill = GridBagConstraints.BOTH;
        int g = Theme.GAP;
        k.insets = new Insets(y == 0 ? 0 : g / 2, x == 0 ? 0 : g / 2, y == 0 ? g / 2 : 0, x == 0 ? g / 2 : 0);
        c.setPreferredSize(new Dimension(100, 100));
        c.setMinimumSize(new Dimension(100, 100));
        add(c, k);
    }

    private static Card card() {
        Card c = new Card(new BorderLayout(0, 10));
        c.setBorder(BorderFactory.createEmptyBorder(14, 18, 18, 16));
        return c;
    }

    private Card rateCard() {
        Card c = card();
        rateBody.add(rateData, "data");
        rateBody.add(rateEmpty, "empty");
        c.add(rateBody, BorderLayout.CENTER);
        return c;
    }

    /** 왼쪽은 높이에 맞춘 정사각형 도넛, 오른쪽은 남은 폭의 세 줄을 세로 가운데에 둔다. */
    private JPanel rateData() {
        JPanel rows = new JPanel(new GridLayout(3, 1, 0, 10));
        rows.add(doneRow);
        rows.add(leftRow);
        rows.add(totalRow);
        JPanel data = new JPanel(null) {
            @Override
            public void doLayout() {
                int w = getWidth();
                int h = getHeight();
                int s = Math.max(100, Math.min(h, (int) (w * 0.5)));
                donut.setBounds(0, (h - s) / 2, s, s);
                int rh = Math.min(rows.getPreferredSize().height, h);
                rows.setBounds(s + 10, (h - rh) / 2, Math.max(0, w - s - 10), rh);
            }
        };
        data.add(donut);
        data.add(rows);
        return data;
    }

    private Card trendCard() {
        Card c = card();
        c.add(trend, BorderLayout.CENTER);
        return c;
    }

    private Card kindCard() {
        Card c = card();
        c.add(kinds, BorderLayout.CENTER);
        return c;
    }

    private Card summaryCard() {
        Card c = card();
        JPanel two = new JPanel(new GridLayout(1, 2, 14, 0));
        two.add(weekBox);
        two.add(monthBox);
        c.add(two, BorderLayout.CENTER);
        return c;
    }

    /** 셀 일정이 없을 때 카드 자리의 글(디자인 시스템 10절 빈 상태). */
    private static JLabel empty() {
        JLabel l = new JLabel(StatsArt.NONE, SwingConstants.CENTER);
        l.setFont(Theme.font(14));
        l.setForeground(Theme.INK_SUB);
        return l;
    }
}
