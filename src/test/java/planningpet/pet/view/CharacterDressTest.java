package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JToggleButton;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Pill;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;

/**
 * 캐릭터 창의 꾸미기 탭과 꾸미기 적용 확인 창. 번호는 docs/porting/character.md S8g 2절과 S8g2 2절. 고양이 나비(기본 목걸이)를 고른
 * 앱 데이터에서 시작하고, 물음 창은 띄우지 않고 answer를 고른 것으로 본다.
 */
@ExtendWith(ThemeOn.class)
class CharacterDressTest {
    final AppData data = Apps.data("2026-11-18T10:00");
    final MemoryStore store = new MemoryStore();
    final List<String> errors = new ArrayList<>();
    /** 물음 창마다 받은 제목과 글. */
    final List<String> asked = new ArrayList<>();
    int answer;

    /** 고양이 경험치를 exp로 두고 창 안을 만든다. 레벨 1은 0, 3은 130, 10은 1600이다(D-20). */
    CharacterScreen screen(int exp) {
        data.activePet().setExp(exp);
        CharacterScreen s = new CharacterScreen(data, new PetController(data, new AppController(data, store, errors::add)));
        s.ask = (title, pane) -> {
            asked.add(title + " " + pane.getMessage());
            return answer;
        };
        s.refresh();
        return s;
    }

    /** 장신구 카드마다 글, 누를 수 있음, 입혀 보는 중, 툴팁. 빈 칸은 "빈 칸"이다. */
    static List<String> cards(CharacterScreen s) {
        return Arrays.stream(s.wears.getComponents()).map(c -> c instanceof WearCard w
                ? w.getText() + " " + w.isEnabled() + " " + w.on + " " + w.getToolTipText() : "빈 칸").toList();
    }

    static WearCard card(CharacterScreen s, int i) {
        return (WearCard) s.wears.getComponent(i);
    }

    static void slot(CharacterScreen s, Slot slot) {
        s.slotButtons[slot.ordinal()].doClick(0);
    }

    @Test
    void eDress1SlotListAndFirst() {
        CharacterScreen s = screen(0);
        assertEquals(List.of("목걸이", "액세서리", "모자", "의상"), Arrays.stream(s.slotButtons).map(JToggleButton::getText).toList());
        assertEquals(List.of(true, false, false, false), Arrays.stream(s.slotButtons).map(JToggleButton::isSelected).toList());
        JToggleButton neck = s.slotButtons[0];
        assertEquals(List.of(Theme.bold(13), 18, Boolean.TRUE), List.of(neck.getFont(), neck.getIcon().getIconWidth(),
                neck.getClientProperty(RoundButtonUI.NAV)));
        assertEquals(List.of("기본 목걸이 true true 누르면 벗겨 봐요", "Lv.3 해금 false false 레벨 3이 되면 열려요",
                "Lv.5 해금 false false 레벨 5가 되면 열려요", "Lv.10 해금 false false 레벨 10이 되면 열려요"), cards(s));
    }

    @Test
    void eDress2SwitchSlotAndOrder() {
        CharacterScreen s = screen(1600);
        slot(s, Slot.HAT);
        assertEquals(List.of(false, false, true, false), Arrays.stream(s.slotButtons).map(JToggleButton::isSelected).toList());
        assertEquals(List.of("밀짚모자 true false 누르면 입혀 봐요", "베레모 true false 누르면 입혀 봐요", "왕관 true false 누르면 입혀 봐요",
                "빈 칸"), cards(s));
        slot(s, Slot.ACCESSORY);
        assertEquals(List.of("꽃 핀", "리본 핀", "안경"), cards(s).subList(0, 3).stream().map(c -> c.split(" true")[0]).toList());
        slot(s, Slot.CLOTHES);
        assertEquals(List.of("스카프", "조끼", "망토"), cards(s).subList(0, 3).stream().map(c -> c.split(" true")[0]).toList());
    }

