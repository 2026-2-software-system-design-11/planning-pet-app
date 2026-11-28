package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JToggleButton;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;

/**
 * 캐릭터 창의 꾸미기 탭. 번호는 docs/porting/character.md S8g 2절. 고양이 나비(기본 목걸이)를 고른 앱 데이터에서 시작한다.
 */
@ExtendWith(ThemeOn.class)
class CharacterDressTest {
    final AppData data = Apps.data("2026-11-18T10:00");
    final MemoryStore store = new MemoryStore();
    final List<String> errors = new ArrayList<>();

    /** 고양이 경험치를 exp로 두고 창 안을 만든다. 레벨 1은 0, 3은 130, 10은 1600이다(D-20). */
    CharacterScreen screen(int exp) {
        data.activePet().setExp(exp);
        CharacterScreen s = new CharacterScreen(data, new PetController(data, new AppController(data, store, errors::add)));
        s.refresh();
        return s;
    }

    @Test
    void eDress1SlotListAndFirst() {
        CharacterScreen s = screen(0);
        assertEquals(List.of("목걸이", "액세서리", "모자", "의상"), Arrays.stream(s.slotButtons).map(JToggleButton::getText).toList());
        assertEquals(List.of(true, false, false, false), Arrays.stream(s.slotButtons).map(JToggleButton::isSelected).toList());
        JToggleButton neck = s.slotButtons[0];
        assertEquals(List.of(Theme.bold(13), 18, Boolean.TRUE), List.of(neck.getFont(), neck.getIcon().getIconWidth(),
                neck.getClientProperty(RoundButtonUI.NAV)));
    }
}
