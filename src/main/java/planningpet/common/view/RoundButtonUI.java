package planningpet.common.view;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;

/**
 * 디자인 시스템 5절의 버튼. 모던 라운드 사각형(arc=2*BUTTON_RADIUS).
 * 기본은 카드 바탕에 1px 테두리, 주 행동(PRIMARY)과 눌린 토글은 액센트 채움에 ON_PRIMARY 글자,
 * 내비게이션(NAV)은 선택 시 좌측 액센트 바와 NAV_PILL 바탕이다. 사이드바(NavRail 안)의 NAV 바탕은 NavRail이 그리고, 단추는
 * NavRail.LIFT만큼 아이콘과 글을 올려 그린다.
 */
public final class RoundButtonUI extends BasicButtonUI {
    /** 내비게이션 버튼에 붙이는 표시. */
    public static final String NAV = "planningpet.nav";
    /** 화면에서 가장 중요한 행동(출석, 일정 추가, 저장 등)에 붙이는 표시. */
    public static final String PRIMARY = "planningpet.primary";
    /** 치운 아이템처럼 글자를 흐리게 보일 때 붙이는 표시. */
    public static final String DIM = "planningpet.dim";

    public static ComponentUI createUI(JComponent c) {
        return new RoundButtonUI();
    }

    @Override
    protected void installListeners(AbstractButton b) {
        super.installListeners(b);
        Press.watch(b);
    }

    @Override
    public void installDefaults(AbstractButton b) {
        super.installDefaults(b);
        b.setOpaque(false);
        b.setBorder(new EmptyBorder(8, 12, 8, 12));
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        b.setContentAreaFilled(false);
    }

    private static boolean filled(AbstractButton b) {
        return !Boolean.TRUE.equals(b.getClientProperty(NAV))
                && (Boolean.TRUE.equals(b.getClientProperty(PRIMARY)) || (b instanceof JToggleButton && b.isSelected()));
    }

    @Override
    public void paint(Graphics graphics, JComponent c) {
        AbstractButton b = (AbstractButton) c;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        boolean nav = Boolean.TRUE.equals(b.getClientProperty(NAV));
        Press press = Press.of(b);
        boolean over = b.getModel().isRollover() && b.isEnabled();
        int w = b.getWidth() - 2;
        int h = b.getHeight() - 3;
        int arc = Math.min(h, 2 * Theme.BUTTON_RADIUS);
        if (!nav || !b.isSelected()) {
            // 고른 메뉴의 표시는 눌려도 줄지 않고 그 위의 아이콘과 글만 준다(design-system.md 11절).
            press.apply(g);
        }
        if (nav && b.getParent() instanceof NavRail) {
            // 바탕은 NavRail이 그린다. 선택 표시가 메뉴 사이를 미끄러진다(D-122).
        } else if (nav) {
            int navArc = Math.min(h, 12);
            if (b.isSelected()) {
                g.setColor(Theme.NAV_PILL);
                g.fillRoundRect(1, 1, w, h, navArc, navArc);
                g.setColor(Theme.MINT_DEEP);
                g.fillRoundRect(1, 7, 3, Math.max(8, h - 14), 3, 3);
            } else if (over) {
                g.setColor(Theme.NAV_HOVER);
                g.fillRoundRect(1, 1, w, h, navArc, navArc);
            }
        } else if (!b.isEnabled()) {
            g.setColor(Theme.BTN_DISABLED);
            g.fillRoundRect(1, 1, w, h, arc, arc);
            g.setColor(Theme.CARD_EDGE);
            g.drawRoundRect(1, 1, w - 1, h - 1, arc, arc);
        } else if (filled(b)) {
            Card.shadow(g, 1, 1, w, h, arc);
            Color top = press.mix(over ? Theme.MINT_TOP.brighter() : Theme.MINT_TOP, Theme.MINT_DEEP);
            g.setPaint(new GradientPaint(0, 0, top, 0, h, Theme.MINT_DEEP));
            g.fillRoundRect(1, 1, w, h, arc, arc);
            g.setColor(new Color(255, 255, 255, 36));
            g.drawRoundRect(2, 2, w - 3, h - 3, arc, arc);
        } else {
            Card.shadow(g, 1, 1, w, h, arc);
            Color bottom = press.mix(over ? Theme.MINT_PALE : Theme.BTN_BOTTOM, Theme.MINT_SOFT);
            g.setPaint(new GradientPaint(0, 0, Theme.CARD_TOP, 0, h, bottom));
            g.fillRoundRect(1, 1, w, h, arc, arc);
            g.setColor(press.mix(over ? Theme.MINT_LINE : Theme.CARD_EDGE, Theme.MINT_LINE));
            g.drawRoundRect(1, 1, w - 1, h - 1, arc, arc);
        }
        if (b.isFocusOwner() && !b.isFocusPainted() && !nav && b.isEnabled()) {
            g.setColor(Theme.FOCUS_RING);
            g.drawRoundRect(3, 3, w - 5, h - 5, Math.max(4, arc - 4), Math.max(4, arc - 4));
        }
        g.dispose();
        Graphics2D t = (Graphics2D) graphics.create();
        t.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        t.translate(0, -NavRail.lift(b));
        press.apply(t);
        super.paint(t, c);
        t.dispose();
    }

    @Override
    protected void paintText(Graphics g, AbstractButton b, java.awt.Rectangle r, String text) {
        Color own = b.getForeground() instanceof javax.swing.plaf.UIResource ? Theme.INK : b.getForeground();
        Color ink = !b.isEnabled() || Boolean.TRUE.equals(b.getClientProperty(DIM)) ? Theme.INK_DIM
                : filled(b) ? Theme.ON_PRIMARY : own;
        g.setColor(ink);
        g.setFont(b.getFont());
        int mnemonic = b.getDisplayedMnemonicIndex();
        BasicGraphicsUtils.drawStringUnderlineCharAt(b, (Graphics2D) g, text, mnemonic, r.x, r.y + g.getFontMetrics().getAscent());
    }

    @Override
    protected void paintButtonPressed(Graphics g, AbstractButton b) {
        // 눌림은 paint에서 그린다.
    }
}
