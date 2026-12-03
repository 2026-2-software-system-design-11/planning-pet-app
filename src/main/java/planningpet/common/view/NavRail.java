package planningpet.common.view;

import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.function.BooleanSupplier;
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
    /** 판이 보이는지. 안 보이면 움직이지 않고 끝 모습으로 둔다. 창 없는 검사가 바꿔 끼운다. */
    public BooleanSupplier shown = this::isShowing;
    private final Motion motion;
    private AbstractButton target;
    /** 표시가 출발한 y와 미끄러짐의 곡선 진행값(1이면 target 자리). select마다 gen이 늘어 앞선 움직임을 멈춘다. */
    private double from;
    private double progress = 1;
    private int gen;

    public NavRail(Motion motion) {
        super(new GridLayout(0, 1, 0, 4));
        this.motion = motion;
    }

    /** 표시의 지금 y(판 좌표). */
    public double pillY() {
        return target == null ? 0 : from + (target.getY() - from) * progress;
    }

    /** 단추가 뜬 거리. */
    public static double lift(AbstractButton b) {
        return b.getClientProperty(LIFT) instanceof Double d ? d : 0;
    }

    /**
     * b를 고른다. 이미 고른 메뉴면 아무것도 하지 않는다. 처음 고르거나 판이 안 보이면 끝 모습으로 바로 둔다. 아니면 표시가 지금 그려진
     * 자리에서 NAV_SLIDE 동안 b로 미끄러지고, b는 NAV_SETTLE_AT에 Bold가 되어 NAV_LIFT 동안 뜨며, 떠난 메뉴는 바로 Medium이 되어 내려앉는다.
     */
    public void select(AbstractButton b) {
        if (b == target) {
            return;
        }
        AbstractButton old = target;
        from = pillY();
        target = b;
        int my = ++gen;
        if (old == null || !shown.getAsBoolean()) {
            progress = 1;
            for (Component c : getComponents()) {
                if (c instanceof AbstractButton m) {
                    bold(m, m == b);
                    setLift(m, m == b ? Motion.NAV_LIFT_PX : 0);
                }
            }
            repaint();
            return;
        }
        bold(old, false);
        drop(old);
        double start = lift(b);
        long t0 = motion.now();
        motion.play(now -> {
            if (gen != my) {
                return false;
            }
            double ms = (now - t0) / 1e6;
            progress = Motion.standard(ms / Motion.NAV_SLIDE);
            if (ms >= Motion.NAV_SETTLE_AT) {
                bold(b, true);
            }
            setLift(b, start + (Motion.NAV_LIFT_PX - start) * Motion.standard((ms - Motion.NAV_SETTLE_AT) / Motion.NAV_LIFT));
            return ms < Motion.NAV_SLIDE;
        });
    }

    /** 떠난 메뉴 b가 지금 뜬 거리에서 NAV_DROP 동안 내려앉는다. 다시 골라지면 멈춘다. */
    private void drop(AbstractButton b) {
        double start = lift(b);
        long t0 = motion.now();
        motion.play(now -> {
            if (b == target) {
                return false;
            }
            double p = Motion.standard((now - t0) / 1e6 / Motion.NAV_DROP);
            setLift(b, start * (1 - p));
            return p < 1;
        });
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
