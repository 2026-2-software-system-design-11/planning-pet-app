package planningpet.stats.view;

import java.awt.BasicStroke;
import java.awt.Dimension;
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

    /** 끝낸 몫. 셀 일정이 없으면 0이다. */
    static double share(Rate r) {
        return r.total() == 0 ? 0 : (double) r.done() / r.total();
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
        g.dispose();
    }
}
