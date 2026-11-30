package planningpet.common.view;

import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.AbstractButton;
import javax.swing.JPanel;

/**
 * 사이드바 메뉴 판(design-system.md 11절, D-122). 메뉴 단추(RoundButtonUI.NAV)를 GridLayout으로 놓는다. 고른 메뉴는 Bold에 2px 떠
 * 있고 나머지는 Medium에 제자리다(C3). 고른 메뉴의 `NAV_PILL` 알약과 막대, 마우스 올림 알약은 단추 대신 판이 그려 표시가 메뉴 사이를
 * 미끄러질 수 있다.
 */
public final class NavRail extends JPanel {
    /** 단추의 아이콘과 글이 위로 뜬 거리(Double). RoundButtonUI가 그리기 전에 옮긴다. */
    public static final String LIFT = "planningpet.nav.lift";
    private AbstractButton target;

    public NavRail() {
        super(new GridLayout(0, 1, 0, 4));
    }

    /** 표시의 지금 y(판 좌표). */
    public double pillY() {
        return target == null ? 0 : target.getY();
    }

    /** 단추가 뜬 거리. */
    public static double lift(AbstractButton b) {
        return b.getClientProperty(LIFT) instanceof Double d ? d : 0;
    }

    /** b를 고른다. 이미 고른 메뉴면 아무것도 하지 않는다. b는 Bold에 2px 뜨고 나머지는 Medium에 제자리다. */
    public void select(AbstractButton b) {
        if (b == target) {
            return;
        }
        target = b;
        for (Component c : getComponents()) {
            if (c instanceof AbstractButton m) {
                bold(m, m == b);
                setLift(m, m == b ? Motion.NAV_LIFT_PX : 0);
            }
        }
        repaint();
    }

    private static void bold(AbstractButton b, boolean on) {
        Font f = on ? Theme.bold(15) : Theme.font(15);
        if (!f.equals(b.getFont())) {
            b.setFont(f);
        }
    }

    private void setLift(AbstractButton b, double lift) {
        b.putClientProperty(LIFT, lift);
        repaint();
    }

    /** 자식보다 먼저 마우스 올림 알약과 선택 표시(알약과 왼쪽 막대)를 그린다. 모양은 RoundButtonUI의 NAV 바탕과 같다. */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Component c : getComponents()) {
            if (c instanceof AbstractButton b && b != target && b.isEnabled() && b.getModel().isRollover()) {
                g.setColor(Theme.NAV_HOVER);
                pill(g, b.getX(), b.getY(), b.getWidth(), b.getHeight());
            }
        }
        if (target != null) {
            double y = pillY();
            int h = target.getHeight() - 3;
            g.setColor(Theme.NAV_PILL);
            pill(g, target.getX(), y, target.getWidth(), target.getHeight());
            g.setColor(Theme.MINT_DEEP);
            g.fill(new RoundRectangle2D.Double(target.getX() + 1, y + 7, 3, Math.max(8, h - 14), 3, 3));
        }
        g.dispose();
    }

    private static void pill(Graphics2D g, double x, double y, int w, int h) {
        int arc = Math.min(h - 3, 12);
        g.fill(new RoundRectangle2D.Double(x + 1, y + 1, w - 2, h - 3, arc, arc));
    }
}
