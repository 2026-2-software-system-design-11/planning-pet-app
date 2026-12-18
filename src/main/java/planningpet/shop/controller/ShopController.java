package planningpet.shop.controller;

import java.util.Map;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Room;
import planningpet.pet.model.Situation;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;
import planningpet.usage.controller.UsageLog;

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
     */
    public BuyResult buy(ItemId item) {
        BuyResult[] result = new BuyResult[1];
        boolean saved = app.change(BUY, () -> {
            result[0] = shop.buy(item);
            if (result[0].outcome() == BuyResult.Outcome.BOUGHT) {
                app.sayInRoom(talk.say(Situation.BOUGHT, item));
            }
        });
        // 사용 로그 2-5. 구매 확인 창의 구매하기를 골랐을 때의 결과다. 아이템 사기의 저장은 change가 앞서 남겼다.
        String outcome = !saved || result[0] == null ? "저장 실패" : switch (result[0].outcome()) {
            case BOUGHT -> "샀음";
            case NOT_ENOUGH -> "포인트 모자람";
            case ALREADY_OWNED -> "이미 가짐";
        };
        note("구매 확인 창의 답과 결과", UsageLog.target("아이템", item.name(), "답", "구매하기", "결과", outcome));
        return result[0]; // 저장에 실패해 되돌렸을 때 돌려줄 값은 S4 O1을 기다린다(docs/porting/room.md E-SHOPC-9)
    }

    /** 상점 칸 조작의 사용 로그(docs/research/usage-log.md 2-5). 저장하지 않는 조작이라 view가 부른다. */
    public void note(String name, Map<String, Object> target) {
        app.usage().log(UsageLog.SHOP, name, target);
    }

    /** UC-16 3a(D-85). 돌려준 포인트, 가지지 않았으면 -1이다. */
    public int sell(ItemId item) {
        int[] got = new int[1];
        app.change(SELL, () -> got[0] = shop.sell(item));
        return got[0]; // 저장에 실패해 되돌렸을 때 돌려줄 값은 S4 O1을 기다린다(docs/porting/room.md E-SHOPC-7)
    }

    /**
     * UC-16. 사지 않은 아이템이면 Room.toggle의 IllegalStateException을 change가 되돌린 뒤 다시 던진다(E-ROOM-1). 누를 때
     * 화면에 보이던 쪽(놓기 또는 치우기)으로 맞춘다. 다른 실행이 되판 아이템이거나 이미 그쪽이면 바꾸지 않는다(06 22번).
     */
    public void toggle(ItemId item) {
        boolean owned = data.getOwnedItems().contains(item);
        boolean placed = data.getPlacedItems().contains(item);
        app.change(TOGGLE, () -> {
            boolean sold = owned && !data.getOwnedItems().contains(item);
            if (!sold && data.getPlacedItems().contains(item) == placed) {
                room.toggle(item);
            }
        });
    }
}
