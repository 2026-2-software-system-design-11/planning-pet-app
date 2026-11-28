package planningpet.shop.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.ItemId;

/** 06 20번, 22번의 controller 몫과 docs/porting/room.md S7a 2절의 경계. 지금은 11-16 10:00이고 고양이 나비만 있다. */
class ShopControllerTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final AppController app = new AppController(data, store, errors::add);
    private final ShopController shop = new ShopController(data, app);
    private int heard;

    ShopControllerTest() {
        data.onChange(() -> heard++);
    }

    @Test
    void T_SHOP_1_buySavesOnce() {
        data.setPoints(120);
        assertEquals(BuyResult.Outcome.BOUGHT, shop.buy(ItemId.CUSHION).outcome());
        assertEquals(70, data.getPoints());
        assertEquals(Set.of(ItemId.CUSHION), data.getOwnedItems());
        assertEquals(Set.of(ItemId.CUSHION), data.getPlacedItems());
        assertEquals(1, store.saves);
        assertEquals(1, heard);
    }

    @Test
    void T_SAVE_2_buySaveFails() {
        store.failing = true;
        data.setPoints(120);
        shop.buy(ItemId.CUSHION);
        assertEquals(120, data.getPoints());
        assertEquals(Set.of(), data.getOwnedItems());
        assertEquals(Set.of(), data.getPlacedItems());
        assertEquals(List.of("아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(1, heard);
    }
}
