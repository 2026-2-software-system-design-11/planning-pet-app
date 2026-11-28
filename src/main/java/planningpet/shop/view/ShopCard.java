package planningpet.shop.view;

import java.awt.Cursor;
import java.awt.Dimension;
import javax.swing.JToggleButton;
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
}
