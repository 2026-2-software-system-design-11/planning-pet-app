package planningpet.schedule.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import planningpet.common.model.Words;
import planningpet.schedule.model.Covered.Column;

/** 덮은 칸의 되돌리기(06 4번, D-148). 저장한 값 그대로인 칸만 다른 앱의 값으로 돌린다. */
final class CoveredUndo {
    final Covered covered;
    /** 시각 고치기 창이 옮긴 날은 시작 시각과 함께 다닌다(S426). */
    private final boolean withDay;
    /** 저장할 때 이미 끝낸 일인가(S547). */
    private final boolean wasDone;
    private final Map<Column, Object> saved;
    /** 저장할 때 시간표의 자리. 그때 그 자리에 있던 일과 겹치면 묻지 않는다(S429). */
    private final Map<String, Object> places = new HashMap<>();

    /** 저장한 바로 뒤에 만든다. */
    CoveredUndo(Covered covered, boolean timeOnly, Task task, TaskBook book) {
        this.covered = covered;
        withDay = timeOnly && !covered.other().date().equals(covered.mine().date());
        wasDone = task.isDone();
        saved = values(task);
        book.getTasks().stream().filter(Task::timed).forEach(t -> places.put(t.getId(), place(t)));
    }

    /** 덮은 칸의 지금 값과 끝냈는가. */
    record Now(Map<Column, Object> values, boolean done) {
    }

    /** 지워졌으면 null이다. */
    Now now(TaskBook book) {
        Task t = book.find(covered.id());
        return t == null ? null : new Now(values(t), t.isDone());
    }

    /** 이 앱의 변경이 덮은 칸을 바꾸거나 끝내거나 지웠는가(S417). 다른 앱이 지운 일을 되살렸으면 저장한 값과 견준다. */
    boolean touched(Now before, Now after) {
        if (before == null) {
            return after != null && !after.values().equals(saved);
        }
        return after == null || !before.values().equals(after.values()) || after.done() && !before.done();
    }

    /** 되돌린 값(되돌리지 않으면 null)과 남은 것을 알리는 글(없으면 null). */
    record Plan(Task next, String text) {
    }

    Plan plan(TaskBook book) {
        Task t = book.find(covered.id());
        if (t == null || t.isDone() && !wasDone) {
            return new Plan(null, kept(t == null ? "지워서" : "끝내서"));
        }
        Map<Column, Object> now = values(t);
        Set<Column> changed = EnumSet.copyOf(covered.columns());
        changed.removeIf(c -> Objects.equals(now.get(c), saved.get(c)));
        Set<Column> back = EnumSet.copyOf(covered.columns());
        back.removeAll(changed);
        if (back.isEmpty()) {
            return new Plan(null, kept(changedTo(TaskDraft.of(t, book.today()))));
        }
        Set<Column> fit = EnumSet.copyOf(back);
        Task next = back(t, fit, book);
        if (wrong(next, book, e -> e.field().equals("마감"))) {
            fit = EnumSet.copyOf(back);
            fit.removeAll(EnumSet.of(Column.DATE, Column.DUE));
            next = back(t, fit, book);
        }
        if (wrong(next, book, e -> e.message().equals(TaskDraft.END_PROBLEM))) {
            return new Plan(null, "끝이 다음 날 04:00을 넘어 되돌리지 않았어요");
        } else if (!fit.equals(back)) {
            return new Plan(fit.isEmpty() ? null : next, "기간이 바뀌어 되돌리지 않았어요");
        }
        String names = changed.stream().map(covered::name).collect(Collectors.joining(", "));
        return new Plan(next, changed.isEmpty() ? null
                : "그 사이 다른 창에서 바꾼 " + names + Words.josa(names, "은", "는") + " 되돌리지 않았어요");
    }

    /** 되돌리면 새로 겹치는 일. 저장할 때 그 자리에 있던 일과 지금 이미 겹치는 일은 묻지 않는다(S429, S554). */
    Overlap overlap(TaskBook book) {
        Task next = plan(book).next();
        Task t = book.find(covered.id());
        return next == null || !next.timed() ? null : book.overlapOn(next.getDate(), next.startMinute(), next.getDurationMinutes(), t,
                o -> !place(o).equals(places.get(o.getId())) && !meets(t, o));
    }

    private static boolean wrong(Task next, TaskBook book, Predicate<FieldError> e) {
        return TaskDraft.of(next, book.today()).validate().stream().anyMatch(e);
    }

    private static String kept(String why) {
        return "그 사이 다른 창에서 " + why + " 되돌리지 않았어요";
    }

    /** 한 칸이면 다른 앱이 또 바꾼 값(S416). 적을 값이 없거나 여러 칸이면 값을 적지 않는다. */
    private String changedTo(TaskDraft t) {
        Column c = covered.columns().iterator().next();
        String now = Covered.value(c, t);
        boolean said = covered.columns().size() == 1 && now != null && !now.equals(Covered.value(c, covered.mine()));
        return said ? now + Words.ro(now) + " 바꿔서" : "바꿔서";
    }

    /** columns를 되돌린 값. 되돌릴 시각의 날이 기간 밖이면 columns에서 시작 시각을 뺀다(S298). */
    private Task back(Task now, Set<Column> columns, TaskBook book) {
        Task t = now.copy();
        TaskDraft to = covered.other();
        for (Column c : EnumSet.copyOf(columns)) {
            switch (c) {
                case TITLE -> t.setTitle(to.title());
                case CATEGORY -> t.setCategory(to.category());
                case DATE -> date(t, to.date());
                case DUE -> t.setDueDate(to.dueDate());
                case START -> {
                    if (!start(t, to, book)) {
                        columns.remove(c);
                    }
                }
                case MINUTES -> t.setDurationMinutes(to.durationMinutes());
            }
        }
        if (t.period() && !t.timed() && (columns.contains(Column.DATE) || columns.contains(Column.DUE))) {
            t.setDate(t.getStartDay()); // 수정 창의 저장과 같다.
        }
        return t;
    }

    private static void date(Task t, LocalDate day) {
        if (t.period()) {
            t.setStartDay(day);
        } else {
            t.setDate(day);
        }
    }

    /** 기간 할 일의 놓인 날은 시각과 함께 다닌다. 그날이 기간 밖이면 거짓이고 그대로다. */
    private boolean start(Task t, TaskDraft to, TaskBook book) {
        LocalDate day = to.placed() != null ? to.placed() : to.date();
        if (to.startTime() != null && t.period() && (day.isBefore(t.getStartDay()) || day.isAfter(t.getDueDate()))) {
            return false;
        }
        t.setStart(to.startTime(), to.nextDay());
        if (t.period() && !t.timed()) {
            t.setDate(book.untimedDay(t));
        } else if (t.period() || withDay) {
            t.setDate(day);
        }
        return true;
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
            case START -> Arrays.asList(t.getStartTime(), t.isNextDay(), t.timed() && (withDay || t.period()) ? t.getDate() : null);
            case MINUTES -> t.getDurationMinutes();
        };
    }

    private static Object place(Task t) {
        return List.of(t.getDate(), t.startMinute(), t.getDurationMinutes());
    }

    private static boolean meets(Task a, Task b) {
        return a.timed() && at(a) < at(b) + b.getDurationMinutes() && at(b) < at(a) + a.getDurationMinutes();
    }

    private static long at(Task t) {
        return t.getDate().toEpochDay() * Task.DAY + t.startMinute();
    }
}
