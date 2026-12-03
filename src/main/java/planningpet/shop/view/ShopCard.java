package planningpet.shop.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import javax.swing.JToggleButton;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.shop.model.Item;

/**
 * 나의 방 상점 칸의 아이템 카드(D-53, 디자인 시스템 5절, 10절). 그림, 이름, 아래에 가격(동전과 "{가격}P") 또는 체크가 붙은 민트 알약
 * "보유 중". 고르면 연민트 바탕, 민트 테두리, 오른쪽 위 체크 배지가 붙는다. 글(getText)은 "책장 200P"나 "쿠션 보유 중"처럼
 * 한 줄이고 놓였으면 뒤에 " ✓"가 붙는다.
 */
public final class ShopCard extends JToggleButton {
    static final int W = 104;
    static final int H = 150;
    /**
     * 마우스를 올린 고르지 않은 카드의 테두리(디자인 시스템 1절 MINT_LINE 줄). 프로토타입과 일부러 다름(프로토타입은 CARD_EDGE 그대로).
     * 05, 06이 정하지 않음, 페르소나 투표 전 잠정(README.md 나의 방 절 O7).
     */
    static final Color HOVER_EDGE = Theme.MINT_LINE;
    private final Item item;
    private final boolean owned;

    public ShopCard(Item item, boolean owned, boolean placed) {
        super(item.id().label() + " " + (owned ? "보유 중" + (placed ? " ✓" : "") : item.price() + "P"));
        this.item = item;
        this.owned = owned;
        setPreferredSize(new Dimension(W, H));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setToolTipText(owned ? (placed ? "방에 놓여 있어요" : "가지고 있어요. 방에 놓지 않았어요") : "누르면 미리보기에서 볼 수 있어요");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Press.watch(this);
    }

    /** 이 카드의 아이템. */
    public Item getItem() {
        return item;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Press.of(this).apply(g); // 눌리는 동안 카드 전체가 준다(design-system.md 11절)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        int x = 2;
        int y = 8;
        int w = getWidth() - 5;
        int h = getHeight() - 12;
        int r = 16;
        boolean on = isSelected();
        Card.shadow(g, x, y, w, h, r);
        g.setColor(on ? Theme.MINT_PALE : getModel().isRollover() ? Theme.CARD_BOTTOM : Theme.CARD_TOP);
        g.fillRoundRect(x, y, w, h, r, r);
        g.setColor(on ? Theme.MINT : getModel().isRollover() ? HOVER_EDGE : Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(on ? 2.2f : 1f));
        g.drawRoundRect(x, y, w, h, r, r);
        picture(g, Images.item(item.id()), x, y, w, h);
        String name = item.id().label();
        g.setFont(Theme.bold(13));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.INK);
        g.drawString(name, x + (w - fm.stringWidth(name)) / 2, y + h - 36);
        int py = y + h - 26;
        if (owned) {
            // 상점 예시(2026-11-23)의 "보유 중" 배지처럼 글 앞에 체크를 붙여 색이 아니라 모양으로도 가진 것을 보인다.
            String t = "보유 중";
            g.setFont(Theme.bold(12));
            int tw = g.getFontMetrics().stringWidth(t) + 36;
            int px = x + (w - tw) / 2;
            g.setColor(Theme.MINT_SOFT);
            g.fillRoundRect(px, py, tw, 20, 20, 20);
            g.setColor(Theme.ICON);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Double tick = new Path2D.Double();
            tick.moveTo(px + 10, py + 10.5);
            tick.lineTo(px + 13, py + 13.5);
            tick.lineTo(px + 18.5, py + 7);
            g.draw(tick);
            g.drawString(t, px + 24, py + 15);
        } else {
            String t = item.price() + "P";
            g.setFont(Theme.heavy(14));
            int tw = g.getFontMetrics().stringWidth(t);
            int left = x + (w - tw - 20) / 2;
            Icons.draw(g, Icons.Kind.COIN, left, py + 2, 16, Theme.COIN);
            g.setColor(Theme.INK);
            g.drawString(t, left + 20, py + 16);
        }
        if (on) {
            int b = 22;
            int bx = x + w - b + 6;
            int by = y - 6;
            g.setColor(Theme.CARD_TOP);
            g.fillOval(bx - 2, by - 2, b + 4, b + 4);
            Icons.draw(g, Icons.Kind.CHECK, bx, by, b, Theme.MINT_DEEP);
        }
        g.dispose();
    }

    /** 카드 몸 (x, y, w, h)의 그림 칸에 그림을 맞춰 그린다. 그림이 없으면 칸 가운데에 반 크기의 상자 아이콘이다. */
    static void picture(Graphics2D g, BufferedImage im, int x, int y, int w, int h) {
        int pic = Math.min(w - 24, h - 66);
        if (im != null) {
            Images.fit(g, im, x + (w - pic) / 2, y + 10, pic, pic);
        } else {
            Icons.draw(g, Icons.Kind.BOX, x + (w - pic / 2) / 2, y + 10 + pic / 4, pic / 2, Theme.ICON);
        }
    }
}
