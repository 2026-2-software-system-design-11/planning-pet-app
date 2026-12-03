package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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

        Run(AppData data, DataStore store) {
            log = MemoryUsageLog.on(data, Apps.clock(NOW));
            AppController app = new AppController(data, store, e -> { });
            pets = new PetController(data, app);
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
}
