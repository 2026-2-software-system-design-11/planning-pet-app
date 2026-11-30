package planningpet.common.view;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** 2030 모던 워크스페이스용 슬림 라운드 스크롤바. 구식 메탈 파란 막대와 화살표 단추를 없앤다. */
public final class SlimScrollBarUI extends BasicScrollBarUI {
    public static ComponentUI createUI(JComponent c) {
        return new SlimScrollBarUI();
    }

    @Override
    protected void configureScrollBarColors() {
        thumbColor = Theme.CARD_LINE;
        trackColor = Theme.CARD_TOP;
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        scrollbar.setOpaque(false);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return scrollbar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(10, 48) : new Dimension(48, 10);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return emptyButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return emptyButton();
    }

    private static JButton emptyButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        b.setOpaque(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        return b;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        // 투명 트랙: 카드 배경이 깔끔하게 비친다.
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent c, Rectangle r) {
        if (r.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(isThumbRollover() || isDragging ? Theme.INK_SUB : Theme.CARD_LINE);
        if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
            int w = Math.max(4, r.width - 4);
            g.fillRoundRect(r.x + (r.width - w) / 2, r.y + 2, w, Math.max(12, r.height - 4), w, w);
        } else {
            int h = Math.max(4, r.height - 4);
            g.fillRoundRect(r.x + 2, r.y + (r.height - h) / 2, Math.max(12, r.width - 4), h, h, h);
        }
        g.dispose();
    }
}
