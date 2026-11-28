package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.WearId;

/** 꾸미기 탭의 장신구 카드 하나. 번호는 docs/porting/character.md S8g 2절. */
class WearCardTest {
    /** 레벨 3 펫의 별 목걸이(레벨 5)와 왕관 목걸이(레벨 10) 카드. 누르면 pressed에 그 장신구를 더한다. */
    @Test
    void eDress3LockedCard() {
        List<WearId> pressed = new ArrayList<>();
        WearCard star = new WearCard(WearId.STAR_NECKLACE, 3, false, () -> pressed.add(WearId.STAR_NECKLACE));
        WearCard crown = new WearCard(WearId.CROWN_NECKLACE, 3, false, () -> pressed.add(WearId.CROWN_NECKLACE));
        assertEquals(List.of("Lv.5 해금", false, false, "레벨 5가 되면 열려요"),
                List.of(star.getText(), star.open, star.isEnabled(), star.getToolTipText()));
        assertEquals(List.of("Lv.10 해금", false, false, "레벨 10이 되면 열려요"),
                List.of(crown.getText(), crown.open, crown.isEnabled(), crown.getToolTipText()));
        star.doClick(0);
        crown.doClick(0);
        assertEquals(List.of(), pressed);
        // 같은 레벨에서 열린 리본 목걸이(레벨 3)는 누를 수 있다.
        new WearCard(WearId.RIBBON_NECKLACE, 3, false, () -> pressed.add(WearId.RIBBON_NECKLACE)).doClick(0);
        assertEquals(List.of(WearId.RIBBON_NECKLACE), pressed);
    }
}
