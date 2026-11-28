package planningpet.stats.view;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;

/** 도넛 오른쪽의 한 줄(05 통계, 디자인 시스템 10절): 아이콘, 이름, 값을 담은 옅은 알약. */
final class StatRow extends JComponent {
    static final int DONE = 0;
    static final int LEFT = 1;
    static final int TOTAL = 2;
    /** 줄 바탕. 프로토타입이 Theme 밖에 적은 값 그대로다. */
    static final Color FILL = new Color(0xF4FAFB);
    private final int kind;
    private final String name;

    StatRow(int kind, String name) {
        this.kind = kind;
        this.name = name;
        setPreferredSize(new Dimension(150, 38));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        int w = getWidth() - 2;
        int h = getHeight() - 3;
        g.setColor(FILL);
        g.fill(new RoundRectangle2D.Double(1, 1, w, h, h, h));
        g.setColor(Theme.CARD_EDGE);
        g.draw(new RoundRectangle2D.Double(1, 1, w - 1, h - 1, h, h));
        int s = 20;
        int iy = 1 + (h - s) / 2;
        switch (kind) {
            case DONE -> Icons.draw(g, Icons.Kind.CHECK, 10, iy, s, Theme.MINT_DEEP);
            case LEFT -> StatsArt.draw(g, StatsArt.Kind.RING, 10, iy, s, Theme.MINT_DEEP);
            default -> Icons.draw(g, Icons.Kind.CALENDAR, 10, iy, s, Theme.SATURDAY);
        }
        g.dispose();
    }
}
