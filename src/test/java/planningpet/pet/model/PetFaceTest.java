package planningpet.pet.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.model.Apps;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;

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

    /** T-FACE-3: 지난 보통 할 일과 마감이 지난 기간 할 일만 걱정한다. */
    @Test
    void tFace3Overdue() {
        assertTrue(PetFace.overdue(task("a", d(17)).task(), d(18)));
        assertTrue(PetFace.overdue(task("b", d(15)).period(d(15), d(17)).task(), d(18)));
        assertFalse(PetFace.overdue(task("c", d(17)).series("s", Repeat.DAILY).task(), d(18)));
        assertFalse(PetFace.overdue(task("d", d(17)).done(d(17)).task(), d(18)));
        assertFalse(PetFace.overdue(task("e", d(17)).at("10:00").period(d(16), d(20)).task(), d(18)));
        assertFalse(PetFace.overdue(task("f", d(17)).kind(Kind.FIXED).task(), d(18)));
        assertFalse(PetFace.overdue(task("g", d(18)).task(), d(18)));
    }

    /** T-FACE-4: 브리핑 뒤 3초 안이고 걱정할 일이 있을 때만이다. */
    @Test
    void tFace4WorryThreeSeconds() {
        List<Task> late = List.of(task("a", d(17)).task());
        assertTrue(PetFace.worry(0, late, d(18)));
        assertTrue(PetFace.worry(2.9, late, d(18)));
        assertFalse(PetFace.worry(3, late, d(18)));
        assertFalse(PetFace.worry(0, List.of(task("a", d(17)).done(d(18)).task()), d(18)));
    }

    /** T-FACE-5: 오늘 할 일이 하나 이상이고 모두 끝냈을 때다. */
    @Test
    void tFace5AllDone() {
        assertTrue(PetFace.allDone(Apps.data("2026-11-18T12:00", task("a", d(18)).done(d(18)).task(),
                task("b", d(18)).done(d(18)).task()).getBook(), d(18)));
        assertFalse(PetFace.allDone(Apps.data("2026-11-18T12:00", task("a", d(18)).done(d(18)).task(),
                task("b", d(18)).task()).getBook(), d(18)));
        assertFalse(PetFace.allDone(Apps.data("2026-11-18T12:00").getBook(), d(18)));
    }

    /** T-FACE-6: 입은 말 길이만큼 0.25초마다 talk_o부터 오가고, 움직임 줄이기이면 내내 talk_o다. */
    @Test
    void tFace6Mouth() {
        String twenty = "가".repeat(20);
        assertEquals(1, PetFace.talkSeconds("가".repeat(5)), 1e-9);
        assertEquals(1.6, PetFace.talkSeconds(twenty), 1e-9);
        assertEquals(3, PetFace.talkSeconds("가".repeat(50)), 1e-9);
        assertTrue(PetFace.mouthOpen(0, twenty, false));
        assertFalse(PetFace.mouthOpen(0.3, twenty, false));
        assertTrue(PetFace.mouthOpen(0.5, twenty, false));
        assertFalse(PetFace.mouthOpen(1.7, twenty, false));
        assertTrue(PetFace.mouthOpen(0.3, twenty, true));
    }
}
