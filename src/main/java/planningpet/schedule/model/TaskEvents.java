package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import planningpet.app.model.AppData;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 일정을 넣고 고치고 지운 것의 사용 기록(docs/data/events-c.md, events-d.md). 저장한 뒤에 부르고 data는 저장한 값이다. */
public final class TaskEvents {
    private TaskEvents() {
    }

    /** 바꾼 길. CLEAR_TIME은 시각 빼기, UNDO는 끌어 놓기의 되돌리기, COVERED는 덮은 칸의 되돌리기다. */
    public enum Via { QUICK_ADD, DIALOG, TIME_EDITOR, CLEAR_TIME, DRAG, UNDO, COVERED, AUTO_PLACE, ROW_TRASH, MENU }

    /** 바꾼 길과 그 창이나 자동 배치 묶음의 값, 연 길과 자리. 모르는 것은 null이다. */
    public record Way(Via via, Ref ref, DialogEvents.By by) {
        public Way(Via via) {
            this(via, null, null);
        }

        /** 줄의 휴지통이나 메뉴에서 지운 것. */
        public static Way delete(DialogEvents.By by) {
            return new Way(by.from() == DialogEvents.From.MENU ? Via.MENU : Via.ROW_TRASH, null, by);
        }

        private Event on(Event e) {
            return e.with("via", via).with(ref != null && ref.kind() == Ref.Kind.BATCH ? "batch_ref" : "dialog_ref", ref);
        }
    }

    private enum How { NONE, DAILY, WEEKLY }

    /** 반복 범위. prompt_answered의 답과 같은 이름이다. */
    private enum Scope { ONLY_THIS, FOLLOWING }

    /** 반복 사본이 아니거나 범위를 모르면 null이다. */
    private static Scope scope(Task t, Enum<?> scope) {
        if (t.getSeriesId() == null || scope == null) {
            return null;
        }
        return scope == EditScope.ONLY_THIS || scope == DeleteScope.ONLY_THIS ? Scope.ONLY_THIS : Scope.FOLLOWING;
    }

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

    /** id의 일을 고친 것 하나. id의 일이 바뀌지 않았으면 바뀐 첫 일이다. scope는 반복 사본일 때만 적는다. diff는 비지 않았다. */
    public static Event updated(AppData data, Way way, EditScope scope, TaskDiff diff, String id) {
        Task back = diff.added().stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
        TaskDiff.Edit edit = diff.edited().stream().filter(x -> x.after().getId().equals(id)).findFirst()
                .orElse(back != null || diff.edited().isEmpty() ? null : diff.edited().get(0));
        Task before = edit == null ? null : edit.before();
        Task after = edit == null ? diff.added().get(0) : edit.after();
        Event e = way.on(ref(data, "task_updated", after)).with("scope", scope(after, scope))
                .with("series_affected", diff.edited().size()).with("revived", before == null)
                .with("changed", before == null ? List.<FormField>of() : changed(before, after)).with("kind", after.getKind())
                .with("category", after.getCategory()).with("is_period", after.period()).with("minutes_after", after.getDurationMinutes());
        if (after.timed()) {
            e = e.with("start_after", after.startMinute());
        }
        if (after.timed() || !after.period()) {
            e = e.with("date_after", after.getDate());
        }
        if (before == null) {
            return e;
        }
        e = e.with("date_shift_days", ChronoUnit.DAYS.between(before.getDate(), after.getDate()));
        if (before.timed() && after.timed()) {
            e = e.with("start_shift_minutes", after.startMinute() - before.startMinute());
        }
        return before.period() && after.period() ? e.with("due_shift_days", ChronoUnit.DAYS.between(before.getDueDate(), after.getDueDate())) : e;
    }

    /** removed는 지운 사본이고 비지 않았다. id의 일이 없으면 첫 일이다. */
    public static Event deleted(AppData data, Way way, DeleteScope scope, List<Task> removed, String id) {
        Task t = removed.stream().filter(x -> x.getId().equals(id)).findFirst().orElse(removed.get(0));
        LocalDate today = data.today();
        Event e = way.on(ref(data, "task_deleted", t)).with("place", way.by == null ? null : way.by.place())
                .with("scope", scope(t, scope)).with("deleted_count", removed.size()).with("was_done", t.isDone())
                .with("had_reward", t.getRewardPoints() > 0).with("kind", t.getKind()).with("minutes", t.getDurationMinutes())
                .with("is_period", t.period());
        return t.timed() || !t.period() ? e.with("date_offset_days", ChronoUnit.DAYS.between(today, t.getDate())) : e;
    }

    static Event ref(AppData data, String name, Task t) {
        return Event.of(name).with("task_ref", Ref.task(t.getId())).with("series_ref", Ref.series(t.getSeriesId()))
                .with("is_sample", data.getSampleIds().contains(t.getId()));
    }

    static List<FormField> changed(Task a, Task b) {
        List<FormField> out = new ArrayList<>();
        put(out, FormField.TITLE, a.getTitle(), b.getTitle());
        put(out, FormField.CATEGORY, a.getCategory(), b.getCategory());
        put(out, FormField.DATE, List.of(a.getDate(), Objects.toString(a.getStartDay())), List.of(b.getDate(), Objects.toString(b.getStartDay())));
        put(out, FormField.PERIOD, a.period(), b.period());
        put(out, FormField.DUE, a.getDueDate(), b.getDueDate());
        put(out, FormField.START, a.timed() ? a.startMinute() : null, b.timed() ? b.startMinute() : null);
        put(out, FormField.MINUTES, a.getDurationMinutes(), b.getDurationMinutes());
        put(out, FormField.MEMO, a.getMemo(), b.getMemo());
        return out;
    }

    private static void put(List<FormField> out, FormField field, Object a, Object b) {
        if (!Objects.equals(a, b)) {
            out.add(field);
        }
    }
}
