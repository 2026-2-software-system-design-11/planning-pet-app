package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import planningpet.common.model.AppDay;
import planningpet.schedule.model.Placement.Gone;

/** 06 18번. 시각 없는 할 일을 보이는 주의 빈 시간에 놓는 안을 만든다. 저장하지 않는다. */
public final class AutoPlacer {
    /** 줄의 시작이 지난 지 이 시간이 안 되었으면 적용할 때 어긋난 것으로 보지 않는다(D-143). */
    static final int GRACE_MINUTES = 5;

    private AutoPlacer() {
    }

    /** 대상을 하나씩 놓을 수 있는 날의 이른 날부터 보며 처음으로 비는 자리에 둔다. 오늘은 지금의 앱 날짜다(D-15). */
    public static Placement place(TaskBook book, LocalDate weekStart, LocalDateTime now) {
        LocalDate today = AppDay.of(now);
        LocalDateTime earliest = earliest(now);
        List<Placement.Placed> placed = new ArrayList<>();
        List<Task> unplaced = new ArrayList<>();
        for (Task t : targets(book, weekStart, today)) {
            days(t, weekStart, today).stream()
                    .map(day -> slot(book, t, day, placed, earliest, today))
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresentOrElse(placed::add, () -> unplaced.add(t));
        }
        return new Placement(placed, unplaced, weekStart, today);
    }

    /** 06 18번 적용할 때 다시 보기(D-139). 안의 줄이 최신 값 book과 지금 now로 모두 그대로 놓을 수 있는가. */
    public static boolean fits(Placement p, TaskBook book, LocalDateTime now) {
        return p.placed().stream().allMatch(x -> fits(x, p.weekStart(), book, now));
    }

    private static boolean fits(Placement.Placed x, LocalDate weekStart, TaskBook book, LocalDateTime now) {
        LocalDate today = AppDay.of(now);
        Task t = book.find(x.task().getId());
        if (t == null || t.isDone() || !Placement.Was.of(t).equals(x.was()) || !days(t, weekStart, today).contains(x.day())
                || !now.isBefore(x.day().atTime(x.start()).plusMinutes(GRACE_MINUTES))) {
            return false;
        }
        int from = x.start().getHour() * 60 + x.start().getMinute();
        return book.getTasks().stream().noneMatch(o -> o.onTimetable(today) && o.getDate().equals(x.day())
                && from < o.endMinute() && o.startMinute() < from + t.getDurationMinutes());
    }

    /** 다시 계산해 대상이 없을 때 안 p에 있던 일(놓지 못한 일도)의 까닭을 모두 모은다(D-139). */
    public static Set<Gone> gone(Placement p, TaskBook book, LocalDateTime now) {
        Set<Gone> out = EnumSet.noneOf(Gone.class);
        Stream.concat(p.placed().stream().map(Placement.Placed::task), p.unplaced().stream()).map(t -> gone(book.find(t.getId()), p, AppDay.of(now)))
                .forEach(out::add);
        return out;
    }

    /** 놓을 일이 없어 닫은 까닭의 짧은 글(D-150). 둘까지는 까닭을 지움, 끝냄, 시각 정함, 날짜 바꿈의 차례로 적는다. 까닭이 없으면 null. */
    public static String goneText(Set<Gone> gone) {
        if (gone.isEmpty()) {
            return null;
        }
        List<Gone> why = Stream.of(Gone.values()).filter(gone::contains).toList();
        return (gone.contains(Gone.DAY) ? "날이 바뀌어" : "다른 창에서 " + (why.size() > 2 ? "바뀌어"
                : (why.size() == 2 ? why(why.get(0), true) : "") + why(why.get(why.size() - 1), false))) + " 놓을 할 일이 없어요";
    }

    /** 까닭 하나의 말. or면 뒤의 까닭과 잇는 꼴이다. MOVED는 늘 마지막이라 잇지 않는다. */
    private static String why(Gone g, boolean or) {
        return switch (g) {
            case DELETED -> or ? "지우거나 " : "지워서";
            case DONE -> or ? "끝내거나 " : "끝내서";
            case TIMED -> or ? "시각을 정하거나 " : "시각을 정해서";
            default -> "날짜를 바꿔서";
        };
    }

    private static Gone gone(Task t, Placement p, LocalDate today) {
        return t == null ? Gone.DELETED : t.isDone() ? Gone.DONE : t.onTimetable(today) ? Gone.TIMED
                : days(t, p.weekStart(), p.today()).isEmpty() ? Gone.MOVED : Gone.DAY;
    }

    /** 놓지 못한 까닭의 종류(D-76): 그날, 마감까지, 이번 주(다음 주에는 자리가 있다), 이번 주와 다음 주의 빈 시간이 모자라다. */
    public enum Why { DAY_FULL, BEFORE_DUE_FULL, THIS_WEEK_FULL, TWO_WEEKS_FULL }

    /**
     * 놓지 못한 까닭(D-76). 마감이 보이는 주의 마지막 날보다 뒤인 기간 할 일은 다음 주에 놓을 자리가 있는지 본다(D-94). 그 밖은
     * 기간 할 일이면 마감까지, 아니면 그날의 빈 시간이 모자란 것이다.
     */
    public static Why why(Task task, TaskBook book, LocalDate weekStart, LocalDateTime now) {
        if (task.period() && task.getDueDate().isAfter(weekStart.plusDays(6))) {
            return nextWeekFits(task, book, weekStart.plusDays(7), now) ? Why.THIS_WEEK_FULL : Why.TWO_WEEKS_FULL;
        }
        return task.period() ? Why.BEFORE_DUE_FULL : Why.DAY_FULL;
    }

