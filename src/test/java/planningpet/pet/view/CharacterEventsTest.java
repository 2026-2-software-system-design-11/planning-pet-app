package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Pill;
import planningpet.common.view.ThemeOn;
import planningpet.home.view.PetCard;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Slot;
import planningpet.usage.MemoryUsageLog;

/** 캐릭터 창의 사용 기록(docs/data/events-e.md). */
@ExtendWith(ThemeOn.class)
class CharacterEventsTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final PetController pets = new PetController(data, app);
    private MemoryUsageLog log;

    @BeforeEach
    void on() {
        log = MemoryUsageLog.on(data, clock);
    }

    /** 나의 방의 장신구 칸과 "꾸미기"는 길이 다르고, 홈 카드는 마우스와 키가 다르다. 창을 띄우기 바로 앞에 하나씩이다. */
    @Test
    void opened() {
        PetScreen room = new PetScreen(data, app, pets);
        int[] atOpen = new int[1];
        room.openCharacter = () -> atOpen[0] = log.names().size();
        room.dressButton.doClick(0);
        assertEquals(1, atOpen[0]);
        ((JButton) room.slots.getComponent(2)).doClick(0);
        PetCard card = new PetCard(data, new Bubble(), () -> { });
        card.setSize(200, 200);
        card.dispatchEvent(new MouseEvent(card, MouseEvent.MOUSE_PRESSED, 0, 0, 9, 9, 1, false, MouseEvent.BUTTON1));
        card.dispatchEvent(new MouseEvent(card, MouseEvent.MOUSE_RELEASED, 0, 0, 9, 9, 1, false, MouseEvent.BUTTON1));
        card.getActionMap().get("open").actionPerformed(null);
        assertEquals(List.of(Map.of("from", "dress_button", "tab", "dress"), Map.of("from", "slot", "tab", "dress"),
                Map.of("from", "home_card", "tab", "status"), Map.of("from", "home_key", "tab", "status")),
                log.all("character_opened"));
    }

    /** 누름 하나에 하나다. 다시 눌러도 하나이고, 창을 열며 앱이 고른 탭은 없다. */
    @Test
    void tabViewed() {
        CharacterDialog dialog = new CharacterDialog(data, pets);
        dialog.screen.opened(true);
        dialog.screen.opened(false);
        assertEquals(List.of(), log.names());
        dialog.screen.tabs[2].doClick(0);
        dialog.screen.tabs[2].doClick(0);
        PetScreen room = new PetScreen(data, app, pets);
        room.infoTabs[0].doClick(0);
        assertEquals(List.of(Map.of("place", "dialog", "tab", "info"), Map.of("place", "dialog", "tab", "info"),
                Map.of("place", "panel", "tab", "status")), log.all("character_tab_viewed"));
    }

    /** 누름 하나에 하나이고 레벨이 있다. 없는 펫과 미리보기 방은 없다. */
    @Test
    void patted() {
        data.activePet().setExp(130);
        RoomView room = new RoomView(data, new Bubble());
        room.pat(PetKind.CAT);
        room.pat(PetKind.DOG);
        assertEquals(List.of(Map.of("pet_kind", "cat", "level", 3L)), log.all("pet_patted"));
        assertEquals(List.of("pet_patted"), log.names());
    }

    /** 칸을 바꾸면 하나이고 같은 칸을 다시 누르면 없다. */
    @Test
    void slotPicked() {
        CharacterScreen s = new CharacterDialog(data, pets).screen;
        s.slotButtons[Slot.NECK.ordinal()].doClick(0);
        s.slotButtons[Slot.HAT.ordinal()].doClick(0);
        s.slotButtons[Slot.HAT.ordinal()].doClick(0);
        assertEquals(List.of(Map.of("slot", "hat")), log.all("wear_slot_picked"));
    }

    /** 입은 것을 누르면 벗겨 본 것이고 다른 것을 누르면 입혀 본 것이다. 저장하지 않는다. */
    @Test
    void wearTried() {
        data.activePet().setExp(1600);
        CharacterScreen s = new CharacterDialog(data, pets).screen;
        s.opened(true);
        ((WearCard) s.wears.getComponent(0)).doClick(0);
        ((WearCard) s.wears.getComponent(1)).doClick(0);
        assertEquals(List.of(Map.of("wear_id", "basic_necklace", "slot", "neck", "pet_kind", "cat", "action", "off"),
                Map.of("wear_id", "ribbon_necklace", "slot", "neck", "pet_kind", "cat", "action", "on")), log.all("wear_tried"));
        assertEquals(List.of("wear_tried", "wear_tried"), log.names());
    }

    /** 꾸미기 적용 확인과 이름 변경의 답마다 하나다. 입혀 본 것이 없으면 묻지 않는다. */
    @Test
    void asked() {
        data.activePet().setExp(1600);
        CharacterScreen s = new CharacterDialog(data, pets).screen;
        s.opened(true);
        s.confirmLeave();
        ((WearCard) s.wears.getComponent(1)).doClick(0);
        for (int button : List.of(2, -1, 1)) {
            s.ask = (title, pane) -> button;
            s.confirmLeave();
        }
        ((WearCard) s.wears.getComponent(1)).doClick(0);
        s.ask = (title, pane) -> 0;
        s.confirmLeave();
        s.confirmLeave();
        s.rename.doClick(0);
        s.ask = (title, pane) -> 1;
        s.rename.doClick(0);
        assertEquals(List.of(answer("leave_wear", "cancel"), answer("leave_wear", "closed"), answer("leave_wear", "discard"),
                answer("leave_wear", "yes"), answer("rename", "cancel"), answer("rename", "yes")), log.without("seconds", "prompt_answered"));
    }

    /** 나의 방의 칩과 탭, 캐릭터 창의 탭과 화살표는 길이 다르다. 고른 펫을 다시 눌러도 없다. */
    @Test
    void selectedVia() {
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        PetScreen room = new PetScreen(data, app, pets);
        ((Pill) room.chips.getComponent(1)).doClick(0);
        ((Pill) room.chips.getComponent(1)).doClick(0);
        ((Pill) room.petTabs.getComponent(0)).doClick(0);
        CharacterScreen s = new CharacterDialog(data, pets).screen;
        s.opened(false);
        ((Pill) s.petTabs.getComponent(1)).doClick(0);
        s.nextPet.doClick(0);
        assertEquals(List.of(Map.of("pet_kind", "dog", "via", "chip"), Map.of("pet_kind", "cat", "via", "panel_tab"),
                Map.of("pet_kind", "dog", "via", "char_tab"), Map.of("pet_kind", "cat", "via", "arrow")), log.all("pet_selected"));
    }

    /** "꾸미기 적용"과 떠날 때의 "적용"은 길이 다르다. */
    @Test
    void wearAppliedVia() {
        data.activePet().setExp(1600);
        CharacterScreen s = new CharacterDialog(data, pets).screen;
        s.opened(true);
        ((WearCard) s.wears.getComponent(1)).doClick(0);
        s.apply.doClick(0);
        ((WearCard) s.wears.getComponent(0)).doClick(0);
        s.ask = (title, pane) -> 0;
        s.confirmLeave();
        assertEquals(List.of(Map.of("pet_kind", "cat", "worn", List.of("ribbon_necklace"), "via", "apply_button"),
                Map.of("pet_kind", "cat", "worn", List.of("basic_necklace"), "via", "leave_prompt")), log.all("wear_applied"));
    }

    private static Map<String, Object> answer(String prompt, String answer) {
        return Map.of("prompt", prompt, "answer", answer);
    }
}
