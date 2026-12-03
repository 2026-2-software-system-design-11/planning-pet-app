package planningpet.reward.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Stream;
import planningpet.app.model.AppData;
import planningpet.schedule.model.DayPlan;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 끝내기, 체크 풀기, 출석의 사용 기록(docs/data/events-d.md, events-e.md). 저장한 뒤에 부르고 data는 저장한 값이다. */
public final class RewardEvents {
    private RewardEvents() {
    }

    /** reward는 펫이 없으면 null이다(S533). filter는 홈의 거르기이고 홈 목록이 아니면 null이다. */
    public static Event completed(AppData data, Task task, ListPlace list, Enum<?> filter, RewardResult reward) {
        LocalDate today = data.today();
        boolean dated = !task.period() || task.timed();
        Event e = ref(data, task, "task_completed", list).with("kind", task.getKind()).with("category", task.getCategory())
                .with("is_period", task.period()).with("is_series", task.getSeriesId() != null)
                .with("minutes", task.getDurationMinutes()).with("rewarded", reward != null && reward.points() > 0)
                .with("points", reward == null ? 0 : reward.points()).with("balance_after", data.getPoints())
                .with("reward_count_today", today.equals(data.getRewardCountDay()) ? data.getRewardCount() : 0)
                .with("pet_kind", task.getRewardPet()).with("today_left", left(data.getBook().dayPlan(today))).with("filter", filter);
        if (dated) {
            e = e.with("date_offset_days", ChronoUnit.DAYS.between(today, task.getDate()));
        }
        if (task.period()) {
            e = e.with("due_offset_days", ChronoUnit.DAYS.between(today, task.getDueDate()));
        }
        if (task.timed()) {
            e = e.with("minutes_from_planned_end", ChronoUnit.MINUTES.between(
                    task.getDate().atStartOfDay().plusMinutes(task.startMinute() + task.getDurationMinutes()), data.now()));
        }
        return reward == null ? e : e.with("level_after", reward.after().getLevel()).with("level_up", reward.levelUp())
                .with("stage_up", reward.stageUp());
    }

    /** seconds는 같은 실행에서 끝낸 뒤의 초이고 이 실행에서 끝낸 일이 아니면 null이다. */
    public static Event uncompleted(AppData data, Task task, ListPlace list, Uncompleted made, Long seconds) {
        Event e = ref(data, task, "task_uncompleted", list).with("points_back", made.points()).with("balance_after", data.getPoints())
                .with("level_down", made.levelAfter() < made.levelBefore()).with("same_day", data.today().equals(made.doneDay()));
        return seconds == null ? e : e.with("seconds_since_done", seconds);
    }

    /** screen은 머리 카드가 있는 화면이다. */
    public static Event attended(AppData data, Enum<?> screen, int points) {
        return Event.of("attended").with("screen", screen).with("points", points).with("balance_after", data.getPoints());
    }

    private static Event ref(AppData data, Task task, String name, ListPlace list) {
        return Event.of(name).with("task_ref", Ref.task(task.getId())).with("series_ref", Ref.series(task.getSeriesId()))
                .with("is_sample", data.getSampleIds().contains(task.getId())).with("list", list);
    }

    /** 오늘 목록에 남은 체크할 일의 수. 기간 안에 할 일은 세지 않는다(펫이 세는 수와 같다). */
    private static long left(DayPlan plan) {
        return Stream.of(plan.dueToday(), plan.timed(), plan.untimed()).flatMap(List::stream).filter(t -> !t.isDone()).count();
    }
}
