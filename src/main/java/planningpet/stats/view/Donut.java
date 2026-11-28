package planningpet.stats.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import javax.swing.JComponent;
import planningpet.common.view.Theme;
import planningpet.stats.model.Rate;

/**
 * 계획 달성률 도넛(05 통계, 디자인 시스템 10절). 위에서 시계 방향으로 끝낸 몫을 채우고 가운데에 백분율과
 * "(끝낸 수 / 셀 일정 수)"를 쓴다. 크기 셈은 테스트가 보도록 static으로 뺐다(docs/porting/stats-screen.md S9b).
 */
final class Donut extends JComponent {
    private Rate rate = new Rate(0, 0);

    Donut() {
        setPreferredSize(new Dimension(180, 180));
        setMinimumSize(new Dimension(120, 120));
    }

    void set(Rate rate) {
        this.rate = rate;
        repaint();
    }

    /** 고리를 담는 정사각형의 한 변. 칸의 짧은 변에서 8을 뺀다. */
    static int side(int w, int h) {
        return Math.min(w, h) - 8;
    }

    /** 고리 굵기. */
    static double ring(int side) {
        return Math.max(14, side * 0.14);
    }

    /** 가운데 흰 원판의 지름. */
    static double inner(int side) {
        double ring = ring(side);
        return side - ring - ring * 1.1;
    }

    /** 백분율 글 크기(아주 굵게). */
    static int big(double inner) {
        return (int) Math.max(22, inner * 0.3);
    }

    /** 끝낸 수 글 크기(Theme.font). */
    static int small(int big) {
        return Math.max(13, big * 2 / 5);
    }

    /** 끝낸 몫. 셀 일정이 없으면 0이다. */
    static double share(Rate r) {
        return r.total() == 0 ? 0 : (double) r.done() / r.total();
    }

    static String percent(Rate r) {
        return r.percent() + "%";
    }

    static String count(Rate r) {
        return "(" + r.done() + " / " + r.total() + ")";
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        int d = side(getWidth(), getHeight());
        double ring = ring(d);
        double x = (getWidth() - d) / 2.0 + ring / 2;
        double y = (getHeight() - d) / 2.0 + ring / 2;
        double r = d - ring;
        g.setStroke(new BasicStroke((float) ring));
        g.setColor(Theme.TRACK);
        g.draw(new Ellipse2D.Double(x, y, r, r));
        double share = share(rate);
        if (share > 0) {
            g.setPaint(new GradientPaint((float) (x + r), (float) y, Theme.MINT_TOP,
                    (float) x, (float) (y + r), Theme.MINT_DEEP));
            if (share >= 1) {
                g.draw(new Ellipse2D.Double(x, y, r, r));
            } else {
                g.setStroke(new BasicStroke((float) ring, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Arc2D.Double(x, y, r, r, 90, -360 * share, Arc2D.OPEN));
            }
        }
        // 가운데 흰 원판과 아래로 번지는 옅은 그림자 세 겹(예시의 도톰한 안쪽).
        double inner = inner(d);
        double ix = x + (r - inner) / 2;
        double iy = y + (r - inner) / 2;
        for (int i = 3; i >= 1; i--) {
            g.setColor(Theme.CARD_SHADOW);
            g.fill(new Ellipse2D.Double(ix - i + 1, iy + i, inner + 2 * i - 2, inner + i));
        }
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(ix, iy, inner, inner));

        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        int big = big(inner);
        g.setFont(Theme.heavy(big));
        FontMetrics fm = g.getFontMetrics();
        String pct = percent(rate);
        g.setColor(Theme.INK);
        g.drawString(pct, cx - fm.stringWidth(pct) / 2, cy + big / 6);
        g.setFont(Theme.font(small(big)));
        fm = g.getFontMetrics();
        String count = count(rate);
        g.setColor(Theme.INK_SUB);
        g.drawString(count, cx - fm.stringWidth(count) / 2, cy + big / 6 + fm.getHeight() + 2);
        g.dispose();
    }
}
