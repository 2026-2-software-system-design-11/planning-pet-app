package planningpet.shop.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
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

    /** points 포인트와 보유하고 놓인 쿠션. */
    private void cushion(int points) {
        data.setPoints(points);
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        data.setPlacedItems(Set.of(ItemId.CUSHION));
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
    void T_SHOP_6_toggleTwice() {
        cushion(0);
        shop.toggle(ItemId.CUSHION);
        assertEquals(Set.of(), data.getPlacedItems());
        shop.toggle(ItemId.CUSHION);
        assertEquals(Set.of(ItemId.CUSHION), data.getPlacedItems());
        assertEquals(2, store.saves);
        assertEquals(2, heard);
    }

    @Test
    void T_SHOP_11_sell() {
        cushion(100);
        assertEquals(new Change<>(false, 50), shop.sell(ItemId.CUSHION));
        assertEquals(150, data.getPoints());
        assertEquals(Set.of(), data.getOwnedItems());
        assertEquals(Set.of(), data.getPlacedItems());
        assertEquals(1, store.saves);
    }

    @Test
    void T_SAVE_2_buySaveFails() {
        store.failing = true;
        data.setPoints(120);
        assertEquals(new BuyResult(BuyResult.Outcome.NOT_SAVED, 0), shop.buy(ItemId.CUSHION));
        assertEquals(120, data.getPoints());
        assertEquals(Set.of(), data.getOwnedItems());
        assertEquals(Set.of(), data.getPlacedItems());
        assertEquals(List.of("아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(1, heard);
    }

    @Test
    void E_SHOPC_1_thanksInRoomOnly() {
        data.setPoints(120);
        String main = app.getBubble().getLine();
        shop.buy(ItemId.CUSHION);
        assertEquals("쿠션 고마워!", app.getBubble().getRoomLine());
        assertEquals(main, app.getBubble().getLine());
    }

    @Test
    void E_SHOPC_2_notEnoughAndOwned() {
        data.setPoints(40);
        assertEquals(new BuyResult(BuyResult.Outcome.NOT_ENOUGH, 10), shop.buy(ItemId.CUSHION));
        assertEquals(40, data.getPoints());
        assertNull(app.getBubble().getRoomLine());
        cushion(200);
        assertEquals(new BuyResult(BuyResult.Outcome.ALREADY_OWNED, 0), shop.buy(ItemId.CUSHION));
        assertEquals(200, data.getPoints());
        assertNull(app.getBubble().getRoomLine());
        assertEquals(2, store.saves);
        assertEquals(2, heard);
    }

    @Test
    void E_SHOPC_3_failedBuyKeepsHeart() {
        store.failing = true;
        data.setPoints(120);
        shop.buy(ItemId.CUSHION);
        assertNull(app.getBubble().getRoomLine());
    }

    @Test
    void E_SHOPC_4_toggleSaveFails() {
        cushion(0);
        store.failing = true;
        shop.toggle(ItemId.CUSHION);
        assertEquals(Set.of(ItemId.CUSHION), data.getPlacedItems());
        assertEquals(List.of("아이템 놓기와 치우기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void E_SHOPC_5_toggleNotOwned() {
        assertThrows(IllegalStateException.class, () -> shop.toggle(ItemId.CUSHION));
        assertEquals(Set.of(), data.getPlacedItems());
        assertEquals(0, store.saves);
        assertEquals(1, heard);
        assertEquals(List.of(), errors);
    }

    @Test
    void E_SHOPC_6_sellNotOwned() {
        cushion(100);
        assertEquals(Change.none(), shop.sell(ItemId.SOFA));
        assertEquals(100, data.getPoints());
        assertEquals(Set.of(ItemId.CUSHION), data.getOwnedItems());
        assertEquals(1, store.saves);
    }

    @Test
    void E_SHOPC_7_sellSaveFails() {
        cushion(100);
        store.failing = true;
        assertEquals(new Change<>(true, null), shop.sell(ItemId.CUSHION));
        assertEquals(100, data.getPoints());
        assertEquals(Set.of(ItemId.CUSHION), data.getOwnedItems());
        assertEquals(Set.of(ItemId.CUSHION), data.getPlacedItems());
        assertEquals(List.of("되팔기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void E_SHOPC_8_nextChangeClearsRoomLine() {
        data.setPoints(120);
        shop.buy(ItemId.CUSHION);
        shop.toggle(ItemId.CUSHION);
        assertNull(app.getBubble().getRoomLine());
        assertEquals(Set.of(), data.getPlacedItems());
    }
}
