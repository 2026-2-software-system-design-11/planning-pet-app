package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.JTextField;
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
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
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
    private static final Map<Slot, WearId> PIN = Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.ACCESSORY, WearId.FLOWER_PIN);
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
            pets.applyWear(PetKind.CAT, data.activePet().getWear(), wear, PetEvents.WearVia.APPLY_BUTTON);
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

    /** 다른 앱이 벗기면 벗은 모습이고, 같은 칸을 바꾸면 입혀 보던 것이 남는다(D-131). */
    @Test
    void T_LIVE_81_ownSlotStays() {
        a.wear(HAT);
        tick();
        a.wear(NECK);
        tick();
        assertEquals(PIN, screen.draft);
        a.wear(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.ACCESSORY, WearId.GLASSES));
        tick();
        assertEquals(PIN, screen.draft);
        assertTrue(screen.apply.isEnabled());
    }

    /** 누르고 있거나 물음 창이 떠 있는 동안은 읽지 않고 그 뒤에 읽는다. 이름 변경 창이 떠 있는 동안은 읽는다(S249). */
    @Test
    void T_LIVE_82_waits() {
        List<Object> seen = new ArrayList<>();
        a.wear(HAT);
        dialog.busy = () -> true;
        tick();
        dialog.busy = () -> false;
        seen.add(screen.draft.get(Slot.HAT) == null);
        screen.ask = (title, pane) -> {
            tick();
            seen.add(title + " " + (screen.draft.get(Slot.HAT) == null));
            return -1;
        };
        assertFalse(screen.confirmLeave());
        screen.rename.doClick(0);
        assertEquals(List.of(true, "꾸미기 true", "이름 변경 false"), seen);
        assertEquals(BOTH, screen.draft);
    }

    /** 다른 앱의 저장이 없으면 다시 만들지 않는다. 창이 떠 있는 동안만 본다. */
    @Test
    void T_LIVE_83_onlyWhileOpen() {
        Component card = screen.wears.getComponent(0);
        tick();
        assertSame(card, screen.wears.getComponent(0));
        assertEquals(500, dialog.watch.getDelay());
        assertFalse(dialog.watching());
        dialog.during(() -> assertTrue(dialog.watching()));
        assertFalse(dialog.watching());
    }

    /** 다른 앱이 고른 펫을 바꿔도 창은 연 펫이고 입혀 보던 것도 그 펫에 적용한다(S267). 이 창에서 고르면 그 펫이 된다. */
    @Test
    void T_LIVE_85_keepsPet() {
        a.app.change("데려오기", () -> a.data.addPet(new PetState(PetKind.DOG, "바둑이")));
        a.pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        tick();
        assertEquals(List.of("나비", PIN, true, false), shown());
        screen.apply.doClick(0);
        assertEquals(PIN, new Run().data.pet(PetKind.CAT).getWear());
        assertEquals(List.of("나비", PetKind.DOG), List.of(screen.name.getText(), new Run().data.getActiveKind()));
        ((AbstractButton) screen.petTabs.getComponent(0)).doClick(0);
        assertEquals(List.of("나비", PIN, true, false), shown());
        ((AbstractButton) screen.petTabs.getComponent(1)).doClick(0);
        assertEquals(List.of("바둑이", NECK, false, true), shown());
        screen.prevPet.doClick(0);
        assertEquals(List.of("나비", PIN, true, false), shown());
        assertEquals(PetKind.CAT, new Run().data.getActiveKind());
        a.app.peek();
        a.pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        tick();
        screen.nextPet.doClick(0);
        assertEquals(List.of("바둑이", NECK, false, true), shown());
        a.pets.select(PetKind.CAT, PetEvents.Via.CHIP);
        tick();
        screen.opened(false);
        assertEquals("나비", screen.name.getText());
    }

    /** 고른 펫이 아닌 연 펫의 이름을 바꾸면 홈에 있는 펫의 말은 그대로다. 다른 앱이 고른 것을 읽기 전에도 같다. */
    @Test
    void T_LIVE_150_otherPetKeepsLine() {
        a.app.change("데려오기", () -> a.data.addPet(new PetState(PetKind.DOG, "바둑이")));
        b.app.peek();
        b.app.say("안녕", null);
        a.pets.select(PetKind.DOG, PetEvents.Via.CHIP);
        rename(f -> f.setText("나나"));
        tick();
        rename(f -> f.setText("하양"));
        assertEquals(List.of("하양", "바둑이", "안녕"), List.of(new Run().data.pet(PetKind.CAT).getName(),
                new Run().data.activePet().getName(), b.app.getBubble().getLine()));
        a.app.peek();
        a.pets.select(PetKind.CAT, PetEvents.Via.CHIP);
        rename(f -> f.setText("나나"));
        assertEquals("이제 내 이름은 나나야.", b.app.getBubble().getLine());
    }

    /** 떠 있는 이름 변경 창의 건드리지 않은 칸은 다른 앱의 이름을 따라가고 커서는 그 자리다. 저장하면 다른 앱의 이름이 남는다(S249). */
    @Test
    void T_LIVE_151_untouchedNameFollows() {
        rename(f -> {
            f.setCaretPosition(1);
            a.pets.rename(PetKind.CAT, "하양이");
            tick();
            assertEquals(List.of("하양이", 1), List.of(f.getText(), f.getCaretPosition()));
        });
        assertEquals(List.of("하양이", "하양이", "이제 내 이름은 하양이야."), named());
        rename(f -> {
            a.pets.rename(PetKind.CAT, "하양");
            tick();
            f.setText("나나");
        });
        assertEquals(List.of("나나", "나나", "이제 내 이름은 나나야."), named());
    }

    /** 고친 칸은 따라가지 않고 고친 이름이 저장된다. 앱이 하나일 때 고치지 않고 저장해도 전처럼 말한다. */
    @Test
    void T_LIVE_152_typedNameWins() {
        rename(f -> { });
        assertEquals(List.of("나비", "나비", "이제 내 이름은 나비야."), named());
        for (String typed : List.of("나나", "")) {
            rename(f -> {
                f.setText(typed);
                a.pets.rename(PetKind.CAT, "하양");
                tick();
                assertEquals(typed, f.getText());
            });
            String name = typed.isEmpty() ? "나비" : typed;
            assertEquals(List.of(name, name, "이제 내 이름은 " + name + "야."), named());
        }
    }

    /** 이름 변경 창이 떠 있는 사이 다른 앱이 이름을 바꾸고 이 창이 읽기 전에 건드리지 않은 칸을 저장해도 다른 앱의 이름이 남는다. */
    @Test
    void T_LIVE_153_savedBeforeRead() {
        rename(f -> a.pets.rename(PetKind.CAT, "하양"));
        assertEquals(List.of("하양", "하양", "이제 내 이름은 하양이야."), named());
    }

    /** 이름 변경 창을 띄워 칸에 typing을 하고 저장한다. */
    private void rename(Consumer<JTextField> typing) {
        screen.ask = (title, pane) -> {
            typing.accept(CharacterScreen.nameField(pane));
            return 1;
        };
        screen.rename.doClick(0);
    }

    /** 파일의 이름, 창의 이름, 홈의 말. */
    private List<String> named() {
        return List.of(new Run().data.activePet().getName(), screen.name.getText(), b.app.getBubble().getLine());
    }

    /** 창의 이름, 입혀 보는 것, 고양이와 강아지 탭이 골라졌는가. */
    private List<Object> shown() {
        return List.of(screen.name.getText(), Map.copyOf(screen.draft), ((AbstractButton) screen.petTabs.getComponent(0)).isSelected(),
                ((AbstractButton) screen.petTabs.getComponent(1)).isSelected());
    }
}
