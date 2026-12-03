package planningpet.schedule.model;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** 일정 입력 창의 저장이 덮은 칸(06 4번, D-148). id는 할 일, other는 다른 앱의 값, mine은 저장한 값이다. */
public record Covered(String id, Set<Column> columns, TaskDraft other, TaskDraft mine) {
    public enum Column { TITLE, START, MINUTES }

    /** 저장이 덮은 칸, 알리기로 정한 모음이 아니면 null이다. draft는 창의 값, merged는 최신 값 latest와 합쳐 저장한 값이다. */
    static Covered of(String id, TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft merged) {
        boolean period = Stream.of(opened, draft, latest).anyMatch(d -> d.dueDate() != null);
        if (draft.timeOnly() || merged == draft || period || covers(TaskDraft::category, opened, draft, latest, merged)
                || covers(TaskDraft::date, opened, draft, latest, merged) || covers(TaskDraft::memo, opened, draft, latest, merged)) {
            return null;
        }
        Set<Column> columns = EnumSet.noneOf(Column.class);
        if (covers(TaskDraft::title, opened, draft, latest, merged) && !merged.title().strip().equals(latest.title())) {
            columns.add(Column.TITLE);
        }
        if (covers(TaskDraft::startMinute, opened, draft, latest, merged)) {
            columns.add(Column.START);
        }
        if (covers(TaskDraft::durationMinutes, opened, draft, latest, merged)) {
            columns.add(Column.MINUTES);
        }
        boolean cleared = columns.contains(Column.START) && (latest.startTime() == null || merged.startTime() == null);
        boolean told = columns.size() > 1 || columns.contains(Column.START);
        return told && !cleared ? new Covered(id, columns, latest, merged) : null;
    }

    /** 창의 값과 최신 값이 저마다 창을 열 때의 값과 다르고 저장한 값이 최신 값과 다른가. */
    private static boolean covers(Function<TaskDraft, Object> of, TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft merged) {
        Object first = of.apply(opened);
        return !Objects.equals(of.apply(draft), first) && !Objects.equals(of.apply(latest), first)
                && !Objects.equals(of.apply(merged), of.apply(latest));
    }
}
