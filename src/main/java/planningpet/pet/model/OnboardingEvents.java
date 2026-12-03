package planningpet.pet.model;

import planningpet.usage.model.Event;

/** 반려동물 고르기 창의 사용 기록(docs/data/events-a.md). */
public final class OnboardingEvents {
    private OnboardingEvents() {
    }

    /** 고르기 창이 뜬 까닭. */
    public enum Reason { FIRST_RUN, START_OVER, REOPENED }

    public enum Outcome { START, EXAMPLES, CLOSED, SAVE_FAILED, OTHER_APP_FIRST }

    /** 화면의 크기는 배율로 나눈 값이다. */
    public static Event shown(Reason reason, int screenW, int screenH, int scalePct) {
        return Event.of("onboarding_shown").with("reason", reason).with("screen_w", screenW).with("screen_h", screenH)
                .with("scale_pct", scalePct);
    }

    /** kind는 골라 둔 카드이고 named는 이름 칸에 글이 있는가이다. */
    public static Event finished(Outcome outcome, PetKind kind, boolean named, long seconds) {
        return Event.of("onboarding_finished").with("outcome", outcome).with("pet_kind", kind).with("name_given", named)
                .with("seconds", seconds);
    }
}
