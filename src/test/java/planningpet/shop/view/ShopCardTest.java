package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Cursor;
import java.awt.Dimension;
import org.junit.jupiter.api.Test;
import planningpet.shop.model.Item;
import planningpet.shop.model.ItemId;

/** 나의 방 상점 칸의 아이템 카드. 번호는 docs/porting/room.md S7b 2절. 그림을 프로토타입과 견주지 않고 글과 칠한 색을 본다. */
class ShopCardTest {
    private static final Item BOOKSHELF = new Item(ItemId.BOOKSHELF, 200, "가구");
    private static final Item CUSHION = new Item(ItemId.CUSHION, 50, "기타");

    @Test
    void eScard1SizeAndText() {
        ShopCard shelf = new ShopCard(BOOKSHELF, false, false);
        assertEquals(new Dimension(104, 150), shelf.getPreferredSize());
        assertSame(BOOKSHELF, shelf.getItem());
        assertEquals("책장 200P", shelf.getText());
        assertEquals("쿠션 보유 중", new ShopCard(CUSHION, true, false).getText());
        assertEquals("쿠션 보유 중 ✓", new ShopCard(CUSHION, true, true).getText());
        assertEquals("쿠션 50P", new ShopCard(CUSHION, false, true).getText());
    }

    @Test
    void eScard2Tooltips() {
        assertEquals("누르면 미리보기에서 볼 수 있어요", new ShopCard(BOOKSHELF, false, false).getToolTipText());
        assertEquals("가지고 있어요. 방에 놓지 않았어요", new ShopCard(CUSHION, true, false).getToolTipText());
        assertEquals("방에 놓여 있어요", new ShopCard(CUSHION, true, true).getToolTipText());
    }

    @Test
    void eScard6Properties() {
        ShopCard card = new ShopCard(BOOKSHELF, false, false);
        assertFalse(card.isOpaque());
        assertFalse(card.isContentAreaFilled());
        assertFalse(card.isBorderPainted());
        assertFalse(card.isFocusPainted());
        assertTrue(card.isRolloverEnabled());
        assertEquals(Cursor.HAND_CURSOR, card.getCursor().getType());
    }
}
