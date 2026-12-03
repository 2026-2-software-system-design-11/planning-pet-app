package planningpet.shop.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.shop.model.ItemId.BONE;
import static planningpet.shop.model.ItemId.CUSHION;
import static planningpet.shop.model.ItemId.RUG;
import static planningpet.shop.model.ItemId.SOFA;
import static planningpet.shop.model.ItemId.YARN_BALL;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Rewards;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 06 20번과 docs/porting/shop.md 2절의 E-SHOP 경계. */
class ShopTest {
    private final AppData data = new AppData(Clock.systemDefaultZone());
    private final Shop shop = new Shop(data);

    /** find 결과의 이름. */
    private List<String> find(String category, String query, boolean ownedOnly) {
        return shop.find(category, query, ownedOnly).stream().map(i -> i.id().label()).toList();
    }

    /** points로 시작해 item을 산 결과, 그 뒤의 포인트, 보유, 놓임. */
    private String buy(int points, ItemId item) {
        data.setPoints(points);
        BuyResult r = shop.buy(item);
        return r.outcome() + " " + r.lack() + ", " + data.getPoints() + "P " + data.getOwnedItems() + " "
                + data.getPlacedItems();
    }

    @Test
    void T_SHOP_1_buyPlacesItem() {
        assertEquals("BOUGHT 0, 70P [CUSHION] [CUSHION]", buy(120, CUSHION));
    }

    @Test
    void T_SHOP_2_notEnough() {
        assertEquals("NOT_ENOUGH 10, 40P [] []", buy(40, CUSHION));
    }

    @Test
    void T_SHOP_3_negativePoints() {
        assertEquals("NOT_ENOUGH 70, -20P [] []", buy(-20, CUSHION));
    }

    @Test
    void T_SHOP_4_alreadyOwned() {
        data.setOwnedItems(Set.of(CUSHION));
        data.setPlacedItems(Set.of(CUSHION));
        assertEquals("ALREADY_OWNED 0, 200P [CUSHION] [CUSHION]", buy(200, CUSHION));
    }

