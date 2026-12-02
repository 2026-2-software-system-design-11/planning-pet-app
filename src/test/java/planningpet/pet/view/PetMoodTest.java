package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;

/** 표정의 상황 세기(D-127, 06 35번). */
class PetMoodTest {
    private final Bubble bubble = new Bubble();

    /** T-FACE-7: 레벨이 오른 펫만 그 말이 말풍선에 있는 동안 반짝 눈이다. */
    @Test
    void tFace7LevelUpWhileLineShows() {
        AppData data = Apps.data("2026-11-18T12:00");
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        PetMood m = new PetMood(data, bubble);
        data.pet(PetKind.CAT).setExp(130);
        bubble.say("잘했어! 레벨이 올랐어. 이제 Lv.3");
        data.changed();
        assertEquals(PetFace.LEVEL_UP, m.pick(PetKind.CAT, false));
        assertNull(m.pick(PetKind.DOG, false));
        bubble.say("잘했어! +10P");
        data.changed();
        assertNull(m.pick(PetKind.CAT, false));
    }
}
