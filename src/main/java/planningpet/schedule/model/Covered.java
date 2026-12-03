package planningpet.schedule.model;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import planningpet.common.model.Words;

/** 일정 입력 창과 시각 고치기 창의 저장이 덮은 칸(06 4번, D-148). id는 할 일, other는 다른 앱의 값, mine은 저장한 값이다. */
public record Covered(String id, Set<Column> columns, TaskDraft other, TaskDraft mine) {
    public enum Column { TITLE, CATEGORY, DATE, DUE, START, MINUTES }

    /** 저장이 덮은 칸, 없거나 메모도 덮었으면 null이다. draft는 창의 값, latest는 다른 앱의 값, saved는 저장한 값이다. */
    static Covered of(String id, TaskDraft opened, TaskDraft draft, TaskDraft latest, TaskDraft saved) {
        if (covers(TaskDraft::memo, opened, draft, latest, saved)) {
            return null;
        }
        // 시각 고치기 창의 날짜는 시작 시각과 함께 다닌다. 기간을 켜거나 끈 쪽이 있으면 날짜와 마감의 뜻이 달라 견주지 않는다.
        boolean days = !draft.timeOnly() && (latest.dueDate() == null) == (saved.dueDate() == null);
        Set<Column> columns = EnumSet.noneOf(Column.class);
        for (Column c : Column.values()) {
            boolean covered = switch (c) {
                case TITLE -> covers(TaskDraft::title, opened, draft, latest, saved);
                case CATEGORY -> covers(TaskDraft::category, opened, draft, latest, saved);
                case DATE -> days && covers(TaskDraft::date, opened, draft, latest, saved);
                case DUE -> days && covers(TaskDraft::dueDate, opened, draft, latest, saved);
                case START -> start(opened, draft, latest, saved);
                case MINUTES -> covers(TaskDraft::durationMinutes, opened, draft, latest, saved);
            };
            if (covered) {
                columns.add(c);
            }
        }
        return columns.isEmpty() ? null : new Covered(id, columns, latest, saved);
    }

    /** 짧은 글. 한 칸이면 문장 하나, 여러 칸이면 칸마다 한 줄이다. */
    public List<String> lines() {
        if (columns.size() > 1) {
            return columns.stream().map(c -> {
                String theirs = Objects.requireNonNullElse(value(c, other), "없음");
                String ours = Objects.requireNonNullElse(value(c, mine), "없음");
                return name(c) + ": " + theirs + Words.josa(theirs, "을", "를") + " " + ours + Words.ro(ours);
            }).toList();
        }
        Column c = columns.iterator().next();
        String theirs = value(c, other);
        String ours = value(c, mine);
        return List.of("다른 창에서 " + (theirs == null ? "시각을 뺀 것" : theirs + Words.ro(theirs) + " 바꾼 것")
                + (ours == null ? "의 시각을 뺐어요" : "을 " + ours + Words.ro(ours) + " 바꿨어요"));
    }

    /** 되돌리는 단추의 글. */
    public String button() {
        String theirs = value(columns.iterator().next(), other);
        return columns.size() > 1 ? "되돌리기" : (theirs == null ? "시각 없이" : theirs + Words.ro(theirs)) + " 되돌리기";
    }

    String name(Column c) {
        return switch (c) {
            case TITLE -> "제목";
            case CATEGORY -> "유형";
            case DATE -> mine.dueDate() == null ? "날짜" : "시작일";
            case DUE -> "마감";
            case START -> "시작 시각";
            case MINUTES -> "걸리는 시간";
        };
    }

    /** 글에 적는 값. 시각이나 마감이 없으면 null이다. */
    static String value(Column c, TaskDraft d) {
        return switch (c) {
            case TITLE -> d.title();
            case CATEGORY -> d.category().label();
            case DATE -> day(d.date());
            case DUE -> day(d.dueDate());
            case START -> d.startTime() == null ? null : (d.nextDay() ? "다음 날 " : "") + Task.hhmm(d.startMinute());
            case MINUTES -> d.durationMinutes() + "분";
        };
    }

    private static String day(LocalDate d) {
        return d == null ? null : d.getMonthValue() + "월 " + d.getDayOfMonth() + "일";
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
