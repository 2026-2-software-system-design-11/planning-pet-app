package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;

/** 꾸미기 탭의 장신구 카드 하나. 번호는 docs/porting/character.md S8g 2절. */
@ExtendWith(ThemeOn.class)
class WearCardTest {
    /** 레벨 3 펫의 별 목걸이(레벨 5)와 왕관 목걸이(레벨 10) 카드. 누르면 pressed에 그 장신구를 더한다. */
    @Test
    void eDress3LockedCard() {
        List<WearId> pressed = new ArrayList<>();
        WearCard star = new WearCard(WearId.STAR_NECKLACE, PetKind.CAT, 3, false, () -> pressed.add(WearId.STAR_NECKLACE));
        WearCard crown = new WearCard(WearId.CROWN_NECKLACE, PetKind.CAT, 3, false, () -> pressed.add(WearId.CROWN_NECKLACE));
        assertEquals(List.of("Lv.5 해금", false, false, "레벨 5가 되면 열려요"),
                List.of(star.getText(), star.open, star.isEnabled(), star.getToolTipText()));
        assertEquals(List.of("Lv.10 해금", false, false, "레벨 10이 되면 열려요"),
                List.of(crown.getText(), crown.open, crown.isEnabled(), crown.getToolTipText()));
        star.doClick(0);
        crown.doClick(0);
        assertEquals(List.of(), pressed);
        // 같은 레벨에서 열린 리본 목걸이(레벨 3)는 누를 수 있다.
        new WearCard(WearId.RIBBON_NECKLACE, PetKind.CAT, 3, false, () -> pressed.add(WearId.RIBBON_NECKLACE)).doClick(0);
        assertEquals(List.of(WearId.RIBBON_NECKLACE), pressed);
    }

    /** 59x116 카드(최소 창의 카드 칸)를 그려 카드 안 왼쪽(7, 60)의 바탕색. 테두리, 그림, 글은 닿지 않는다. */
    static int fill(WearCard c) {
        return Snap.paint(c, 59, 116).getRGB(7, 60);
    }

    /** 입혀 보는 카드는 연민트, 열린 카드는 흰 바탕, 잠긴 카드는 회색 바탕이다. 그려도 멈추지 않는다(그림 비교는 하지 않는다). */
    @Test
    void eDress4CardFill() {
        Runnable none = () -> { };
        assertEquals(List.of(Theme.MINT_PALE.getRGB(), Theme.CARD_TOP.getRGB(), Theme.SURFACE_MUTED.getRGB()),
                List.of(fill(new WearCard(WearId.BASIC_NECKLACE, PetKind.CAT, 1, true, none)), fill(new WearCard(WearId.SCARF, PetKind.CAT, 2, false, none)),
                        fill(new WearCard(WearId.CAPE, PetKind.CAT, 2, false, none))));
    }

    /** design-system.md 11절: 장신구 카드와 동물 카드는 누르는 동안 카드 전체가 줄고(248x262 동물 카드는 약 0.985) 동작은 놓을 때 한 번이다. */
    @Test
    void cardsShrinkWhilePressed() {
        try (PressClock clock = new PressClock()) {
            List<WearId> pressed = new ArrayList<>();
            WearCard ribbon = new WearCard(WearId.RIBBON_NECKLACE, PetKind.CAT, 3, false, () -> pressed.add(WearId.RIBBON_NECKLACE));
            PickCard pick = new PickCard("", PetKind.CAT, false, "");
            PressClock.hold(ribbon);
            PressClock.hold(pick);
            clock.at(80);
            assertEquals(1, Press.of(ribbon).value(), 1e-9);
            assertEquals(0.985, Press.of(pick).scale(PickCard.W, PickCard.H), 1e-3);
            assertEquals(List.of(), pressed);
            ribbon.getModel().setPressed(false);
            assertEquals(List.of(WearId.RIBBON_NECKLACE), pressed);
        }
    }
}
