package planningpet.stats.view;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Map;
import javax.swing.JComponent;
import planningpet.common.view.Theme;
import planningpet.schedule.model.Category;
import planningpet.stats.model.Rate;

/** 일정 유형별 달성률(05 통계, 디자인 시스템 10절): 셀 일정이 있는 유형마다 아이콘, 이름, 색 막대, 백분율. */
final class KindBars extends JComponent {
    /** 줄 묶음 뒤의 옅은 판, 그 테두리, 줄 사이 선. 프로토타입이 Theme 밖에 적은 값 그대로다. */
    static final Color PLATE = new Color(0xF7FBFC);
    static final Color PLATE_EDGE = new Color(0xE8F2F5);
    static final Color LINE = new Color(0xEAF3F6);
    private Map<Category, Rate> rates = Map.of();

    /** 유형마다의 값. Stats.byCategory가 셀 일정이 있는 유형만 넘긴다(D-55). */
    void set(Map<Category, Rate> rates) {
        this.rates = rates;
        repaint();
    }

    /** 줄 높이. 줄이 넷보다 적어도 넷 몫으로 나누고 46을 넘지 않는다. */
    static int rowHeight(int h, int n) {
        return Math.min(46, h / Math.max(n, 4));
    }

    /** 첫 줄의 위. 줄 묶음을 세로 가운데보다 4 위에 두고 0보다 위로 올리지 않는다. */
    static int top(int h, int n) {
        return Math.max(0, (h - rowHeight(h, n) * n) / 2 - 4);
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
        int n = rates.size();
        int rowH = rowHeight(getHeight(), n);
        int y = top(getHeight(), n);
        int w = getWidth();
        // 2026-11-23 통계 예시처럼 줄 묶음 뒤에 옅은 판을 깐다.
        g.setColor(PLATE);
        g.fill(new RoundRectangle2D.Double(0, y - 4, w - 1, rowH * n + 8, 16, 16));
        g.setColor(PLATE_EDGE);
        g.draw(new RoundRectangle2D.Double(0, y - 4, w - 1, rowH * n + 8, 16, 16));
        // 이름 칸은 가장 긴 "개인/취미", 백분율 칸은 "100%" 폭이라 줄마다 막대 자리가 같다.
        int nameW = getFontMetrics(Theme.bold(15)).stringWidth("개인/취미");
        int barX = 12 + 26 + 14 + nameW + 18;
        g.setFont(Theme.heavy(17));
        int pctW = g.getFontMetrics().stringWidth("100%");
        int barW = Math.max(30, w - barX - pctW - 22);
        int i = 0;
        for (Category c : Category.values()) {
            Rate rate = rates.get(c);
            if (rate == null) {
                continue;
            }
            StatsArt.Look look = StatsArt.look(c);
            int mid = y + rowH / 2;
            if (i > 0) {
                g.setColor(LINE);
                g.drawLine(6, y, w - 6, y);
            }
            StatsArt.draw(g, look.icon(), 12, mid - 13, 26, look.ink());
            g.setFont(Theme.bold(15));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.INK);
            g.drawString(c.label(), 12 + 26 + 14, mid + fm.getAscent() / 2 - 2);
            int bh = 14;
            g.setColor(Theme.TRACK);
            g.fill(new RoundRectangle2D.Double(barX, mid - bh / 2.0, barW, bh, bh, bh));
            double share = rate.total() == 0 ? 0 : (double) rate.done() / rate.total();
            if (share > 0) {
                double fw = Math.max(bh, barW * share);
                g.setPaint(new GradientPaint(barX, 0, look.top(), barX + barW, 0, look.bottom()));
                g.fill(new RoundRectangle2D.Double(barX, mid - bh / 2.0, fw, bh, bh, bh));
            }
            g.setFont(Theme.heavy(17));
            fm = g.getFontMetrics();
            String pct = rate.percent() + "%";
            g.setColor(Theme.INK);
            g.drawString(pct, w - 8 - fm.stringWidth(pct), mid + fm.getAscent() / 2 - 2);
            y += rowH;
            i++;
        }
        g.dispose();
    }
}
