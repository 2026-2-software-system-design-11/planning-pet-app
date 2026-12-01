package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Pill;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.home.view.PetCard;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.Slot;

/**
 * #715: 캐릭터 창에서 장신구를 입혀 적용하면 펫이 그려지는 곳이 모두 그 장신구를 그리고, 벗겨 적용하면 모두 벗는다. 장신구 자리의
 * 픽셀을 밀짚모자 색(PetPaintBase.STRAW) 수로 본다. 기준 그림과 맞추지 않는다(docs/porting/pet-art.md 8절).
 */
@ExtendWith(ThemeOn.class)
class WearEverywhereTest {
    final AppData data = Apps.data("2026-11-18T10:00");
    final AppController app = new AppController(data, new MemoryStore(), e -> { });
    final PetController pets = new PetController(data, app);
    final CharacterScreen character = new CharacterScreen(data, pets);
    final PetCard home = new PetCard(data, new Bubble(), () -> { });
    final RoomView room = new RoomView(data, new Bubble());
    final PetScreen panel = new PetScreen(data, app, pets);

    {
        // 앱에서는 Main이 window.watch(room::refresh)로 건다.
        data.onChange(panel::refresh);
    }

    /** 곳마다 밀짚모자 색 픽셀 수: 캐릭터 창 큰 펫, 홈 펫 카드, 나의 방 방, 펫 패널 초상, 펫 칩 얼굴. */
    List<Long> straw() {
        Snap.layOut(panel, 804, 700);
        Pill chip = (Pill) panel.chips.getComponent(0);
        chip.showIcon(true);
        return List.of(count(Snap.paint(character.stage, 500, 400)), count(Snap.paint(home, 360, 240)),
                count(Snap.paint(room, 600, 360)), count(Snap.paint(panel.portrait, 104, 104)),
                count(Snap.paint(chip, chip.getPreferredSize().width, chip.getPreferredSize().height)));
    }

    /** 밀짚모자 색에 채널마다 12 안으로 가까운 불투명 픽셀 수. 펫 칩은 얼굴 그림을 줄여 그려 색이 조금 섞인다. */
    static long count(BufferedImage img) {
        Color s = PetPaintBase.STRAW;
        return Arrays.stream(Snap.pixels(img)).mapToObj(p -> new Color(p, true)).filter(c -> c.getAlpha() == 255
                && Math.abs(c.getRed() - s.getRed()) <= 12 && Math.abs(c.getGreen() - s.getGreen()) <= 12
                && Math.abs(c.getBlue() - s.getBlue()) <= 12).count();
    }

    /** 캐릭터 창을 꾸미기 탭으로 열어 모자 칸 첫 카드(밀짚모자)를 눌러 입히거나 벗기고 꾸미기 적용을 누른다. */
    void toggleHatAndApply() {
        character.opened(true);
        character.slotButtons[Slot.HAT.ordinal()].doClick(0);
        ((WearCard) character.wears.getComponent(0)).doClick(0);
        character.apply.doClick(0);
    }

    @Test
    void appliedWearShowsEverywhereAndTakingOffClearsEverywhere() {
        data.activePet().setExp(130);
        app.change("레벨 3", () -> { });
        List<Long> bare = straw();
        toggleHatAndApply();
        List<Long> worn = straw();
        for (int i = 0; i < bare.size(); i++) {
            assertTrue(worn.get(i) > bare.get(i), i + "번 곳이 입힌 밀짚모자를 그리지 않음 " + bare + " " + worn);
        }
        toggleHatAndApply();
        assertEquals(bare, straw(), "벗긴 뒤");
    }
}
