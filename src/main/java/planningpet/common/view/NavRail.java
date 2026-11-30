package planningpet.common.view;

import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.AbstractButton;
import javax.swing.JPanel;

/**
 * 사이드바 메뉴 판(design-system.md 11절, D-122). 메뉴 단추(RoundButtonUI.NAV)를 GridLayout으로 놓는다. 고른 메뉴는 Bold에 2px 떠
 * 있고 나머지는 Medium에 제자리다(C3).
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
}
