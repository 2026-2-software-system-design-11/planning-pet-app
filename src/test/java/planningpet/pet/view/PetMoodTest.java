package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Motion;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;

/** 표정의 상황 세기(D-127, 06 35번). 움직임 시계는 손으로 옮긴다. */
class PetMoodTest {
    private final long[] now = {0};
    private final Bubble bubble = new Bubble();

    @AfterEach
    void off() {
        PetMood.use(null);
    }

    private PetMood mood(AppData data) {
        PetMood m = new PetMood(data, bubble, new Motion(() -> now[0], false));
        PetMood.use(m);
        return m;
    }

    /** T-FACE-7: 레벨이 오른 펫만 그 말이 말풍선에 있는 동안 반짝 눈이다. */
    @Test
    void tFace7LevelUpWhileLineShows() {
        AppData data = Apps.data("2026-11-18T12:00");
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        PetMood m = mood(data);
        data.pet(PetKind.CAT).setExp(130);
        bubble.say("잘했어! 레벨이 올랐어. 이제 Lv.3");
        data.changed();
        assertEquals(PetFace.LEVEL_UP, PetMood.face(PetKind.CAT, false));
        assertNull(m.pick(PetKind.DOG, false));
        bubble.say("잘했어! +10P");
        data.changed();
        assertNull(m.pick(PetKind.CAT, false));
    }

    /** 그날 처음 열면 지난 일이 있을 때 3초 걱정하고, 새 말은 말 길이만큼 입이 움직인다. */
    @Test
    void briefingWorriesThreeSecondsAndTalks() {
        AppData data = Apps.data("2026-11-18T12:00", task("빨래", d(17)).task());
        PetMood m = mood(data);
        data.setLastOpenDay(d(18));
        bubble.say("오늘은 할 일이 없어.");
        data.changed();
        assertEquals(PetFace.WORRY, m.pick(PetKind.CAT, true));
        assertTrue(PetMood.talk());
        now[0] = 3_000_000_000L;
        assertEquals(PetFace.CURIOUS, m.pick(PetKind.CAT, true));
        assertNull(m.pick(PetKind.CAT, false));
        assertFalse(PetMood.talk());
    }

    /** T-FACE-9: 단계가 오르면 1초 동안 옛 단계 그림이 커지며 반짝이고 끝에서 새 단계다. 움직임 줄이기이면 없다. */
    @Test
    void tFace9StageFlash() {
        AppData data = Apps.data("2026-11-18T12:00");
        mood(data);
        data.pet(PetKind.CAT).setExp(240); // 레벨 4, 단계 2
        data.changed();
        now[0] = 500_000_000L;
        assertEquals(0.5, PetMood.flash(PetKind.CAT), 1e-9);
        assertEquals(1, PetMood.flashFrom());
        now[0] = 1_000_000_000L;
        assertEquals(-1, PetMood.flash(PetKind.CAT));
        PetMood.use(new PetMood(data, bubble, new Motion(() -> now[0], true)));
        data.pet(PetKind.CAT).setExp(750); // 레벨 7, 단계 3
        data.changed();
        assertEquals(-1, PetMood.flash(PetKind.CAT));
    }
}
