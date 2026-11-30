package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.Motion;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;

/**
 * #721 펫이 그려지는 곳의 숨쉬기(design-system.md 11절, motion-spec 11.5절 BR). 가짜 시계의 Motion을 넘기고, 펫 시각은 그림이 아니라
 * 그리는 쪽이 PetArt에 넘기는 값으로 본다. 보임과 타이머는 BreathTest가 본다.
 */
class PetBreathTest {
    final long[] now = {0};
    final Motion m = new Motion(() -> now[0], false);
    final AppData data = Apps.data("2026-11-18T10:00");

    /** BR-1: 나의 방의 펫이 앱의 시계 t로 숨쉬고, 둘이면 두 번째 펫(강아지)은 1.1초 늦다. 미리보기 방은 펫이 없어 걸지 않는다. */
    @Test
    void br1RoomPetsFollowClock() {
        RoomView room = new RoomView(data, new Bubble());
        RoomView preview = new RoomView(data);
        room.motion(m);
        preview.motion(m);
        now[0] = 1_300_000_000L;
        assertEquals(List.of(1.3, 1.3, 0.0), List.of(room.petT(0, 1), room.petT(0, 2), preview.petT(0, 1)));
        assertEquals(2.4, room.petT(1, 2), 1e-9);
    }

    /** 방이 다시 그리는 곳은 두 펫의 발을 품은 펫 둘레이고 방 전체가 아니다(motion-spec 8.3절). */
    @Test
    void roomRepaintsAroundPets() {
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        RoomView room = new RoomView(data, new Bubble());
        room.setSize(800, 400);
        Rectangle f = room.frame();
        Rectangle area = room.breathArea();
        for (int i = 0; i < 2; i++) {
            Rectangle at = room.spot(i, 2, f);
            assertTrue(area.contains(f.x + at.x, f.y + at.y - at.width / 2), area + " " + at);
        }
        assertTrue(area.width < 400 && area.height < 400, area.toString());
    }

    /** BR-1, BR-6: 펫 패널 초상과 캐릭터 창 큰 펫이 시계의 t로 숨쉰다. 캐릭터 창에서 시계가 다시 그리는 것은 큰 펫 무대뿐이라 자세 칸은 멈춘 그림이다. */
    @Test
    void br1PortraitAndCharacterStage() {
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        PetScreen panel = new PetScreen(data, app, new PetController(data, app));
        CharacterDialog dialog = new CharacterDialog(data, new PetController(data, app));
        panel.motion(m);
        dialog.motion(m);
        dialog.screen.breath.use(m, () -> true);
        try (Input.Dirty d = Input.dirty()) {
            now[0] = 1_300_000_000L;
            m.tick();
            assertEquals(List.of(1.3, 1.3), List.of(panel.portraitBreath.t(), dialog.screen.breath.t()));
            assertEquals(List.of(dialog.screen.stage), d.who());
        }
    }

    /** BR-5: 움직임 줄이기이면 데려오기 창의 펫은 시계를 만들지 않아 튀지도 숨쉬지도 않는다(motion-spec 9.2절). 고르기 창(PickCard)은 그대로다. */
    @Test
    void br5ReducedAdoptStill() {
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        PetScreen panel = new PetScreen(data, app, new PetController(data, app));
        List<AdoptDialog> opened = new ArrayList<>();
        panel.showAdopt = (d, pane) -> opened.add(d);
        panel.openAdopt();
        panel.motion(new Motion(() -> now[0], true));
        panel.openAdopt();
        AdoptDialog.Stage s = opened.get(1).stage;
        s.addNotify();
        try {
            assertEquals(List.of(false, true, true, 0.0, 99.0), List.of(opened.get(0).stage.still, s.still, s.clock == null, s.t, s.since));
        } finally {
            s.removeNotify();
        }
    }
}