    @Test
    void T_SHOP_5_buyUndoRedoGivesNoPoints() {
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.CAT);
        LocalDate today = data.today();
        for (int i = 0; i < 5; i++) {
            data.getBook().add(new TaskDraft(Kind.TASK, "할 일", Category.OTHER, today, null, null, 30, "", null, null,
                    false, null, today, false));
        }
        Rewards rewards = new Rewards(data);
        List<Task> tasks = data.getBook().getTasks();
        tasks.forEach(t -> rewards.complete(t, today));
        BuyResult r = shop.buy(CUSHION);
        tasks.forEach(t -> rewards.uncomplete(t, today));
        tasks.forEach(t -> rewards.complete(t, today));
        assertEquals("BOUGHT 0P [CUSHION]", r.outcome() + " " + data.getPoints() + "P " + data.getOwnedItems());
    }

    @Test
    void T_SHOP_11_sellGivesPriceBack() {
        data.setOwnedItems(Set.of(CUSHION));
        data.setPlacedItems(Set.of(CUSHION));
        data.setPoints(100);
        assertEquals("50, 150P [] []", shop.sell(CUSHION) + ", " + data.getPoints() + "P " + data.getOwnedItems() + " "
                + data.getPlacedItems());
    }

    @Test
    void T_SHOP_12_cannotSellWhatIsNotOwned() {
        data.setPoints(150);
        assertEquals("-1, 150P", shop.sell(SOFA) + ", " + data.getPoints() + "P");
    }

    /** 구매 확인 창을 띄운 뒤 다른 앱이 other를 했을 때의 글. 처음에 포인트 points이고 화분을 가졌다. */
    private static String spent(int points, Consumer<Other> other) {
        Other o = new Other(new AppData(Clock.systemDefaultZone()));
        o.data.setOwnedItems(Set.of(ItemId.PLANT));
        o.data.setPoints(points);
        AppData opened = o.data.copy();
        other.accept(o);
        return Shop.spentText(opened, o.data);
    }

    private record Other(AppData data) {
        void buy(ItemId... items) {
            List.of(items).forEach(new Shop(data)::buy);
        }
    }

    /** 산 차례로 적고 조사는 이름의 받침을 따른다(S260, S454). */
    @Test
    void T_SHOP_13_spentByBuying() {
        assertEquals(List.of("러그를 사서 지금 20P", "털실 공을 사서 지금 10P", "쿠션과 뼈다귀를 사서 지금 60P", "뼈다귀와 쿠션을 사서 지금 60P"),
                List.of(spent(120, o -> o.buy(RUG)), spent(50, o -> o.buy(YARN_BALL)), spent(150, o -> o.buy(CUSHION, BONE)),
                        spent(150, o -> o.buy(BONE, CUSHION))).stream().map(s -> s.replaceAll("^다른 창에서 |예요$", "")).toList());
    }

    /** 까닭이 여럿이면 포인트가 바뀌었다고만 한다(S260). 셋을 산 때와 사고 되판 때도 같다. */
    @Test
    void T_SHOP_14_spentByMany() {
        assertEquals(List.of("다른 창에서 포인트가 바뀌어 지금 140P예요", "다른 창에서 포인트가 바뀌어 지금 300P예요"),
                List.of(spent(320, o -> o.buy(RUG, BONE, YARN_BALL)), spent(320, o -> {
                    o.buy(RUG);
                    new Shop(o.data).sell(ItemId.PLANT);
                })));
    }

    /** 줄지 않았으면 글이 없다. */
    @Test
    void T_SHOP_15_notSpent() {
        assertEquals(Arrays.asList(null, null), Arrays.asList(spent(120, o -> { }), spent(120, o -> new Shop(o.data).sell(ItemId.PLANT))));
    }

    @Test
    void T_SHOP_7_thirteenItemsSum2210() {
        List<Item> all = shop.find("전체", "", false);
        assertEquals("13 2210", all.size() + " " + all.stream().mapToInt(Item::price).sum());
    }

    @Test
    void T_SHOP_8_satisfaction() {
        assertEquals(List.of(0, 14, 100), List.of(shop.satisfaction(Set.of()), shop.satisfaction(Set.of(SOFA)),
                shop.satisfaction(EnumSet.allOf(ItemId.class))));
    }

    @Test
    void T_SHOP_9_categoryAndQuery() {
        assertEquals(List.of("털실 공", "뼈다귀"), find("장난감", "", false));
        assertEquals(List.of("걸이 화분"), find("전체", "걸이", false));
    }

    @Test
    void T_SHOP_10_ownedOnly() {
        data.setOwnedItems(Set.of(CUSHION));
        assertEquals(List.of("쿠션"), find("전체", "", true));
    }

    @Test
    void E_SHOP_2_pointsEqualPrice() {
        assertEquals("BOUGHT 0, 0P [CUSHION] [CUSHION]", buy(50, CUSHION));
    }

    @Test
    void E_SHOP_3_oneShort() {
        assertEquals("NOT_ENOUGH 1, 49P [] []", buy(49, CUSHION));
    }

    @Test
    void E_SHOP_4_ownedButPutAwayStaysAway() {
        data.setOwnedItems(Set.of(CUSHION));
        assertEquals("ALREADY_OWNED 0, 0P [CUSHION] []", buy(0, CUSHION));
    }

    @Test
    void E_SHOP_5_sellPutAwayItemWithNegativePoints() {
        data.setOwnedItems(Set.of(CUSHION));
        data.setPoints(-20);
        assertEquals("50, 30P []", shop.sell(CUSHION) + ", " + data.getPoints() + "P " + data.getOwnedItems());
    }

    @Test
    void E_SHOP_6_satisfactionRounds() {
        assertEquals("2 2", shop.satisfaction(Set.of(YARN_BALL)) + " " + shop.satisfaction(Set.of(CUSHION)));
    }

    @Test
    void E_SHOP_7_allButYarnBall() {
        assertEquals(98, shop.satisfaction(EnumSet.complementOf(EnumSet.of(YARN_BALL))));
    }

    @Test
    void E_SHOP_8_oneCategoryInPriceOrder() {
        assertEquals(List.of("책장", "책상", "소파", "캣타워", "우드 침대"), find("가구", "", false));
    }

    @Test
    void E_SHOP_9_queryIsStripped() {
        assertEquals(List.of("걸이 화분"), find("전체", "  걸이 ", false));
        assertEquals(13, find("전체", "   ", false).size());
    }

    @Test
    void E_SHOP_10_partOfName() {
        assertEquals(List.of("화분", "걸이 화분"), find("전체", "화분", false));
    }

    @Test
    void E_SHOP_11_nothingMatches() {
        assertEquals(List.of(), find("전체", "없는", false));
        assertEquals(List.of(), find("전체", "", true));
        data.setOwnedItems(Set.of(CUSHION, RUG));
        assertEquals(List.of("러그"), find("장식", "", true));
    }
}
