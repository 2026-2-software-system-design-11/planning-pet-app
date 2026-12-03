package planningpet.home.model;

import planningpet.usage.model.Event;

/** 홈의 사용 기록(docs/data/events-f.md). */
public final class HomeEvents {
    private HomeEvents() {
    }

    /** 날짜를 고른 길. */
    public enum Via { CELL, TODAY }

    public static Event chipPicked(int minutes) {
        return Event.of("quick_chip_picked").with("minutes", minutes);
    }

    /** 빠른 추가 칸에 쓰던 글이 끝난 길. CLOSED는 앱을 끝낸 것이다. */
    public enum Outcome { SUBMITTED, CLEARED, LEFT_SCREEN, HIDDEN, CLOSED }

    /** len은 글자 수이고 지웠으면 가장 길었을 때의 것이다. */
    public static Event composeEnded(Outcome outcome, int len, long seconds) {
        return Event.of("quick_compose_ended").with("outcome", outcome).with("text_len", len).with("seconds", seconds);
    }

    /** 홈 목록의 거르기. */
    public enum Filter { ALL, UNDONE, DUE_SOON }

    /** 거르기를 바꾼 길. AUTO는 앱이 전체로 돌린 것이다(D-144). */
    public enum By { CLICK, AUTO }

    public static Event filterChanged(Filter filter, By via, int rows) {
        return Event.of("list_filter_changed").with("filter", filter).with("via", via).with("visible_rows", rows);
    }

    /** days는 오늘부터의 날짜 차이고 지난 날이 음수다. */
    public static Event datePicked(Via via, long days) {
        return Event.of("date_picked").with("via", via).with("days_from_today", days);
    }

    /** delta는 이전 달이 -1, 다음 달이 1이다. */
    public static Event monthMoved(int delta) {
        return Event.of("calendar_month_moved").with("delta", delta);
    }
}
