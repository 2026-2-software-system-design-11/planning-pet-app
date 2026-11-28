package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;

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
}
