package planningpet.schedule.model;

import planningpet.app.model.AppData;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 끌어 놓기와 되돌리기의 사용 기록(docs/data/events-d.md). */
public final class PlaceEvents {
    private PlaceEvents() {
    }

    /** 끌기가 끝난 까닭. PULLED_UP은 04:00까지 끝나게 앱이 앞으로 당겨 놓은 것이다. */
    public enum Outcome {
        PLACED, PULLED_UP, OUTSIDE, ESCAPED, PAST_DAY, OUT_OF_PERIOD, PAST_DUE, GONE, DONE, OVERLAP_CANCEL, SCOPE_CANCEL, SAVE_FAILED
    }

    /** 단추가 있는 짧은 글. */
    public enum Note { COVERED, PLACE_UNDO }

    /** seconds는 끌기 시작부터 손을 놓거나 그만둘 때까지다. */
    public static Event ended(AppData data, Task t, Outcome outcome, long seconds) {
        return TaskEvents.ref(data, "task_drag_ended", t).with("outcome", outcome).with("is_period", t.period())
                .with("is_series", t.getSeriesId() != null).with("drag_seconds", seconds);
    }

    /** id는 놓은 일, undone은 돌린 일정의 수, seconds는 놓은 뒤의 초다. */
    public static Event undone(String id, int undone, long seconds) {
        return Event.of("place_undone").with("task_ref", Ref.task(id)).with("undone_count", undone).with("seconds_after", seconds);
    }

    /** again은 되돌릴 때 새 겹침을 물었는가이다. */
    public static Event coveredUndone(TaskDiff.Edit edit, boolean again) {
        return Event.of("covered_undone").with("task_ref", Ref.task(edit.after().getId()))
                .with("count", TaskEvents.changed(edit.before(), edit.after()).size()).with("overlap_again", again);
    }

    public static Event acted(Note kind) {
        return Event.of("note_acted").with("kind", kind);
    }
}
