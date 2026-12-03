package planningpet.shop.controller;

import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Room;
import planningpet.pet.model.Situation;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;
import planningpet.shop.model.ShopEvents;

/**
 * 상점 controller(06 20번, 07). 미리보기 칸의 구매하기, 방에 놓기와 방에서 치우기, 되팔기를 받아 22번 change로 감싼다
 * (docs/porting/room.md S7a).
 */
public final class ShopController {
    /** 저장 실패 창의 이름. buy는 UC-15 이름이다(docs/porting/pet-controller.md의 꼴). */
    static final String BUY = "아이템 사기";
    /** toggle과 sell은 둘 다 UC-16이라 함수마다 나눈다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정(README.md 나의 방 절 O1). */
    static final String TOGGLE = "아이템 놓기와 치우기";
    static final String SELL = "되팔기";

    private final AppController app;
    private final Shop shop;
    private final AppData data;
    private final Room room;
    private final PetTalk talk;

    public ShopController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.shop = new Shop(data);
        this.room = new Room(data);
        this.talk = new PetTalk(data);
    }

    /** 떠 있는 구매 확인 창이 다른 실행의 저장을 읽는다(06 20번, D-157). 잠겨 있으면 다음에 읽는다. */
    public void latest() {
        app.peek();
    }

    /**
     * UC-15. 사면 BOUGHT를 나의 방 말풍선에만 한 번 말한다(07 seq-uc15, D-56). 말을 change 안에서 하므로 저장에 실패하면 말도
     * 되돌린다. 모자라거나 이미 가졌어도 change를 거쳐 저장하고 알린다(프로토타입과 같다).
     * 저장에 실패해 되돌렸으면 NOT_SAVED다.
     */
    public BuyResult buy(ItemId item) {
        Change<BuyResult> made = app.make(BUY, () -> {
            BuyResult result = shop.buy(item);
            if (result.outcome() == BuyResult.Outcome.BOUGHT) {
                app.sayInRoom(talk.say(Situation.BOUGHT, item));
                app.spoke(PetEvents.Spoken.BOUGHT, PetEvents.Balloon.ROOM);
            }
            return result;
        }, result -> {
            if (result.outcome() == BuyResult.Outcome.BOUGHT) {
                data.usage().record(() -> ShopEvents.bought(data, item));
            }
        });
        return made.failed() ? new BuyResult(BuyResult.Outcome.NOT_SAVED, 0) : made.value();
    }

    /** UC-16 3a(D-85). 결과는 돌려준 포인트다. 다른 실행이 먼저 되팔아 가지지 않았으면 바뀐 것이 없다(06 22번). */
    public Change<Integer> sell(ItemId item) {
        return app.make(SELL, () -> {
            int got = shop.sell(item);
            return got < 0 ? null : got;
        }, got -> data.usage().record(() -> ShopEvents.sold(data, item, got)));
    }

    /**
     * UC-16. 사지 않은 아이템이면 Room.toggle의 IllegalStateException을 change가 되돌린 뒤 다시 던진다(E-ROOM-1). 누를 때
     * 화면에 보이던 쪽(놓기 또는 치우기)으로 맞춘다. 다른 실행이 되판 아이템이거나 이미 그쪽이면 바꾸지 않는다(06 22번). 결과는 놓았으면 참, 치웠으면
     * 거짓이다.
     */
    public Change<Boolean> toggle(ItemId item) {
        boolean owned = data.getOwnedItems().contains(item);
        boolean placed = data.getPlacedItems().contains(item);
        return app.make(TOGGLE, () -> {
            boolean sold = owned && !data.getOwnedItems().contains(item);
            if (sold || data.getPlacedItems().contains(item) != placed) {
                return null;
            }
            room.toggle(item);
            return !placed;
        }, on -> data.usage().record(() -> ShopEvents.placed(data, item, on)));
    }
}
