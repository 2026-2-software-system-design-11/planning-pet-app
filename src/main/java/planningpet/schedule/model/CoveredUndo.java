package planningpet.schedule.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import planningpet.schedule.model.Covered.Column;

/** 덮은 칸의 되돌리기(06 4번, D-148). 저장한 값 그대로인 칸만 다른 앱의 값으로 돌린다. */
final class CoveredUndo {
    final Covered covered;
    private final Map<Column, Object> saved;

    /** 저장한 바로 뒤에 만든다. */
    CoveredUndo(Covered covered, Task task) {
        this.covered = covered;
        saved = values(task);
    }

    /** 되돌린 값(되돌리지 않으면 null)과 남은 것을 알리는 글(없으면 null). */
    record Plan(Task next, String text) {
    }

    Plan plan(TaskBook book) {
        Task t = book.find(covered.id());
        if (t == null || t.isDone()) {
            return new Plan(null, null);
        }
        Map<Column, Object> now = values(t);
        Set<Column> changed = EnumSet.copyOf(covered.columns());
        changed.removeIf(c -> Objects.equals(now.get(c), saved.get(c)));
        Set<Column> back = EnumSet.copyOf(covered.columns());
        back.removeAll(changed);
        if (back.isEmpty()) {
            return new Plan(null, null);
        }
        Task next = t.copy();
        back(next, back);
        if (!TaskDraft.of(next, book.today()).validate().isEmpty()) {
            return new Plan(null, null);
        }
        return new Plan(next, null);
    }

    private void back(Task t, Set<Column> columns) {
        TaskDraft to = covered.other();
        for (Column c : columns) {
            switch (c) {
                case TITLE -> t.setTitle(to.title());
                case CATEGORY -> t.setCategory(to.category());
                case DATE -> date(t, to.date());
                case DUE -> t.setDueDate(to.dueDate());
                case START -> t.setStart(to.startTime(), to.nextDay());
                case MINUTES -> t.setDurationMinutes(to.durationMinutes());
            }
        }
        if (t.period() && !t.timed() && (columns.contains(Column.DATE) || columns.contains(Column.DUE))) {
            t.setDate(t.getStartDay()); // 수정 창의 저장과 같다.
        }
    }

    private static void date(Task t, LocalDate day) {
        if (t.period()) {
            t.setStartDay(day);
        } else {
            t.setDate(day);
        }
    }

    private Map<Column, Object> values(Task t) {
        Map<Column, Object> out = new EnumMap<>(Column.class);
        covered.columns().forEach(c -> out.put(c, value(c, t)));
        return out;
    }

    private Object value(Column c, Task t) {
        return switch (c) {
            case TITLE -> t.getTitle();
            case CATEGORY -> t.getCategory();
            case DATE -> List.of(t.period(), t.period() ? t.getStartDay() : t.getDate());
            case DUE -> t.getDueDate();
            case START -> Arrays.asList(t.getStartTime(), t.isNextDay());
            case MINUTES -> t.getDurationMinutes();
        };
    }
}
