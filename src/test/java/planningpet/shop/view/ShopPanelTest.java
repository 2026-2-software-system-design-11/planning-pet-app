package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;

/** 나의 방 상점 칸 가운데의 카드 줄. 번호는 docs/porting/room.md S7e 2절. 고양이 나비만 있고 포인트와 아이템은 없다. */
@ExtendWith(ThemeOn.class)
class ShopPanelTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private ShopPanel shop;

    @BeforeEach
    void make() {
        shop = new ShopPanel(data);
    }

    /** 카드 줄을 폭 w로 두고 창 없이 배치한다. */
    private void width(int w) {
        shop.cards.setSize(w, 150);
        shop.cards.doLayout();
    }

    /** 카드 줄 카드의 글. */
    private String shown() {
        List<String> out = new ArrayList<>();
        for (Component c : shop.cards.getComponents()) {
            if (c instanceof ShopCard k) {
                out.add(k.getText());
            }
        }
        return String.join(", ", out);
    }

    /** 고른 카드의 글. */
    private String picked() {
        List<String> out = new ArrayList<>();
        for (Component c : shop.cards.getComponents()) {
            if (c instanceof ShopCard k && k.isSelected()) {
                out.add(k.getText());
            }
        }
        return String.join(", ", out);
    }

    @Test
    void E_SHOP_16_frameAndCardsPerRow() {
        assertEquals(new Insets(10, 12, 12, 12), shop.getInsets());
        assertEquals(Theme.GAP, ((BorderLayout) shop.getLayout()).getHgap());
        shop.refresh();
        assertEquals(6, shop.cards.getComponentCount());
        List<Integer> per = new ArrayList<>();
        for (int w : new int[] {340, 700, 100}) {
            width(w);
            per.add(shop.cards.getComponentCount());
        }
        assertEquals(List.of(3, 6, 2), per);
        width(340);
        assertEquals("털실 공 40P, 뼈다귀 40P, 쿠션 50P", shown());
    }

    @Test
    void E_SHOP_17_arrowsPageByRow() {
        width(340);
        assertFalse(shop.prev.isEnabled());
        assertTrue(shop.next.isEnabled());
        for (int i = 0; i < 4; i++) {
            shop.next.doClick();
        }
        assertEquals("우드 침대 400P", shown());
        assertFalse(shop.next.isEnabled());
        assertTrue(shop.prev.isEnabled());
        shop.prev.doClick();
        assertEquals("책상 250P, 소파 300P, 캣타워 350P", shown());
        assertEquals("앞 아이템", shop.prev.getToolTipText());
        assertEquals("다음 아이템", shop.next.getToolTipText());
        assertEquals(new Dimension(30, 30), shop.next.getPreferredSize());
    }

    @Test
    void E_SHOP_20_lastRowKeepsCardWidth() {
        width(340);
        int full = shop.cards.getComponent(0).getWidth();
        for (int i = 0; i < 4; i++) {
            shop.next.doClick();
        }
        shop.cards.doLayout();
        assertEquals(3, shop.cards.getComponentCount());
        assertEquals(3, ((GridLayout) shop.cards.getLayout()).getColumns());
        assertSame(JPanel.class, shop.cards.getComponent(1).getClass());
        assertSame(JPanel.class, shop.cards.getComponent(2).getClass());
        assertEquals(106, full);
        assertEquals(full, shop.cards.getComponent(0).getWidth());
    }

    @Test
    void E_SHOP_21_pressSelectsAndPressAgainClears() {
        width(340);
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        assertEquals("쿠션 50P", picked());
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        assertEquals("", picked());
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        data.setPoints(120);
        new ShopController(data, new AppController(data, new MemoryStore(), e -> { })).buy(ItemId.CUSHION);
        assertEquals("털실 공 40P, 뼈다귀 40P, 쿠션 보유 중 ✓", shown());
        assertEquals("쿠션 보유 중 ✓", picked());
    }
}
