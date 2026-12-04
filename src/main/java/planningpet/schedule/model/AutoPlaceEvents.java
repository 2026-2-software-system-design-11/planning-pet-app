package planningpet.schedule.model;

import java.util.List;
import java.util.Set;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 자동 배치의 사용 기록(docs/data/events-d.md). batch는 누름 하나의 값이다. */
public final class AutoPlaceEvents {
    private AutoPlaceEvents() {
    }

    /** 고민이 멈춘 까닭. */
    public enum Cause { SCREEN, WINDOW, WEEK, DATA }

    /** 결과 창이 닫힌 길. */
    public enum Outcome { APPLIED, CANCEL, WINDOW_CLOSE, SAVE_FAILED, GONE, APP_CLOSE }

    /** thinking은 결과 창 앞에 고민 동작을 시작하는가이다. */
    public static Event pressed(Ref batch, Placement plan, long calcMs, long weeks, boolean thinking) {
        return Event.of("auto_place_pressed").with("batch_ref", batch).with("targets", plan.count())
                .with("plan_placed", plan.placed().size()).with("plan_unplaced", plan.unplaced().size())
                .with("calc_ms", calcMs).with("weeks_from_now", weeks).with("thinking", thinking);
    }

    public static Event stopped(Cause cause, long thinkMs) {
        return Event.of("auto_place_stopped").with("cause", cause).with("think_ms", thinkMs);
    }

    public static Event shown(Ref batch, Placement plan, long waitMs) {
        return counts("auto_place_shown", batch, plan).with("wait_ms", waitMs);
    }

    /** plan은 마지막 안이고 why는 그 안에서 놓지 못한 일의 까닭이다. 까닭은 일마다 하나와 종류마다의 수로 적는다. */
    public static Event closed(Ref batch, Outcome outcome, Placement plan, List<AutoPlacer.Why> why, Set<Placement.Gone> gone,
            int replans, long seconds) {
        Event e = counts("auto_place_closed", batch, plan).with("outcome", outcome).with("unplaced_reasons", why)
                .with("gone_reasons", outcome == Outcome.GONE ? gone : null).with("replan_count", replans).with("seconds", seconds);
        for (AutoPlacer.Why kind : AutoPlacer.Why.values()) {
            String key = switch (kind) {
                case DAY_FULL -> "unplaced_day_full";
                case BEFORE_DUE_FULL -> "unplaced_before_due_full";
                case THIS_WEEK_FULL -> "unplaced_this_week_full";
                case TWO_WEEKS_FULL -> "unplaced_two_weeks_full";
            };
            e = e.with(key, why.stream().filter(kind::equals).count());
        }
        return e;
    }

    private static Event counts(String name, Ref batch, Placement plan) {
        return Event.of(name).with("batch_ref", batch).with("placed", plan.placed().size())
                .with("unplaced", plan.unplaced().size());
    }
}
