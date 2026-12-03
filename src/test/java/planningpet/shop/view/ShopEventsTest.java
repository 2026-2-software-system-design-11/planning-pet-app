package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.usage.MemoryUsageLog;

/** 상점 칸의 사용 기록(docs/data/events-e.md). */
@ExtendWith(ThemeOn.class)
class ShopEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private ShopPanel shop;
    private MemoryUsageLog log;

    @BeforeEach
    void make() {
        data.setPoints(50);
        shop = new ShopPanel(data, new ShopController(data, new AppController(data, new MemoryStore(), e -> { })));
        log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    }

    private void press(ItemId id) {
        Arrays.stream(shop.cards.getComponents()).filter(c -> c instanceof ShopCard k && k.getItem().id() == id)
                .forEach(c -> ((ShopCard) c).doClick(0));
    }

    /** 멈춤 타이머가 울린 것으로 한다. */
    private void pause() {
        assertTrue(shop.searching.isRunning());
        shop.searching.stop();
        shop.searching.getActionListeners()[0].actionPerformed(null);
    }

    /** 바뀌면 하나이고 같은 것을 다시 누르면 없다. 화살표는 값이 없다. 앱이 다시 그리면 없다. */
    @Test
    void viewChanged() {
        shop.shopMode.doClick(0);
        shop.tabs[0].doClick(0);
        shop.next.doClick(0);
        shop.prev.doClick(0);
        shop.tabs[3].doClick(0);
        shop.tabs[3].doClick(0);
        shop.ownedMode.doClick(0);
        shop.ownedMode.doClick(0);
        shop.refresh();
        assertEquals(List.of(Map.of("action", "next", "cards", 6L), Map.of("action", "prev", "cards", 6L),
                Map.of("action", "category", "value", "toy", "cards", 2L),
                Map.of("action", "mode", "value", "owned", "cards", 0L)), log.all("shop_view_changed"));
    }

    /** 칠 때마다가 아니라 멈춘 뒤 하나다. 글은 없고 글자 수만 있다. 지운 칸은 남기지 않는다. */
    @Test
    void searched() {
        shop.search.setText("털");
        shop.search.setText("털실");
        assertEquals(List.of(), log.names());
        pause();
        shop.search.setText("  ");
        pause();
        assertEquals(List.of(Map.of("len", 2L, "result_count", 1L, "mode", "shop")), log.all("shop_searched"));
    }

    /** 스위치와 닫기 단추는 누름마다 하나이고, 고르기가 켠 것은 없다. */
    @Test
    void previewToggled() {
        shop.previewToggle.doClick(0);
        shop.previewToggle.doClick(0);
        shop.close.doClick(0);
        press(ItemId.BONE);
        assertEquals(List.of(Map.of("on", false), Map.of("on", true), Map.of("on", false)), log.all("preview_toggled"));
        assertTrue(shop.previewToggle.isSelected());
    }

    /** 멈추기 전에 고르면 검색이 먼저 남고 뒤에 또 남지 않는다. */
    @Test
    void searchedThenSelected() {
        shop.search.setText("털");
        press(ItemId.YARN_BALL);
        assertEquals(List.of("shop_searched", "item_selected"), log.names());
        assertFalse(shop.searching.isRunning());
        assertEquals("search", log.only("item_selected").get("found_by"));
    }

    /** 고르면 하나이고 다시 눌러 풀거나 취소하면 없다. 모자란 포인트는 가진 아이템이면 0이다. */
    @Test
    void selected() {
        data.setOwnedItems(Set.of(ItemId.SOFA));
        press(ItemId.BONE);
        press(ItemId.BONE);
        press(ItemId.PLANT);
        shop.cancel.doClick(0);
        shop.tabs[1].doClick(0);
        press(ItemId.SOFA);
        assertEquals(List.of(expect("bone", 40, 0, false, "all", "all"), expect("plant", 80, 30, false, "all", "all"),
                expect("sofa", 300, 0, true, "furniture", "category")), log.all("item_selected"));
    }

    private static Map<String, Object> expect(String item, long price, long lack, boolean owned, String category, String by) {
        return Map.of("item", item, "price", price, "points", 50L, "lack", lack, "owned", owned, "placed", false, "via_category",
                category, "mode", "shop", "found_by", by);
    }

    /** 구매 확인 창의 답마다 하나다. 창을 닫으면 closed이고, 산 답은 사기 앞에 남는다. 모자라면 물음이 없다. */
    @Test
    void buyAsked() {
        data.setPoints(5_000);
        shop.refresh();
        press(ItemId.BONE);
        for (int button : List.of(0, -1, 1)) {
            shop.ask = (title, pane) -> button;
            shop.action.doClick(0);
        }
        assertEquals(List.of(buy("cancel"), buy("closed"), buy("yes")), log.without("seconds", "prompt_answered"));
        assertTrue(data.getOwnedItems().contains(ItemId.BONE));
        shop.action.doClick(0); // 놓기는 묻지 않는다.
        assertEquals(3, log.all("prompt_answered").size());
    }

    private static Map<String, Object> buy(String answer) {
        return Map.of("prompt", "buy", "answer", answer, "item", "bone");
    }
}
