package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;

/** 다른 앱의 저장을 따라가는 캐릭터 창(S271, D-157, #885). 한 파일을 읽은 앱 A와 B이고 B의 캐릭터 창이다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class CharacterLiveTest {
    private static final String NOW = "2026-11-16T10:00";
    private static final Map<Slot, WearId> NECK = Map.of(Slot.NECK, WearId.BASIC_NECKLACE);
    private static final Map<Slot, WearId> HAT = Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.STRAW_HAT);
    private static final Map<Slot, WearId> BOTH = Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.ACCESSORY, WearId.FLOWER_PIN,
            Slot.HAT, WearId.STRAW_HAT);
    @TempDir Path folder;
    private Run a;
    private Run b;
    private CharacterDialog dialog;
    private CharacterScreen screen;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, e -> { });
        final PetController pets = new PetController(data, app);

        void wear(Map<Slot, WearId> wear) {
            pets.applyWear(PetKind.CAT, data.activePet().getWear(), wear);
        }
    }

    @BeforeEach
    void start() throws IOException {
        AppData first = Apps.data(NOW);
        first.activePet().setExp(1600);
        first.activePet().setWear(NECK);
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
        dialog = new CharacterDialog(b.data, b.pets);
        screen = dialog.screen;
        screen.opened(true);
        CharacterDressTest.slot(screen, Slot.ACCESSORY);
        CharacterDressTest.card(screen, 0).doClick(0);
        CharacterDressTest.slot(screen, Slot.HAT);
    }

    /** 0.5초가 한 번 지남. */
    private void tick() {
        Arrays.stream(dialog.watch.getActionListeners()).forEach(l -> l.actionPerformed(null));
    }

    /** 꽃 핀을 입혀 보는 중에 다른 앱이 밀짚모자를 적용하면 함께 쓰고 모자 칸의 고른 표시도 밀짚모자다. 적용하면 둘 다 남는다(S271). */
    @Test
    void T_LIVE_80_bothWorn() {
        a.wear(HAT);
        tick();
        assertEquals(BOTH, screen.draft);
        assertEquals(List.of(true, false, false), List.of(0, 1, 2).stream().map(i -> CharacterDressTest.card(screen, i).on).toList());
        screen.apply.doClick(0);
        assertEquals(BOTH, new Run().data.activePet().getWear());
    }
}
