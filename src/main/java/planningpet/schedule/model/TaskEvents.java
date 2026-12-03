package planningpet.schedule.model;

import java.time.temporal.ChronoUnit;
import java.util.List;
import planningpet.app.model.AppData;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 일정을 넣은 것의 사용 기록(docs/data/events-c.md). 저장한 뒤에 부르고 data는 저장한 값이다. */
public final class TaskEvents {
    private TaskEvents() {
    }

    /** 바꾼 길. */
    public enum Via { QUICK_ADD, DIALOG }

    /** 바꾼 길과 그 창의 값, 연 길과 자리. 모르는 것은 null이다. */
    public record Way(Via via, Ref ref, DialogEvents.By by) {
        public Way(Via via) {
            this(via, null, null);
        }

        private Event on(Event e) {
            return e.with("via", via).with("dialog_ref", ref);
        }
    }

    private enum How { NONE, DAILY, WEEKLY }

    /** added는 날짜 순의 사본이다. */
    public static Event added(AppData data, Way way, TaskDraft draft, List<Task> added) {
        Task first = added.get(0);
        Repeat repeat = draft.repeat();
        Event e = way.on(ref(data, "task_added", first)).with("from", way.by == null ? null : way.by.from())
                .with("kind", first.getKind()).with("category", first.getCategory())
                .with("date_offset_days", ChronoUnit.DAYS.between(data.today(), first.getDate()))
                .with("has_time", first.timed()).with("minutes", first.getDurationMinutes()).with("is_period", first.period())
                .with("repeat", repeat == null ? How.NONE : repeat.daily() ? How.DAILY : How.WEEKLY)
                .with("weekday_count", repeat == null || repeat.daily() ? 0 : repeat.days().size())
                .with("copies", added.size()).with("has_memo", !first.getMemo().isBlank());
        if (first.timed()) {
            e = e.with("start_minute", first.startMinute());
        }
        return first.period() ? e.with("due_offset_days", ChronoUnit.DAYS.between(data.today(), first.getDueDate())) : e;
    }

    private static Event ref(AppData data, String name, Task t) {
        return Event.of(name).with("task_ref", Ref.task(t.getId())).with("series_ref", Ref.series(t.getSeriesId()))
                .with("is_sample", data.getSampleIds().contains(t.getId()));
    }
}
