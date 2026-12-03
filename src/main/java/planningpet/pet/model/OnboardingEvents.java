package planningpet.pet.model;

import planningpet.usage.model.Event;

/** 반려동물 고르기 창의 사용 기록(docs/data/events-a.md). */
public final class OnboardingEvents {
    private OnboardingEvents() {
    }

    /** 고르기 창이 뜬 까닭. */
    public enum Reason { FIRST_RUN, START_OVER, REOPENED }

    /** 화면의 크기는 배율로 나눈 값이다. */
    public static Event shown(Reason reason, int screenW, int screenH, int scalePct) {
        return Event.of("onboarding_shown").with("reason", reason).with("screen_w", screenW).with("screen_h", screenH)
                .with("scale_pct", scalePct);
    }
}
