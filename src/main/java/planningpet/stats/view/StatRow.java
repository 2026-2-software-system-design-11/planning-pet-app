package planningpet.stats.view;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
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
    /** 오른쪽 끝의 값 글("{수}개"). StatsScreen이 넣고 다시 그린다. */
    String value = "";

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
        // 좁은 줄(O2, 05와 06이 정하지 않음, 페르소나 투표 전 잠정, 프로토타입과 일부러 다름): 이름과 값 사이가 띄어쓰기
        // 한 칸보다 좁으면 아이콘을 빼고, 그래도 좁으면 두 글을 한 단계 작게 한다. 화면 머리 부제와 같은 꼴이다.
        boolean icon = fits(g, 10 + s + 7, w);
        int down = icon || fits(g, 10, w) ? 0 : 1;
        if (icon) {
            switch (kind) {
                case DONE -> Icons.draw(g, Icons.Kind.CHECK, 10, iy, s, Theme.MINT_DEEP);
                case LEFT -> StatsArt.draw(g, StatsArt.Kind.RING, 10, iy, s, Theme.MINT_DEEP);
                default -> Icons.draw(g, Icons.Kind.CALENDAR, 10, iy, s, Theme.SATURDAY);
            }
        }
        g.setFont(Theme.bold(13 - down));
        FontMetrics fm = g.getFontMetrics();
        int base = 1 + (h + fm.getAscent() - fm.getDescent()) / 2;
        g.setColor(Theme.INK);
        g.drawString(name, icon ? 10 + s + 7 : 10, base);
        g.setFont(Theme.heavy(15 - down));
        fm = g.getFontMetrics();
        g.drawString(value, w - 10 - fm.stringWidth(value), base);
        g.dispose();
    }

    /** 이름을 left에 둘 때 이름 끝과 값 사이가 띄어쓰기 한 칸 이상인지. w는 알약 폭이다. */
    private boolean fits(Graphics2D g, int left, int w) {
        FontMetrics n = g.getFontMetrics(Theme.bold(13));
        FontMetrics v = g.getFontMetrics(Theme.heavy(15));
        return left + n.stringWidth(name) + n.stringWidth(" ") <= w - 10 - v.stringWidth(value);
    }
}
