package planningpet.app.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.function.Predicate;
import planningpet.common.model.Rules;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;
import planningpet.schedule.model.DayPlan;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.WeekRow;
import planningpet.shop.model.ItemId;
import planningpet.usage.model.Event;

/** 하루에 한 번의 상태(docs/data/events-b.md). 수, 참거짓, 정해진 값뿐이다. */
public final class StateEvents {
    public enum Trigger { FIRST_OPEN, DAY_ROLL, MISSED_SAVE }

    private StateEvents() {
    }

    /** 저장한 data의 상태. 고른 펫이 있어야 한다. view는 앱 창이 없으면 null이다. */
    public static Event snapshot(AppData data, Trigger trigger, WindowEvents.View view) {
        LocalDate today = data.today();
        PetState active = data.activePet();
        LocalDate tour = data.getTourDay();
        Event e = tasks(data, today, Event.of("state_snapshot").with("trigger", trigger)).with("points", data.getPoints())
                .with("streak", data.getStreak()).with("level_active", Level.of(active.getExp()).getLevel())
                .with("active_kind", active.getKind()).with("worn_count", active.getWear().size())
                .with("owned_items", data.getOwnedItems().size()).with("placed_items", data.getPlacedItems().size())
                .with("catalog_size", ItemId.values().length).with("samples_left", Examples.samples(data).size())
                .with("tour_day_set", tour != null).with("calendar_fixed", data.isCalendarFixed())
                .with("list_click", data.isListClickTime()).with("reduce_motion", data.isReduceMotion())
                .with("week_start", data.getWeekStart());
        for (PetState pet : data.getPets()) {
            e = e.with(pet.getKind() == PetKind.CAT ? "exp_cat" : "exp_dog", pet.getExp());
        }
        if (!today.equals(data.getRewardCountDay())) {
            e = e.with("reward_count_yesterday", today.minusDays(1).equals(data.getRewardCountDay()) ? data.getRewardCount() : 0);
        }
        e = tour == null ? e : e.with("tour_days", ChronoUnit.DAYS.between(tour, today));
        return view == null ? e : e.with("win_w", view.width()).with("win_h", view.height());
    }

    private static Event tasks(AppData data, LocalDate today, Event e) {
        DayPlan plan = data.getBook().dayPlan(today);
        LocalDate week = Rules.weekStart(today, data.getWeekStart());
        return e.with("tasks_total", data.getBook().getTasks().size()).with("today_tasks", plan.timed().size())
                .with("today_done", plan.timed().stream().filter(Task::isDone).count())
                .with("today_untimed", plan.dueToday().size() + plan.untimed().size() + plan.period().size())
                .with("past_undone", count(data, t -> t.getKind() == Kind.TASK && !t.isDone() && !t.pastCopy(today) && t.countDay().isBefore(today)))
                .with("period_open", count(data, t -> t.period() && !t.isDone()))
                .with("untimed_week", data.getBook().untimedOfWeek(week).stream().map(WeekRow::task).distinct().count())
                .with("fixed_week", count(data, t -> t.getKind() == Kind.FIXED && !t.getDate().isBefore(week) && t.getDate().isBefore(week.plusDays(7))));
    }

    private static long count(AppData data, Predicate<Task> which) {
        return data.getBook().getTasks().stream().filter(which).count();
    }
}
