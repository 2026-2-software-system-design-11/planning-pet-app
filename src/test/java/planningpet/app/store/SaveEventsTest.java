package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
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
import planningpet.settings.controller.SettingsController;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.usage.MemoryUsageLog;

/** 저장의 사용 기록(D-161, docs/data). 바뀐 것이 저장된 때만이고 앞 값은 파일의 최신 값이다. 한 파일을 읽은 두 실행 A와 B다. */
class SaveEventsTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private Run a;
    private Run b;

    /** 데이터와 저장소 하나, 받은 기록. */
    private static final class Run {
        final MemoryUsageLog log;
        final PetController pets;
        final ShopController shop;
        final SettingsController settings;

        Run(AppData data, DataStore store) {
            log = MemoryUsageLog.on(data, Apps.clock(NOW));
            AppController app = new AppController(data, store, e -> { });
            pets = new PetController(data, app);
            shop = new ShopController(data, app);
            settings = new SettingsController(data, app, null);
        }
    }

    /** first를 저장하고 A와 B가 읽는다. */
    private void start(AppData first) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = read();
        b = read();
    }

    private Run read() {
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        return new Run(store.load().data(), store);
    }

    /** 저장이 늘 실패하는 실행. */
    private static Run failing(AppData data) {
        MemoryStore store = new MemoryStore();
        store.failing = true;
        return new Run(data, store);
    }

    private static AppData cushion(boolean owned) {
        AppData data = Apps.data(NOW);
        data.setPoints(100);
        data.setOwnedItems(owned ? Set.of(ItemId.CUSHION) : Set.of());
        return data;
    }

    private static AppData twoPets() {
        AppData data = Apps.data(NOW);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.pet(PetKind.CAT).setExp(1600);
        return data;
    }

    /** 둘째 펫만이고 다른 앱이 먼저 데려왔으면 없다. 이름은 쳤는지만이다. */
    @Test
    void adopted() throws IOException {
        start(new AppData(Apps.clock(NOW)));
        a.pets.choose(PetKind.CAT, "", false);
        a.pets.adopt(PetKind.DOG, " ");
        b.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(Map.of("pet_kind", "dog", "name_given", false)), a.log.all("pet_adopted"));
        assertEquals(List.of(), b.log.all("pet_adopted"));
        Run one = new Run(Apps.data(NOW), new MemoryStore());
        one.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(Map.of("pet_kind", "dog", "name_given", true)), one.log.all("pet_adopted"));
        Run full = failing(Apps.data(NOW));
        full.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(), full.log.all("pet_adopted"));
    }

    /** 다른 앱이 먼저 그 펫을 골랐으면 없다. */
    @Test
    void selected() throws IOException {
        start(twoPets());
        a.pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        b.pets.step(1);
        assertEquals(List.of(), b.log.all("pet_selected"));
        b.pets.step(1);
        b.pets.select(PetKind.CAT, PetEvents.Via.CHIP);
        assertEquals(List.of(Map.of("pet_kind", "dog", "via", "chip")), a.log.all("pet_selected"));
        assertEquals(List.of(Map.of("pet_kind", "cat", "via", "arrow")), b.log.all("pet_selected"));
        Run full = failing(twoPets());
        full.pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        assertEquals(List.of(), full.log.all("pet_selected"));
    }

    /** 고른 종류가 빈 파일이면 첫 펫이 고른 펫이다. 다른 펫을 고르면 바뀐 것이고 첫 펫을 고르면 그대로다. */
    @Test
    void selectedWhenActiveKindIsEmpty() throws IOException {
        AppData first = twoPets();
        first.setActiveKind(null);
        start(first);
        assertEquals(new Change<>(false, PetKind.CAT), a.pets.select(PetKind.DOG, PetEvents.Via.PANEL_TAB));
        assertEquals(List.of(Map.of("pet_kind", "dog", "via", "panel_tab")), a.log.all("pet_selected"));
    }

    /** 최신 이름과 같으면 없다. 이름은 적지 않고 쳤는지만 적는다. */
    @Test
    void renamed() throws IOException {
        start(twoPets());
        a.pets.rename(PetKind.CAT, "하양");
        b.pets.rename(PetKind.CAT, "하양");
        b.pets.rename(PetKind.CAT, null);
        assertEquals(List.of(), b.log.all("pet_renamed"));
        b.pets.rename(PetKind.CAT, " ");
        assertEquals(List.of(Map.of("pet_kind", "cat", "name_given", true)), a.log.all("pet_renamed"));
        assertEquals(List.of(Map.of("pet_kind", "cat", "name_given", false)), b.log.all("pet_renamed"));
        Run full = failing(twoPets());
        full.pets.rename(PetKind.CAT, "콩");
        assertEquals(List.of(), full.log.all("pet_renamed"));
    }

    /** 앞의 자세는 이 앱이 보던 것이 아니라 파일의 것이다. */
    @Test
    void posed() throws IOException {
        start(twoPets());
        a.pets.pose(PetKind.CAT, Pose.SING);
        a.pets.pose(PetKind.CAT, Pose.SING);
        b.pets.pose(PetKind.CAT, Pose.SLEEP);
        assertEquals(List.of(Map.of("pet_kind", "cat", "pose", "sing", "from", "sit")), a.log.all("pose_changed"));
        assertEquals(List.of(Map.of("pet_kind", "cat", "pose", "sleep", "from", "sing")), b.log.all("pose_changed"));
        Run full = failing(twoPets());
        full.pets.pose(PetKind.CAT, Pose.SING);
        assertEquals(List.of(), full.log.all("pose_changed"));
    }

    /** 입은 것은 저장한 뒤의 파일의 것이다. 최신 값과 같으면 없고 모두 벗으면 빈 목록이다. */
    @Test
    void wearApplied() throws IOException {
        start(twoPets());
        Map<Slot, WearId> bare = Map.of(Slot.NECK, WearId.BASIC_NECKLACE);
        Map<Slot, WearId> dressed = Map.of(Slot.HAT, WearId.CROWN, Slot.NECK, WearId.RIBBON_NECKLACE);
        a.pets.applyWear(PetKind.CAT, bare, dressed, PetEvents.WearVia.APPLY_BUTTON);
        b.pets.applyWear(PetKind.CAT, bare, dressed, PetEvents.WearVia.APPLY_BUTTON);
        assertEquals(List.of(), b.log.all("wear_applied"));
        b.pets.applyWear(PetKind.CAT, dressed, Map.of(), PetEvents.WearVia.LEAVE_PROMPT);
        assertEquals(List.of(Map.of("pet_kind", "cat", "worn", List.of("ribbon_necklace", "crown"), "via", "apply_button")),
                a.log.all("wear_applied"));
        assertEquals(List.of(Map.of("pet_kind", "cat", "worn", List.of(), "via", "leave_prompt")), b.log.all("wear_applied"));
        Run full = failing(twoPets());
        full.pets.applyWear(PetKind.CAT, bare, dressed, PetEvents.WearVia.APPLY_BUTTON);
        assertEquals(List.of(), full.log.all("wear_applied"));
    }

    /** 이미 샀거나 모자라거나 저장하지 못했으면 없다. */
    @Test
    void bought() throws IOException {
        start(cushion(false));
        a.shop.buy(ItemId.CUSHION);
        b.shop.buy(ItemId.CUSHION);
        b.shop.buy(ItemId.SOFA);
        assertEquals(List.of(Map.of("item", "cushion", "price", 50L, "balance_after", 50L, "catalog_size", 13L)), a.log.all("item_bought"));
        assertEquals(List.of(), b.log.all("item_bought"));
        Run full = failing(cushion(false));
        full.shop.buy(ItemId.CUSHION);
        assertEquals(List.of(), full.log.all("item_bought"));
    }

    /** 다른 앱이 먼저 되팔았으면 없다. */
    @Test
    void sold() throws IOException {
        start(cushion(true));
        a.shop.sell(ItemId.CUSHION);
        b.shop.sell(ItemId.CUSHION);
        assertEquals(List.of(Map.of("item", "cushion", "price", 50L, "balance_after", 150L)), a.log.all("item_sold"));
        assertEquals(List.of(), b.log.all("item_sold"));
        Run full = failing(cushion(true));
        full.shop.sell(ItemId.CUSHION);
        assertEquals(List.of(), full.log.all("item_sold"));
    }

    /** 다른 앱이 먼저 놓았으면 없다. 사며 저절로 놓인 것도 없다. */
    @Test
    void placed() throws IOException {
        start(cushion(true));
        a.shop.toggle(ItemId.CUSHION);
        b.shop.toggle(ItemId.CUSHION);
        assertEquals(List.of(), b.log.all("item_placed"));
        b.shop.toggle(ItemId.CUSHION);
        b.shop.buy(ItemId.BONE);
        assertEquals(List.of(Map.of("item", "cushion", "action", "placed", "placed_count", 1L)), a.log.all("item_placed"));
        assertEquals(List.of(Map.of("item", "cushion", "action", "removed", "placed_count", 0L)), b.log.all("item_placed"));
        Run full = failing(cushion(true));
        full.shop.toggle(ItemId.CUSHION);
        assertEquals(List.of(), full.log.all("item_placed"));
    }

    /** 앞 값은 파일의 것이다. 이미 그 값이거나 저장하지 못했으면 없다. */
    @Test
    void settingChanged() throws IOException {
        start(Apps.data(NOW));
        a.settings.setCalendarFixed(true);
        b.settings.setCalendarFixed(true);
        a.settings.setListClickTime(true);
        a.settings.setReduceMotion(true);
        a.settings.setWeekStart(DayOfWeek.SUNDAY);
        b.settings.setWeekStart(DayOfWeek.SUNDAY);
        assertEquals(List.of(), b.log.all("setting_changed"));
        b.settings.setWeekStart(DayOfWeek.MONDAY);
        assertEquals(List.of(turnedOn("calendar_fixed"), turnedOn("list_click"), turnedOn("reduce_motion"),
                Map.of("key", "week_start", "from", "monday", "to", "sunday", "ok", true)), a.log.all("setting_changed"));
        assertEquals(List.of(Map.of("key", "week_start", "from", "sunday", "to", "monday", "ok", true)), b.log.all("setting_changed"));
        Run full = failing(Apps.data(NOW));
        full.settings.setReduceMotion(true);
        full.settings.setWeekStart(DayOfWeek.SUNDAY);
        assertEquals(List.of(), full.log.all("setting_changed"));
    }

    private static Map<String, Object> turnedOn(String key) {
        return Map.of("key", key, "from", false, "to", true, "ok", true);
    }
}
