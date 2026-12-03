package planningpet.schedule.model;

import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 일정 입력 창과 시각 고치기 창의 사용 기록(docs/data/events-c.md, events-d.md). ref는 창 하나의 값이다. */
public final class DialogEvents {
    private DialogEvents() {
    }

    /** 창을 연 길. 단축키와 추가 단추, 줄의 연필, 두 번 누르기, 메뉴, 시각 알약과 시계 단추, 줄 누름(설정 "목록 누르기")이다. */
    public enum From { HOME_BUTTON, SCHEDULE_BUTTON, SHORTCUT, PENCIL, DOUBLE_CLICK, MENU, HOME_PILL, SCHEDULE_CLOCK, ROW_CLICK }

    /** 창을 연 길과 그 일정이 보인 자리. 추가 창이면 place가 null이다. */
    public record By(From from, ListPlace place) {
    }

    /** 창이 닫힌 길. APP_CLOSE는 다른 앱이 처음부터 시작해 앱이 닫은 것이다. */
    public enum Outcome { SAVED, CLEARED, DELETED, CANCEL, ESC, WINDOW_CLOSE, APP_CLOSE }

    public static Event timeOpened(Ref ref, By by, Task t) {
        return Event.of("time_editor_opened").with("dialog_ref", ref).with("from", by.from()).with("place", by.place())
                .with("kind", t.getKind()).with("has_time", t.timed()).with("is_period", t.period());
    }

    public static Event timeClosed(Ref ref, Outcome outcome, int presses, boolean errorSeen, boolean typedRejected, long seconds) {
        return Event.of("time_editor_closed").with("dialog_ref", ref).with("outcome", outcome).with("save_presses", presses)
                .with("error_seen", errorSeen).with("typed_rejected", typedRejected).with("seconds", seconds);
    }
}
