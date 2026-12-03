package planningpet.app.model;

import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 묻는 창의 사용 기록(docs/data/events-f.md). */
public final class PromptEvents {
    private PromptEvents() {
    }

    public enum Prompt { BUY, LEAVE_WEAR, RENAME, OVERLAP, SCOPE_EDIT, DELETE, SCOPE_DELETE, SCOPE_CLEAR, SAMPLES }

    /** 창의 단추. 단추 없이 닫으면 CLOSED다. */
    public enum Answer { YES, ONLY_THIS, FOLLOWING, DISCARD, CANCEL, CLOSED }

    /** item은 사려던 아이템이고 다른 물음이면 null이다. dialog는 물은 일정 창이고 없으면 null이다. */
    public static Event answered(Prompt prompt, Answer answer, long seconds, Enum<?> item, Ref dialog) {
        return Event.of("prompt_answered").with("prompt", prompt).with("answer", answer).with("seconds", seconds).with("item", item)
                .with("dialog_ref", dialog);
    }
}
