package planningpet.home.model;

import java.util.List;
import planningpet.schedule.model.FieldError;
import planningpet.schedule.model.Parsed;
import planningpet.schedule.model.ScheduleParser;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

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

    /** 빠른 추가를 누른 결과. BLANK는 빈칸뿐인 글이다. */
    public enum Result { ADDED, INVALID, OVERLAP_CANCEL, SAVE_FAILED, BLANK }

    public enum SubmitVia { ENTER, BUTTON }

    /** 친 글의 꼴. 글은 받지 않는다. seconds는 쓰기 시작한 뒤의 초이고 쓰는 중이 아니면 null이다. */
    public record Typing(int len, boolean url, boolean digit, Long seconds) {
    }

    /** draft는 넣으려던 초안, warned는 지금보다 전이라고 알렸는가, added는 넣은 첫 일정(없으면 null), wrong은 막힌 칸이다. */
    public static Event submitted(Result result, SubmitVia via, ScheduleParser.Reading read, int chip, TaskDraft draft, boolean warned,
            Typing typing, Task added, List<FieldError> wrong) {
        Parsed p = read.parsed();
        Event e = Event.of("quick_add_submitted").with("result", result).with("via", via).with("read_date", p.date() != null)
                .with("read_time", p.start() != null).with("read_minutes", p.minutes() != null).with("read_due", p.dueDate() != null)
                .with("read_repeat", p.repeat() != null).with("unread_reason", read.why()).with("chip_minutes", chip)
                .with("minutes_used", draft.durationMinutes()).with("past_warned", warned).with("text_len", typing.len())
                .with("has_url", typing.url()).with("has_digit", typing.digit())
                .with("task_ref", added == null ? null : Ref.task(added.getId()));
        if (!wrong.isEmpty()) {
            FieldError.Id first = wrong.get(0).id();
            e = e.with("field", first.field).with("message_id", first).with("error_count", wrong.size());
        }
        return typing.seconds() == null ? e : e.with("compose_seconds", typing.seconds());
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