    /** 놓지 못한 까닭의 글. */
    public static String reason(Task task, Why why) {
        return switch (why) {
            case THIS_WEEK_FULL -> "이번 주엔 자리가 없어요. 마감 " + monthDay(task.getDueDate()) + "까지 시간이 있으니 다음 주에서 자동 배치하면 놓을 수 있어요";
            case TWO_WEEKS_FULL -> "이번 주엔 자리가 없어요. 다음 주에도 자리가 없어요. 걸리는 시간을 나누거나 다른 일을 옮겨 보세요";
            case BEFORE_DUE_FULL -> "마감까지 빈 시간이 모자라요";
            case DAY_FULL -> "그날 빈 시간이 모자라요";
        };
    }

    public static String reason(Task task, TaskBook book, LocalDate weekStart, LocalDateTime now) {
        return reason(task, why(task, book, weekStart, now));
    }

    /** 놓지 못한 일의 날짜 글: 기간 할 일은 "마감 11/22(일)", 그 밖은 "날짜 11/22(일)"(06 18번, D-71). */
    public static String dateText(Task task) {
        return task.period() ? "마감 " + monthDay(task.getDueDate()) : "날짜 " + monthDay(task.getDate());
    }

    /** 다음 주(next부터 7일)의 마감까지의 날에, 지금 시간표에 있는 일정만 보고 놓을 자리가 있는가(D-94). */
    private static boolean nextWeekFits(Task task, TaskBook book, LocalDate next, LocalDateTime now) {
        LocalDate today = AppDay.of(now);
        LocalDateTime earliest = earliest(now);
        return days(task, next, today).stream().anyMatch(d -> slot(book, task, d, List.of(), earliest, today) != null);
    }

    /** 지금을 5분 단위로 올린 때. 초가 있으면 그 분을 지난 것으로 본다(D-38). 자동 배치 결과 창 머리 글의 시작 시각이다(S6). */
    public static LocalDateTime earliest(LocalDateTime now) {
        LocalDateTime m = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(now.getSecond() > 0 ? 1 : 0);
        return m.plusMinutes((5 - m.getMinute() % 5) % 5);
    }

    private static String monthDay(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth() + "(" + "월화수목금토일".charAt(d.getDayOfWeek().getValue() - 1) + ")";
    }

    /**
     * 놓을 수 있는 날: 보이는 주의 날 가운데 오늘과 할 일의 날짜 중 늦은 날부터 끝 날까지. 끝 날은 기간 할 일이면 마감(마감이 날짜보다
     * 앞이면 날짜), 아니면 날짜다(D-25, D-65).
     */
    private static List<LocalDate> days(Task t, LocalDate weekStart, LocalDate today) {
        LocalDate from = t.getDate().isAfter(today) ? t.getDate() : today;
        LocalDate end = t.period() && t.getDueDate().isAfter(t.getDate()) ? t.getDueDate() : t.getDate();
        return weekStart.datesUntil(weekStart.plusDays(7)).filter(d -> !d.isBefore(from) && !d.isAfter(end)).toList();
    }

    /** 대상: 시간표에 놓이지 않은 끝내지 않은 할 일(못 끝낸 계획 포함, D-67) 가운데 놓을 수 있는 날이 있는 것. */
    private static List<Task> targets(TaskBook book, LocalDate weekStart, LocalDate today) {
        return book.getTasks().stream()
                .filter(t -> t.getKind() == Kind.TASK && !t.onTimetable(today) && !t.isDone()
                        && !days(t, weekStart, today).isEmpty())
                .sorted(Comparator.comparing(Task::getDate)
                        .thenComparing(Comparator.comparingInt(Task::getDurationMinutes).reversed())
                        .thenComparingLong(Task::getSeq))
                .toList();
    }

    /** 그날 09:00부터 5분씩 늦추며, 끝이 24:00 안이고(D-77) 놓인 일정과 겹치지 않는(D-25) earliest 뒤의 첫 자리. 없으면 null. */
    private static Placement.Placed slot(TaskBook book, Task t, LocalDate day, List<Placement.Placed> placed,
            LocalDateTime earliest, LocalDate today) {
        List<int[]> busy = new ArrayList<>();
        book.getTasks().stream().filter(x -> x.onTimetable(today) && x.getDate().equals(day))
                .forEach(x -> busy.add(new int[] {x.startMinute(), x.endMinute()}));
        placed.stream().filter(p -> p.day().equals(day)).forEach(p -> {
            int from = p.start().getHour() * 60 + p.start().getMinute();
            busy.add(new int[] {from, from + p.task().getDurationMinutes()});
        });
        int minutes = t.getDurationMinutes();
        for (int m = 9 * 60; m + minutes <= Task.DAY; m += 5) {
            int start = m;
            boolean free = busy.stream().noneMatch(b -> start < b[1] && b[0] < start + minutes);
            if (free && !day.atTime(m / 60, m % 60).isBefore(earliest)) {
                return new Placement.Placed(t, day, LocalTime.of(m / 60, m % 60));
            }
        }
        return null;
    }
}
