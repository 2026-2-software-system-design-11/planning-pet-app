package planningpet.pet.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalTime;
import org.junit.jupiter.api.Test;

/** 06 35번 표정 고르기(D-127). 오늘은 11-18이다. */
class PetFaceTest {
    private static final LocalTime NOON = LocalTime.of(12, 0), TWO = LocalTime.of(2, 0);

    private static String pick(boolean levelUp, boolean worry, boolean curious, LocalTime time, boolean allDone) {
        return PetFace.pick(new PetFace.Cue(levelUp, worry, curious, time, allDone));
    }

    /** T-FACE-1: 반짝 눈, 걱정, 졸림, 편안, 궁금 순으로 앞의 것이다. */
    @Test
    void tFace1Order() {
        assertEquals(PetFace.LEVEL_UP, pick(true, true, false, NOON, false));
        assertEquals(PetFace.WORRY, pick(false, true, false, TWO, false));
        assertEquals(PetFace.SLEEP, pick(false, false, false, TWO, true));
        assertEquals(PetFace.RELAXED, pick(false, false, true, NOON, true));
        assertEquals(PetFace.CURIOUS, pick(false, false, true, NOON, false));
        assertNull(pick(false, false, false, NOON, false));
    }

    /** T-FACE-2: 졸림은 0시부터 4시 전까지다. */
    @Test
    void tFace2Sleepy() {
        assertNull(pick(false, false, false, LocalTime.of(23, 59), false));
        assertEquals(PetFace.SLEEP, pick(false, false, false, LocalTime.MIDNIGHT, false));
        assertEquals(PetFace.SLEEP, pick(false, false, false, LocalTime.of(3, 59), false));
        assertNull(pick(false, false, false, LocalTime.of(4, 0), false));
    }
}
