package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.MemoryStore;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.reward.controller.RewardController;
import planningpet.reward.model.Completed;
import planningpet.reward.model.Uncompleted;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Task;
import planningpet.settings.controller.SettingsController;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.ItemId;

/** 06 22번 "변경의 결과". 저장 실패, 저장했으나 최신 값에서 그대로, 바뀜을 부르는 쪽이 가른다. 한 파일을 읽은 두 실행 A와 B이고 화면은 없다. */
class SaveResultTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private Run a;
    private Run b;

    /** 데이터와 저장소 하나를 쓰는 controller들. */
    private static final class Run {
        final AppData data;
        final AppController app;
        final RewardController reward;
        final ShopController shop;
        final SettingsController settings;
        final PetController pets;

        Run(AppData data, DataStore store) {
            this.data = data;
            app = new AppController(data, store, e -> { });
            reward = new RewardController(data, app);
            shop = new ShopController(data, app);
            settings = new SettingsController(data, app, null);
            pets = new PetController(data, app);
        }

        Task task(String id) {
            return data.getBook().find(id);
        }
    }

    private Run read() {
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        return new Run(store.load().data(), store);
    }

    /** first를 저장하고 A와 B가 읽는다. */
    private void start(AppData first) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = read();
        b = read();
    }

    /** 저장이 늘 실패하는 실행. */
    private static Run failing(AppData data) {
        MemoryStore store = new MemoryStore();
        store.failing = true;
        return new Run(data, store);
    }

    private static AppData todos() {
        return Apps.data(NOW, task("가", d(16)).task(), task("나", d(16)).task());
    }

    private static AppData cushion(boolean placed) {
        AppData data = Apps.data(NOW);
        data.setPoints(100);
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        data.setPlacedItems(placed ? Set.of(ItemId.CUSHION) : Set.of());
        return data;
    }

    /** 고른 고양이와 강아지. 리본 목걸이가 열린 레벨이다. */
    private static AppData twoPets() {
        AppData data = Apps.data(NOW);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.pet(PetKind.CAT).setExp(1600);
        return data;
    }

    private static String how(Change<?> c) {
        return c.failed() ? "실패" : c.changed() ? "바뀜" : "그대로";
    }

    /** 다른 앱이 먼저 끝내거나 풀거나 출석했으면 저장은 되고 바뀐 것은 없다. 값은 바뀐 만큼이다. */
    @Test
    void T_SAVE_8_rewardTwoApps() throws IOException {
        start(todos());
        Change<Completed> done = a.reward.complete(a.task("가"));
        assertEquals(List.of("바뀜", 10, "그대로"),
                List.of(how(done), done.value().reward().points(), how(b.reward.complete(b.task("가")))));
        Change<Uncompleted> undone = a.reward.uncomplete(a.task("가"));
        assertEquals(new Uncompleted(10, 10, d(16), 1, 1), undone.value());
        assertEquals("그대로", how(b.reward.uncomplete(b.task("가"))));
        assertEquals(new Change<>(false, 20), a.reward.attend());
        assertEquals("그대로", how(b.reward.attend()));
    }

    /** 풀기 전의 포인트와 레벨은 다른 앱이 바꾼 최신 값에서 잰다. 지운 일은 그대로다. */
    @Test
    void T_SAVE_9_valuesFromLatest() throws IOException {
        AppData first = todos();
        first.pet(PetKind.CAT).setExp(40);
        start(first);
        a.reward.complete(a.task("가"));
        assertEquals(new Uncompleted(10, 10, d(16), 2, 1), b.reward.uncomplete(b.task("가")).value());
        a.reward.attend();
        Task gone = b.task("나");
        new TaskController(a.data, a.app).delete(a.task("나"), DeleteScope.ONLY_THIS);
        assertEquals(List.of("그대로", "그대로"), List.of(how(b.reward.complete(gone)), how(b.reward.uncomplete(gone))));
    }

    /** 다른 앱이 처음부터 시작해 펫이 없으면 보상 없이 끝낸다(S533, S535). 저장에 실패하면 셋 다 실패다. */
    @Test
    void T_SAVE_10_rewardNoPetAndFailure() {
        AppData data = todos();
        data.clearPets();
        data.setActiveKind(null);
        Run none = new Run(data, new MemoryStore());
        assertEquals(new Change<>(false, new Completed(null)), none.reward.complete(none.task("가")));
        assertEquals(new Change<>(false, new Uncompleted(0, 0, d(16), 0, 0)), none.reward.uncomplete(none.task("가")));
        Run full = failing(todos());
        assertEquals(List.of("실패", "실패"), List.of(how(full.reward.attend()), how(full.reward.complete(full.task("가")))));
        full.task("나").finish(d(16), 0, 0, null);
        assertEquals("실패", how(full.reward.uncomplete(full.task("나"))));
    }

    /** 다른 앱이 먼저 사거나 되팔거나 놓았으면 그대로다. 저장에 실패하면 산 것도 판 것도 아니다. */
    @Test
    void T_SAVE_11_shop() throws IOException {
        start(cushion(false));
        assertEquals(new Change<>(false, true), a.shop.toggle(ItemId.CUSHION));
        assertEquals("그대로", how(b.shop.toggle(ItemId.CUSHION)));
        assertEquals(new Change<>(false, false), b.shop.toggle(ItemId.CUSHION));
        assertEquals(new Change<>(false, 50), a.shop.sell(ItemId.CUSHION));
        assertEquals(List.of("그대로", "그대로"), List.of(how(b.shop.toggle(ItemId.CUSHION)), how(b.shop.sell(ItemId.CUSHION))));
        a.shop.buy(ItemId.CUSHION);
        assertEquals(BuyResult.Outcome.ALREADY_OWNED, b.shop.buy(ItemId.CUSHION).outcome());
        Run full = failing(cushion(true));
        assertEquals(List.of("실패", "실패"), List.of(how(full.shop.toggle(ItemId.CUSHION)), how(full.shop.sell(ItemId.CUSHION))));
        assertEquals(new BuyResult(BuyResult.Outcome.NOT_SAVED, 0), full.shop.buy(ItemId.RUG));
    }

    /** 결과는 바꾸기 전 최신 값이고, 최신 값이 이미 그 값이면 그대로다. */
    @Test
    void T_SAVE_12_settings() throws IOException {
        start(Apps.data(NOW));
        assertEquals(new Change<>(false, false), a.settings.setCalendarFixed(true));
        assertEquals("그대로", how(b.settings.setCalendarFixed(true)));
        assertEquals(new Change<>(false, true), b.settings.setCalendarFixed(false));
        assertEquals(new Change<>(false, DayOfWeek.MONDAY), a.settings.setWeekStart(DayOfWeek.SUNDAY));
        assertEquals("그대로", how(b.settings.setWeekStart(DayOfWeek.SUNDAY)));
        assertEquals(List.of("바뀜", "그대로"), List.of(how(a.settings.setListClickTime(true)), how(b.settings.setListClickTime(true))));
        assertEquals(List.of("바뀜", "그대로"), List.of(how(a.settings.setReduceMotion(true)), how(b.settings.setReduceMotion(true))));
        assertEquals("실패", how(failing(Apps.data(NOW)).settings.setWeekStart(DayOfWeek.SUNDAY)));
    }

    /** 다른 앱이 먼저 고르거나 데려왔으면 그대로다. 저장에 실패하면 실패다. */
    @Test
    void T_SAVE_13_chooseAndAdopt() throws IOException {
        start(new AppData(Apps.clock(NOW)));
        assertEquals(new Change<>(false, PetKind.CAT), a.pets.choose(PetKind.CAT, "", false));
        assertEquals("그대로", how(b.pets.choose(PetKind.DOG, "", false)));
        assertEquals(new Change<>(false, PetKind.DOG), a.pets.adopt(PetKind.DOG, ""));
        assertEquals(List.of("그대로", "그대로"), List.of(how(b.pets.adopt(PetKind.DOG, "")), how(b.pets.adopt(PetKind.DOG, ""))));
        assertEquals("실패", how(failing(new AppData(Apps.clock(NOW))).pets.choose(PetKind.CAT, "", false)));
        assertEquals("실패", how(failing(Apps.data(NOW)).pets.adopt(PetKind.DOG, "")));
    }

    /** 앞의 고른 펫은 최신 값에서 잰다. 다른 앱이 먼저 그 펫을 골랐으면 그대로다. */
    @Test
    void T_SAVE_14_select() throws IOException {
        start(twoPets());
        assertEquals(new Change<>(false, PetKind.CAT), a.pets.select(PetKind.DOG, PetEvents.Via.CHIP));
        assertEquals("그대로", how(b.pets.step(1)));
        assertEquals(new Change<>(false, PetKind.DOG), b.pets.step(1));
        assertEquals("그대로", how(b.pets.select(PetKind.CAT, PetEvents.Via.CHIP)));
        assertEquals("실패", how(failing(twoPets()).pets.select(PetKind.DOG, PetEvents.Via.CHIP)));
    }

    /** 앞의 이름, 자세, 장신구는 최신 값에서 잰다. 최신 값과 같으면 그대로다. */
    @Test
    void T_SAVE_15_nameAndLooks() throws IOException {
        start(twoPets());
        a.pets.rename(PetKind.CAT, "하양");
        assertEquals(List.of("그대로", "그대로"), List.of(how(b.pets.rename(PetKind.CAT, "하양")), how(b.pets.rename(PetKind.CAT, null))));
        a.pets.rename(PetKind.CAT, "구름");
        assertEquals(new Change<>(false, "구름"), b.pets.rename(PetKind.CAT, "하양"));
        a.pets.pose(PetKind.CAT, Pose.SING);
        assertEquals("그대로", how(b.pets.pose(PetKind.CAT, Pose.SING)));
        assertEquals(new Change<>(false, Pose.SING), b.pets.pose(PetKind.CAT, Pose.SLEEP));
        Map<Slot, WearId> none = Map.of();
        Map<Slot, WearId> bare = new EnumMap<>(a.data.pet(PetKind.CAT).getWear());
        Map<Slot, WearId> ribbon = Map.of(Slot.NECK, WearId.RIBBON_NECKLACE);
        assertEquals(new Change<>(false, bare), a.pets.applyWear(PetKind.CAT, bare, ribbon, PetEvents.WearVia.APPLY_BUTTON));
        assertEquals("그대로", how(b.pets.applyWear(PetKind.CAT, bare, ribbon, PetEvents.WearVia.APPLY_BUTTON)));
        assertEquals(new Change<>(false, ribbon), b.pets.applyWear(PetKind.CAT, ribbon, none, PetEvents.WearVia.APPLY_BUTTON));
        Run full = failing(twoPets());
        assertEquals(List.of("실패", "실패", "실패"), List.of(how(full.pets.rename(PetKind.CAT, "콩")),
                how(full.pets.pose(PetKind.CAT, Pose.SING)), how(full.pets.applyWear(PetKind.CAT, bare, ribbon, PetEvents.WearVia.APPLY_BUTTON))));
    }
}
