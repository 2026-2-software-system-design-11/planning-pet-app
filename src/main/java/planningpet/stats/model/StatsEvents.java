package planningpet.stats.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import planningpet.usage.model.Event;

/** 통계의 사용 기록(docs/data/events-f.md). */
public final class StatsEvents {
    private StatsEvents() {
    }

    public enum Action { WEEK, MONTH, PREV, NEXT }

    /** period는 누른 뒤의 기간이다. 오늘이 든 같은 종류 기간과의 차를 적고 지난 기간이 음수다. */
    public static Event periodChanged(Action action, Period period, LocalDate today, DayOfWeek first) {
        LocalDate now = period.monthly() ? Period.month(today).from() : Period.week(today, first).from();
        ChronoUnit unit = period.monthly() ? ChronoUnit.MONTHS : ChronoUnit.WEEKS;
        return Event.of("stats_period_changed").with("action", action).with("periods_from_now", unit.between(now, period.from()));
    }

    public static Event chartHovered() {
        return Event.of("chart_hovered");
    }
}
