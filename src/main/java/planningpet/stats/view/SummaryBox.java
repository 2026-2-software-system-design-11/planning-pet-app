package planningpet.stats.view;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import planningpet.common.view.Card;
import planningpet.common.view.Theme;
import planningpet.stats.model.Rate;

/**
 * 주간과 월간 요약의 상자 하나(05 통계, 디자인 시스템 10절): 위 띠(이번 주나 이번 달), 아래 왼쪽 달성률,
 * 오른쪽 얻은 포인트. 띠 높이와 글은 테스트가 보도록 static으로 뺐다(docs/porting/stats-screen.md S9g).
 */
final class SummaryBox extends JComponent {
    /** 이번 달 띠. 프로토타입이 StatsScreen.MONTH_BAND에 둔 값 그대로이고 쓰는 곳이 이 상자뿐이다. */
    static final Color MONTH_BAND = new Color(0xE4EEFC);
    private final boolean monthly;
    private String name = "";
    private String range = "";
    private Rate rate = new Rate(0, 0);
    private int points;

    SummaryBox(boolean monthly) {
        this.monthly = monthly;
    }

    /** 띠 이름("이번 주"), 기간 글("(11/16 ~ 11/22)"), 그 기간의 달성률과 얻은 포인트. StatsScreen이 넣는다(S9i). */
    void set(String name, String range, Rate rate, int points) {
        this.name = name;
        this.range = range;
        this.rate = rate;
        this.points = points;
        repaint();
    }

    /** 위 띠 높이. 상자 안 높이 h의 3분의 1이고 42를 넘지 않는다. */
    static int bandHeight(int h) {
        return Math.min(42, h / 3);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        int w = getWidth() - 4;
        int h = getHeight() - 6;
        int r = Theme.CARD_RADIUS;
        Card.shadow(g, 2, 1, w, h, r);
        g.setColor(Color.WHITE);
        g.fillRoundRect(2, 1, w, h, r, r);
        g.setColor(Theme.CARD_EDGE);
        g.drawRoundRect(2, 1, w - 1, h - 1, r, r);
        int bandH = bandHeight(h);
        band(g, w, bandH);
        g.dispose();
    }

    /** 위 띠. */
    private void band(Graphics2D g, int w, int bandH) {
        g.setColor(monthly ? MONTH_BAND : Theme.MINT_PALE);
        g.fill(new RoundRectangle2D.Double(9, 8, w - 14, bandH, 14, 14));
    }
}
