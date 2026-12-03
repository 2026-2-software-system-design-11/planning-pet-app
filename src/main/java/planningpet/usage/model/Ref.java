package planningpet.usage.model;

import java.util.Objects;
import java.util.UUID;

/** 일정과 묶음의 가명이 될 값. 파일에는 해시만 쓴다(D-160). toString은 id를 보이지 않는다. */
public record Ref(Kind kind, String id) {
    public enum Kind { TASK, SERIES, DIALOG, BATCH }

    public Ref {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(id);
    }

    public static Ref task(String id) {
        return new Ref(Kind.TASK, id);
    }

    /** id가 null이면 null이다. */
    public static Ref series(String id) {
        return id == null ? null : new Ref(Kind.SERIES, id);
    }

    /** 창과 묶음의 새 값. */
    public static Ref fresh(Kind kind) {
        return new Ref(kind, UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return "Ref[" + kind + "]";
    }
}
