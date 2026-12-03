package planningpet.schedule.model;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** 일정 입력 창과 시각 고치기 창의 저장이 덮은 칸(06 4번, D-148). id는 할 일, other는 다른 앱의 값, mine은 저장한 값이다. */
public record Covered(String id, Set<Column> columns, TaskDraft other, TaskDraft mine) {
    public enum Column { TITLE, START, MINUTES }

    /** 저장이 덮은 칸, 알리기로 정한 모음이 아니면 null이다. draft는 창의 값, latest는 다른 앱의 값, saved는 저장한 값이다. */
    static Covered of(String id, TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft saved) {
        // 시각 고치기 창의 날짜는 시작 시각과 함께 다닌다.
        boolean days = !draft.timeOnly() && (covers(TaskDraft::date, opened, draft, latest, saved)
                || covers(TaskDraft::dueDate, opened, draft, latest, saved));
        if (days || covers(TaskDraft::category, opened, draft, latest, saved) || covers(TaskDraft::memo, opened, draft, latest, saved)) {
            return null;
        }
        Set<Column> columns = EnumSet.noneOf(Column.class);
        if (covers(TaskDraft::title, opened, draft, latest, saved)) {
            columns.add(Column.TITLE);
        }
        if (start(opened, draft, latest, saved)) {
            columns.add(Column.START);
        }
        if (covers(TaskDraft::durationMinutes, opened, draft, latest, saved)) {
            columns.add(Column.MINUTES);
        }
        boolean cleared = columns.contains(Column.START) && (latest.startTime() == null || saved.startTime() == null);
        boolean told = columns.size() > 1 || columns.contains(Column.START);
        return told && !cleared ? new Covered(id, columns, latest, saved) : null;
    }

    /** 시작 시각을 덮었는가. 기간 할 일의 창은 시작 칸이 빈 채 열리므로 최신 값은 놓여 있던 시각과 견준다. 기간을 켜 없어진 시각은 세지 않는다. */
    private static boolean start(TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft saved) {
        Integer first = opened.dueDate() == null ? opened.startMinute() : opened.seen();
        boolean periodOn = opened.dueDate() == null
                && Stream.of(draft, latest).anyMatch(d -> d.dueDate() != null && d.startTime() == null);
        return !periodOn && !Objects.equals(draft.startMinute(), opened.startMinute()) && !Objects.equals(latest.startMinute(), first)
                && !Objects.equals(saved.startMinute(), latest.startMinute());
    }

    /** 창의 값과 최신 값이 저마다 창을 열 때의 값과 다르고 저장한 값이 최신 값과 다른가. */
    private static boolean covers(Function<TaskDraft, Object> of, TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft saved) {
        Object first = of.apply(opened);
        return !Objects.equals(of.apply(draft), first) && !Objects.equals(of.apply(latest), first)
                && !Objects.equals(of.apply(saved), of.apply(latest));
    }
}
