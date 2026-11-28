package planningpet.shop.view;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JToggleButton;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Theme;
import planningpet.shop.model.Item;

/**
 * 나의 방 상점 칸의 아이템 카드(D-53, 디자인 시스템 5절, 10절). 그림, 이름, 아래에 가격(동전과 "{가격}P") 또는 체크가 붙은 민트 알약
 * "보유 중". 글(getText)은 "책장 200P"나 "쿠션 보유 중"처럼 한 줄이고 놓였으면 뒤에 " ✓"가 붙는다.
 */
public final class ShopCard extends JToggleButton {
    static final int W = 104;
    static final int H = 150;
    private final Item item;

    public ShopCard(Item item, boolean owned, boolean placed) {
        super(item.id().label() + " " + (owned ? "보유 중" + (placed ? " ✓" : "") : item.price() + "P"));
        this.item = item;
        setPreferredSize(new Dimension(W, H));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setToolTipText(owned ? (placed ? "방에 놓여 있어요" : "가지고 있어요. 방에 놓지 않았어요") : "누르면 미리보기에서 볼 수 있어요");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** 이 카드의 아이템. */
    public Item getItem() {
        return item;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        int x = 2;
        int y = 8;
        int w = getWidth() - 5;
        int h = getHeight() - 12;
        int r = 16;
        Card.shadow(g, x, y, w, h, r);
        g.setColor(Theme.CARD_TOP);
        g.fillRoundRect(x, y, w, h, r, r);
        g.setColor(Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(1f));
        g.drawRoundRect(x, y, w, h, r, r);
        picture(g, Images.item(item.id()), x, y, w, h);
        String name = item.id().label();
        g.setFont(Theme.bold(13));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.INK);
        g.drawString(name, x + (w - fm.stringWidth(name)) / 2, y + h - 36);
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
