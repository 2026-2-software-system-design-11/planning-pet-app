package planningpet.schedule.model;

import java.util.List;
import java.util.Map;
import java.util.Set;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 일정 입력 창과 시각 고치기 창의 사용 기록(docs/data/events-c.md, events-d.md). ref는 창 하나의 값이다. */
public final class DialogEvents {
    private DialogEvents() {
    }

    /** 창을 연 길. 단축키와 추가 단추, 줄의 연필과 휴지통(지우기), 두 번 누르기, 메뉴, 시각 알약과 시계 단추, 줄 누름(설정 "목록 누르기")이다. */
    public enum From { HOME_BUTTON, SCHEDULE_BUTTON, SHORTCUT, PENCIL, TRASH, DOUBLE_CLICK, MENU, HOME_PILL, SCHEDULE_CLOCK, ROW_CLICK }

    /** 창을 연 길과 그 일정이 보인 자리. 추가 창이면 place가 null이다. */
    public record By(From from, ListPlace place) {
    }

    /** 창이 닫힌 길. APP_CLOSE는 다른 앱이 처음부터 시작해 앱이 닫은 것이다. */
    public enum Outcome { SAVED, CLEARED, DELETED, CANCEL, ESC, WINDOW_CLOSE, APP_CLOSE }

    /** 칸이 있는 자리. */
    public enum Place { QUICK_ADD, TASK_DIALOG, TIME_EDITOR }

    /** 칸을 읽은 결과. */
    private enum Result { SAME, ADJUSTED, REJECTED }

    /** 저장을 누른 press번째에 뜬 빨간 글 하나. 빠른 추가면 ref가 null이다. merged는 다른 앱의 값과 합친 뒤에 뜬 것인가. */
    public static Event error(Ref ref, Place place, FieldError e, int press, boolean merged) {
        return Event.of("form_error_shown").with("dialog_ref", ref).with("place", place).with("field", e.id().field)
                .with("message_id", e.id()).with("press_no", press).with("after_merge", merged);
    }

    /** 칸에 친 글을 읽은 것. */
    public static Event typed(Place place, FormField field, Typed.Read r) {
        return Event.of("typed_value_read").with("place", place).with("field", field)
                .with("result", r.rejected() ? Result.REJECTED : r.notice() == null ? Result.SAME : Result.ADJUSTED)
                .with("reason", r.why()).with("moved_day", r.days() > 0);
    }

    /** task는 고치는 일정이고 추가 창이면 null이다. draft는 열 때의 칸의 값이다. */
    public static Event taskOpened(Ref ref, By by, Task task, TaskDraft draft, boolean sample) {
        return Event.of("task_dialog_opened").with("dialog_ref", ref).with("mode", task == null ? Mode.ADD : Mode.EDIT)
                .with("from", by.from()).with("place", by.place()).with("kind", draft.kind())
                .with("is_series", task != null && task.getSeriesId() != null).with("is_period", draft.dueDate() != null).with("is_sample", sample);
    }

    /** errors는 빨간 글이 뜬 칸, changed는 열 때와 다른 칸과 앱이 맞춘 것인가이다. draft는 닫힐 때의 칸의 값이다. */
    public static Event taskClosed(Ref ref, Outcome outcome, int presses, Set<FormField> errors, boolean blockedTyped,
            Map<FormField, Boolean> changed, TaskDraft draft, long seconds) {
        return Event.of("task_dialog_closed").with("dialog_ref", ref).with("outcome", outcome).with("save_presses", presses)
                .with("error_fields", errors).with("blocked_typed", blockedTyped).with("changed_fields", only(changed, false))
                .with("auto_fields", only(changed, true)).with("kind", draft.kind()).with("is_period", draft.dueDate() != null)
                .with("repeat", draft.repeat() == null ? How.NONE : draft.repeat().daily() ? How.DAILY : How.WEEKLY).with("seconds", seconds);
    }

    private enum Mode { ADD, EDIT }

    private enum How { NONE, DAILY, WEEKLY }

    private static List<FormField> only(Map<FormField, Boolean> changed, boolean byApp) {
        return changed.keySet().stream().filter(f -> changed.get(f) == byApp).toList();
    }

    public static Event timeOpened(Ref ref, By by, Task t) {
        return Event.of("time_editor_opened").with("dialog_ref", ref).with("from", by.from()).with("place", by.place())
                .with("kind", t.getKind()).with("has_time", t.timed()).with("is_period", t.period());
    }

    public static Event timeClosed(Ref ref, Outcome outcome, int presses, boolean errorSeen, boolean typedRejected, long seconds) {
        return Event.of("time_editor_closed").with("dialog_ref", ref).with("outcome", outcome).with("save_presses", presses)
                .with("error_seen", errorSeen).with("typed_rejected", typedRejected).with("seconds", seconds);
    }
}
