package planningpet.app.model;

import java.io.IOException;
import planningpet.usage.model.Event;
import planningpet.usage.model.SaveNames;

/** 저장의 기록(docs/data/events-g.md). */
public final class SaveEvents {
    private SaveEvents() {
    }

    /** 저장하지 못해 되돌렸다. 예외의 글은 적지 않는다. */
    public static Event failed(String what, IOException cause) {
        SaveFailure known = cause instanceof SaveFailure f ? f : new SaveFailure(SaveFailure.Kind.OTHER, 0, cause);
        return Event.of("save_failed").with("what", SaveNames.of(what)).with("error_kind", known.kind()).with("wait_ms", known.waitMillis());
    }
}
