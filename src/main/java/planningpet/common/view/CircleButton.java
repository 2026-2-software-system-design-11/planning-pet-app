package planningpet.common.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;

/** 아이콘 버튼(디자인 시스템 5절). 아이콘만 있으므로 툴팁과 접근 이름을 단다. */
public final class CircleButton extends JButton {
    private final Icons.Kind kind;
    private final boolean plain;

    /** size는 알맞은 크기다. 그릴 때는 칸의 짧은 변에서 잰다. plain이면 바탕 없이 아이콘만 그린다. */
    public CircleButton(Icons.Kind kind, int size, String tip, boolean plain) {
        this.kind = kind;
        this.plain = plain;
        setPreferredSize(new Dimension(size, size));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setToolTipText(tip);
        getAccessibleContext().setAccessibleName(tip);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Press.watch(this);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int d = Math.min(getWidth(), getHeight()) - 4;
        int x = (getWidth() - d) / 2;
        int y = (getHeight() - d) / 2 - 1;
        int arc = Math.min(d, 10);
        boolean over = getModel().isRollover() && isEnabled();
        Press press = Press.of(this);
        press.apply(g);
        if (!plain) {
            Card.shadow(g, x, y, d, d, arc);
            g.setColor(press.mix(over ? Theme.MINT_PALE : Theme.CARD_TOP, Theme.MINT_SOFT));
            g.fillRoundRect(x, y, d, d, arc, arc);
            g.setColor(press.mix(over ? Theme.MINT_LINE : Theme.CARD_EDGE, Theme.MINT_LINE));
            g.drawRoundRect(x, y, d, d, arc, arc);
        } else if (over || press.value() > 0) {
            // 올림 없이 눌리면(키보드) 원이 p만큼 짙어지며 나타난다.
            Color clear = new Color(Theme.MINT_SOFT.getRGB() & 0xFFFFFF, true);
            g.setColor(press.mix(over ? Theme.MINT_PALE : clear, Theme.MINT_SOFT));
            g.fillRoundRect(x, y, d, d, arc, arc);
        }
        if (isFocusOwner() && isEnabled()) {
            g.setColor(Theme.FOCUS_RING);
            g.drawRoundRect(x + 1, y + 1, d - 2, d - 2, Math.max(4, arc - 2), Math.max(4, arc - 2));
        }
        int s = d * 11 / 20;
        Icons.draw(g, kind, x + (d - s) / 2, y + (d - s) / 2, s, isEnabled() ? Theme.ICON : Theme.INK_DIM);
        g.dispose();
    }
}
