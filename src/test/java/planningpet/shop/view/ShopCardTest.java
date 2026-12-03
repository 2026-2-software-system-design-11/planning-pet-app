package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.shop.model.Item;
import planningpet.shop.model.ItemId;

/** 나의 방 상점 칸의 아이템 카드. 번호는 docs/porting/room.md S7b 2절. 그림을 프로토타입과 견주지 않고 글과 칠한 색을 본다. */
class ShopCardTest {
    private static final Item BOOKSHELF = new Item(ItemId.BOOKSHELF, 200, "가구");
    private static final Item CUSHION = new Item(ItemId.CUSHION, 50, "기타");

    /** 120x160 투명 그림에 카드 몸 (2, 8, w, 138)의 그림 칸을 그린 뒤 칠한 픽셀의 상자(왼쪽, 위, 오른쪽, 아래). only가 있으면 다 칠한 픽셀(알파 255)이 모두 그 색이다. */
    private static String picture(BufferedImage im, int w, Color only) {
        BufferedImage out = new BufferedImage(120, 160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        ShopCard.picture(g, im, 2, 8, w, 138);
        g.dispose();
        int[] box = {120, 160, -1, -1};
        for (int y = 0; y < 160; y++) {
            for (int x = 0; x < 120; x++) {
                if (out.getRGB(x, y) >>> 24 != 0) {
                    box = new int[] {Math.min(box[0], x), Math.min(box[1], y), Math.max(box[2], x), Math.max(box[3], y)};
                    assertTrue(only == null || out.getRGB(x, y) >>> 24 != 255 || out.getRGB(x, y) == only.getRGB(), x + ", " + y);
                }
            }
        }
        return box[0] + " " + box[1] + " " + box[2] + " " + box[3];
    }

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

    /** 고름과 마우스 올림을 정한 책장 카드를 104x150으로 그린다. */
    private static BufferedImage card(boolean selected, boolean rollover) {
        ShopCard card = new ShopCard(BOOKSHELF, false, false);
        card.setSelected(selected);
        card.getModel().setRollover(rollover);
        return Snap.paint(card, 104, 150);
    }

    /** 고르면 바탕 MINT_PALE, 테두리 MINT 2.2(왼쪽 끝에서 두 열), 오른쪽 위 흰 원 안에 MINT_DEEP 체크 배지다. */
    @Test
    void eScard3Selected() {
        BufferedImage on = card(true, false);
        BufferedImage off = card(false, false);
        assertEquals(Theme.MINT_PALE.getRGB(), on.getRGB(6, 100));
        assertEquals(Theme.MINT.getRGB(), on.getRGB(2, 60));
        assertTrue(on.getRGB(3, 60) != Theme.MINT_PALE.getRGB(), "굵은 테두리");
        assertEquals(Theme.MINT_DEEP.getRGB(), on.getRGB(88, 13), "배지");
        assertEquals(Theme.CARD_TOP.getRGB(), on.getRGB(84, 13), "배지 흰 테");
        assertEquals(Theme.CARD_TOP.getRGB(), off.getRGB(6, 100));
        assertEquals(Theme.CARD_EDGE.getRGB(), off.getRGB(2, 60));
        assertEquals(Theme.CARD_TOP.getRGB(), off.getRGB(3, 60));
        assertTrue(off.getRGB(88, 13) != Theme.MINT_DEEP.getRGB(), "배지 없음");
    }

    /** 마우스를 올리면 고르지 않은 카드는 바탕이 CARD_BOTTOM, 테두리가 MINT_LINE(잠정, O7)이다. 고른 카드는 MINT_PALE 그대로다. */
    @Test
    void eScard4Rollover() {
        BufferedImage hover = card(false, true);
        assertEquals(Theme.CARD_BOTTOM.getRGB(), hover.getRGB(6, 100));
        assertEquals(Theme.MINT_LINE.getRGB(), hover.getRGB(2, 60));
        assertEquals(Theme.MINT_PALE.getRGB(), card(true, true).getRGB(6, 100));
    }

    /**
     * 가격 줄의 위 끝은 120이다. 가격은 16 동전과 아주 굵은 14 글을 함께 가운데에 두고, 보유 중은 굵은 12 글 폭 + 36의 MINT_SOFT 알약에
     * ICON 선 체크다.
     */
    @Test
    void eScard5PriceAndOwned() {
        ShopCard shelf = new ShopCard(BOOKSHELF, false, false);
        int left = 2 + (99 - shelf.getFontMetrics(Theme.heavy(14)).stringWidth("200P") - 20) / 2;
        BufferedImage price = Snap.paint(shelf, 104, 150);
        assertEquals(Theme.COIN.getRGB(), price.getRGB(left + 8, 134), "동전 아래쪽");
        ShopCard cushion = new ShopCard(CUSHION, true, false);
        int tw = cushion.getFontMetrics(Theme.bold(12)).stringWidth("보유 중") + 36;
        int px = 2 + (99 - tw) / 2;
        BufferedImage owned = Snap.paint(cushion, 104, 150);
        assertEquals(Theme.MINT_SOFT.getRGB(), owned.getRGB(px + tw - 6, 130), "알약 오른쪽 끝");
        assertTrue(owned.getRGB(px + 13, 133) != Theme.MINT_SOFT.getRGB(), "체크");
        assertTrue(Snap.paint(new ShopCard(CUSHION, false, false), 104, 150).getRGB(px + tw - 6, 130) != Theme.MINT_SOFT.getRGB());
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

    /** 그림 칸은 폭 - 24와 높이 - 66 가운데 작은 쪽이고 가로 가운데, 몸 위에서 10이다. 그림이 없으면 반 크기의 상자 아이콘이다. */
    @Test
    void eScard7Picture() {
        BufferedImage tall = new BufferedImage(10, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tall.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 10, 20);
        g.dispose();
        assertEquals("33 18 68 89", picture(tall, 99, null));
        assertEquals("81 18 116 89", picture(tall, 195, null));
        assertEquals("27 18 51 68", picture(tall, 75, null));
        String box = picture(null, 99, Theme.ICON);
        String[] edges = box.split(" ");
        assertTrue(Integer.parseInt(edges[0]) >= 33 && Integer.parseInt(edges[1]) >= 36, box);
        assertTrue(Integer.parseInt(edges[2]) <= 68 && Integer.parseInt(edges[3]) <= 71, box);
        assertTrue(Integer.parseInt(edges[0]) < Integer.parseInt(edges[2]), "칠한 픽셀이 없다");
        int card = Snap.paint(new ShopCard(BOOKSHELF, false, false), 104, 150).getRGB(51, 54);
        assertTrue(card != Theme.CARD_TOP.getRGB(), "책장 그림 가운데 " + Integer.toHexString(card));
    }

    /** design-system.md 11절: 누르는 동안 104x150 카드 전체가 0.973으로 준다. 고른 모습은 놓은 뒤 바로다. */
    @Test
    void pressShrinksWholeCard() {
        try (PressClock clock = new PressClock()) {
            ShopCard card = new ShopCard(BOOKSHELF, false, false);
            PressClock.hold(card);
            clock.at(80);
            assertEquals(0.973, Press.of(card).scale(ShopCard.W, ShopCard.H), 1e-3);
            int down = leftEdge(Snap.paint(card, ShopCard.W, ShopCard.H));
            assertFalse(card.isSelected());
            card.getModel().setPressed(false);
            assertTrue(card.isSelected());
            clock.at(240);
            assertTrue(down > leftEdge(Snap.paint(card, ShopCard.W, ShopCard.H)), "눌린 카드의 왼쪽 끝이 안쪽으로 들어온다");
        }
    }

    /** 가운데 줄에서 처음으로 꽉 찬(알파 255) 화소의 x. 카드가 실제로 줄어 그려지는지 숫자로 본다. */
    private static int leftEdge(BufferedImage im) {
        int x = 0;
        while (im.getRGB(x, im.getHeight() / 2) >>> 24 < 255) {
            x++;
        }
        return x;
    }
}
