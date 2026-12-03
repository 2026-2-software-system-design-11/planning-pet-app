package planningpet.schedule.model;

/** 일정 입력 창과 시각 고치기 창의 사용 기록(docs/data/events-c.md, events-d.md). */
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
}
