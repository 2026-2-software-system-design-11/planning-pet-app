package planningpet.usage.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** 일정과 묶음의 가명이 될 값(D-160). */
class RefTest {
    @Test
    void keepsKindAndId() {
        assertEquals(new Ref(Ref.Kind.TASK, "t1"), Ref.task("t1"));
        assertEquals(new Ref(Ref.Kind.SERIES, "s1"), Ref.series("s1"));
        assertNull(Ref.series(null));
    }

    @Test
    void textHidesTheId() {
        assertFalse(Ref.task("t1").toString().contains("t1"));
        assertFalse(Event.of("x").with("ref", Ref.task("t1")).props().toString().contains("t1"));
    }

    @Test
    void freshValuesDiffer() {
        assertEquals(Ref.Kind.BATCH, Ref.fresh(Ref.Kind.BATCH).kind());
        assertNotEquals(Ref.fresh(Ref.Kind.DIALOG), Ref.fresh(Ref.Kind.DIALOG));
    }
}
