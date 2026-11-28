package planningpet.stats.view;

import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Map;
import javax.swing.JComponent;
import planningpet.common.view.Theme;
import planningpet.schedule.model.Category;
import planningpet.stats.model.Rate;

/** 일정 유형별 달성률(05 통계, 디자인 시스템 10절): 셀 일정이 있는 유형마다 아이콘, 이름, 색 막대, 백분율. */
final class KindBars extends JComponent {
    private Map<Category, Rate> rates = Map.of();

    /** 유형마다의 값. Stats.byCategory가 셀 일정이 있는 유형만 넘긴다(D-55). */
    void set(Map<Category, Rate> rates) {
        this.rates = rates;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        if (rates.isEmpty()) {
            g.setFont(Theme.font(14));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.INK_SUB);
            g.drawString(StatsArt.NONE, (getWidth() - fm.stringWidth(StatsArt.NONE)) / 2, getHeight() / 2 + fm.getAscent() / 2);
            g.dispose();
            return;
        }
        g.dispose();
    }
}
