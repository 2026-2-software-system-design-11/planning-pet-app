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

    /** days는 오늘부터의 날짜 차이고 지난 날이 음수다. */
    public static Event datePicked(Via via, long days) {
        return Event.of("date_picked").with("via", via).with("days_from_today", days);
    }

    /** delta는 이전 달이 -1, 다음 달이 1이다. */
    public static Event monthMoved(int delta) {
        return Event.of("calendar_month_moved").with("delta", delta);
    }
}