    @Test
    void eDress4TryOnAndTakeOff() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        assertEquals(Map.of(Slot.NECK, WearId.RIBBON_NECKLACE), s.draft);
        assertEquals(List.of("기본 목걸이 true false 누르면 입혀 봐요", "리본 목걸이 true true 누르면 벗겨 봐요"), cards(s).subList(0, 2));
        card(s, 1).doClick(0);
        assertEquals(Map.of(), s.draft);
        assertEquals(List.of(false, false), List.of(card(s, 0).on, card(s, 1).on));
        assertEquals(List.of(0, Map.of(Slot.NECK, WearId.BASIC_NECKLACE)), List.of(store.saves, data.activePet().getWear()));
    }

    @Test
    void eDress5ApplyShownAndDimmed() {
        CharacterScreen s = screen(130);
        assertEquals(List.of(Theme.bold(16), Boolean.TRUE), List.of(s.apply.getFont(), s.apply.getClientProperty(RoundButtonUI.PRIMARY)));
        assertFalse(s.apply.isVisible());
        s.tabs[1].doClick(0);
        assertEquals(List.of(true, false), List.of(s.apply.isVisible(), s.apply.isEnabled()));
        card(s, 1).doClick(0);
        assertTrue(s.apply.isEnabled());
        s.tabs[2].doClick(0);
        assertFalse(s.apply.isVisible());
    }

    @Test
    void eDress6Apply() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        s.apply.doClick(0);
        assertEquals(List.of(1, Map.of(Slot.NECK, WearId.RIBBON_NECKLACE), false),
                List.of(store.saves, data.activePet().getWear(), s.apply.isEnabled()));
    }

    /**
     * 레벨 3에 밀짚모자를 입고 레벨 2로 내려감. 프로토타입은 카드를 누를 수 없고, 스카프를 입혀 적용하면 밀짚모자가 빠져 "꾸미기 적용"이
     * 켜진 채 남았다. 프로토타입과 일부러 다름(docs/porting/README.md 4절 S8g): 입은 채 적용되고 그 카드는 벗기기만 누를 수 있다.
     */
    @Test
    void eDress7WornAfterLevelDrop() {
        data.activePet().setWear(Map.of(Slot.HAT, WearId.STRAW_HAT));
        CharacterScreen s = screen(50);
        slot(s, Slot.CLOTHES);
        card(s, 0).doClick(0);
        s.apply.doClick(0);
        assertEquals(List.of(Map.of(Slot.HAT, WearId.STRAW_HAT, Slot.CLOTHES, WearId.SCARF), false),
                List.of(data.activePet().getWear(), s.apply.isEnabled()));
        slot(s, Slot.HAT);
        assertEquals("Lv.3 해금 true true 누르면 벗겨 봐요", cards(s).get(0));
        card(s, 0).doClick(0);
        assertEquals("Lv.3 해금 false false 레벨 3이 되면 열려요", cards(s).get(0));
    }

    /** 06 28번 T-WEAR-1의 화면 몫: 레벨 3 고양이는 별 목걸이 카드가 잠기고 밀짚모자와 스카프를 입혀 적용한다. */
    @Test
    void tWear1Screen() {
        CharacterScreen s = screen(130);
        assertFalse(card(s, 2).isEnabled());
        slot(s, Slot.HAT);
        card(s, 0).doClick(0);
        slot(s, Slot.CLOTHES);
        card(s, 0).doClick(0);
        s.apply.doClick(0);
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.STRAW_HAT, Slot.CLOTHES, WearId.SCARF),
                data.activePet().getWear());
    }

    @Test
    void eLeave1SameAsksNothing() {
        CharacterScreen s = screen(130);
        assertTrue(s.confirmLeave());
        card(s, 1).doClick(0);
        card(s, 1).doClick(0);
        card(s, 0).doClick(0);
        assertTrue(s.confirmLeave());
        assertEquals(List.of(), asked);
    }

    @Test
    void eLeave2ApplyAndGoOn() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        assertTrue(s.confirmLeave());
        assertEquals(List.of("꾸미기 입혀 본 장신구를 적용할까요?"), asked);
        assertEquals(List.of(1, Map.of(Slot.NECK, WearId.RIBBON_NECKLACE)), List.of(store.saves, data.activePet().getWear()));
    }

    /** 다른 앱이 적용한 모자를 이 앱의 적용이 벗기지 않는다(D-131). 모자를 입혀 보지 않았으니 묻지도 않는다. */
    @Test
    void eLeave8OtherAppsWearStays() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        data.activePet().setWear(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.STRAW_HAT));
        assertTrue(s.confirmLeave());
        assertEquals(Map.of(Slot.NECK, WearId.RIBBON_NECKLACE, Slot.HAT, WearId.STRAW_HAT), data.activePet().getWear());
        data.activePet().setWear(Map.of(Slot.NECK, WearId.RIBBON_NECKLACE));
        s.refresh();
        assertTrue(s.confirmLeave());
        assertEquals(1, asked.size());
    }

    /** 다른 앱이 벗긴 목걸이를 적용과 나가기가 되살리지 않는다(D-131). */
    @Test
    void eLeave9OtherAppsTakenOffStays() {
        CharacterScreen s = screen(130);
        slot(s, Slot.HAT);
        card(s, 0).doClick(0);
        data.activePet().setWear(Map.of());
        s.apply.doClick(0);
        assertEquals(Map.of(Slot.HAT, WearId.STRAW_HAT), data.activePet().getWear());
        data.activePet().setWear(Map.of(Slot.NECK, WearId.BASIC_NECKLACE));
        s.opened(true);
        card(s, 0).doClick(0);
        data.activePet().setWear(Map.of());
        assertTrue(s.confirmLeave());
        assertEquals(Map.of(Slot.HAT, WearId.STRAW_HAT), data.activePet().getWear());
    }

    /** 입혀 보던 장신구의 레벨이 모자라게 되면 적용하고 이어지며 저장된 것에서 다시 시작한다(S306). */
    @Test
    void eLeave10LockedWhileTrying() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        data.activePet().setExp(50);
        assertTrue(s.confirmLeave());
        assertEquals(List.of(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), Map.of(Slot.NECK, WearId.BASIC_NECKLACE), false),
                List.of(data.activePet().getWear(), s.draft, s.apply.isEnabled()));
    }

    @Test
    void eLeave3ApplyFailsStays() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        store.failing = true;
        assertFalse(s.confirmLeave());
        assertEquals(List.of("펫 꾸미기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(List.of(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), Map.of(Slot.NECK, WearId.RIBBON_NECKLACE)),
                List.of(data.activePet().getWear(), s.draft));
    }

    @Test
    void eLeave4Discard() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        answer = 1;
        assertTrue(s.confirmLeave());
        assertEquals(List.of(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), 0, true), List.of(s.draft, store.saves, card(s, 0).on));
    }

    @Test
    void eLeave5CancelOrClose() {
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        for (int a : new int[] {2, JOptionPane.CLOSED_OPTION}) {
            answer = a;
            assertFalse(s.confirmLeave());
            assertEquals(List.of(Map.of(Slot.NECK, WearId.RIBBON_NECKLACE), 0), List.of(s.draft, store.saves));
        }
        assertEquals(2, asked.size());
    }

    @Test
    void eLeave6TabsAndArrowsAskFirst() {
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        CharacterScreen s = screen(130);
        card(s, 1).doClick(0);
        answer = 2;
        CharacterScreenTest.tabs(s).get(1).doClick(0);
        s.nextPet.doClick(0);
        assertEquals(List.of(PetKind.CAT, 0, 2), List.of(data.getActiveKind(), store.saves, asked.size()));
        assertEquals(List.of(true, false), CharacterScreenTest.tabs(s).stream().map(Pill::isSelected).toList());
        answer = 0;
        s.prevPet.doClick(0);
        assertEquals(List.of(PetKind.DOG, 2), List.of(data.getActiveKind(), store.saves));
        assertEquals(Map.of(Slot.NECK, WearId.RIBBON_NECKLACE), data.pet(PetKind.CAT).getWear());
    }

    @Test
    void eLeave7PaneContent() {
        JOptionPane pane = CharacterScreen.leavePane();
        assertEquals(List.of("꾸미기", "입혀 본 장신구를 적용할까요?", JOptionPane.QUESTION_MESSAGE, "적용"),
                List.of(CharacterScreen.LEAVE, pane.getMessage(), pane.getMessageType(), pane.getInitialValue()));
        assertEquals(List.of("적용", "버리기", "취소"), Arrays.asList(pane.getOptions()));
    }

    /**
     * E-EVERY-4(docs/porting/pet-art.md 8.2절, D-120): 밀짚모자를 입혀 보면 적용 전에도 자세 칸과 성장 단계가 모자를 쓰고, 펫 탭 얼굴은
     * 적용된 모습 그대로다. 적용하면 펫 탭 얼굴도 바뀐다.
     */
    @Test
    void eEvery4TryingOnShowsInPosesAndGrowth() {
        CharacterScreen s = screen(130);
        Snap.layOut(s, 800, 580);
        JComponent pose = (JComponent) s.poses.getComponent(0);
        JComponent tab = (JComponent) s.petTabs.getComponent(0);
        long[] before = {WearEverywhereTest.count(Snap.paint(pose, 100, 100)),
            WearEverywhereTest.count(Snap.paint(s.stages, 300, 84))};
        int[] tabBefore = Snap.pixels(Snap.paint(tab, 200, 58));
        slot(s, Slot.HAT);
        card(s, 0).doClick(0);
        pose = (JComponent) s.poses.getComponent(0);
        tab = (JComponent) s.petTabs.getComponent(0);
        assertTrue(WearEverywhereTest.count(Snap.paint(pose, 100, 100)) > before[0], "자세 칸");
        assertTrue(WearEverywhereTest.count(Snap.paint(s.stages, 300, 84)) > before[1], "성장 단계");
        assertTrue(Arrays.equals(tabBefore, Snap.pixels(Snap.paint(tab, 200, 58))), "펫 탭 얼굴");
        s.apply.doClick(0);
        tab = (JComponent) s.petTabs.getComponent(0);
        assertFalse(Arrays.equals(tabBefore, Snap.pixels(Snap.paint(tab, 200, 58))), "적용한 뒤 펫 탭 얼굴");
    }
}
