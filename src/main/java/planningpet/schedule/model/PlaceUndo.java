package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 끌어 놓기의 되돌리기(06 4번, D-138). 놓을 날마다 놓기 전 값과 놓은 값을 적고, 놓은 값 그대로인 날만 놓기 전으로 돌린다. */
final class PlaceUndo {
    private final List<Day> days;

    /** 날짜와 시작. */
    private record Spot(LocalDate date, LocalTime start, boolean nextDay) {
        static Spot of(Task t) {
            return new Spot(t.getDate(), t.getStartTime(), t.isNextDay());
        }
    }

    private static final class Day {
        final String id;
        final Spot before;
        final int minutes;
        Spot after;
        int placedMinutes;

        Day(Task t) {
            id = t.getId();
            before = Spot.of(t);
            minutes = t.getDurationMinutes();
        }
    }

    /** 놓기 바로 전에 놓을 일들로 만든다. */
    PlaceUndo(List<Task> tasks) {
        days = tasks.stream().map(Day::new).toList();
    }

    /** 놓은 값을 적는다. */
    void placed(TaskBook book) {
        for (Day d : days) {
            Task t = book.find(d.id);
            d.after = Spot.of(t);
            d.placedMinutes = t.getDurationMinutes();
        }
    }

    /** 묻지 않고 돌린다. 포인트, 경험치, 끝냄은 바꾸지 않는다. */
    void undo(TaskBook book) {
        for (Day d : days) {
            Task t = book.find(d.id);
            if (t != null && stays(d, t)) {
                back(d, t, book);
            }
        }
    }

    /** 지금 돌릴 날이 있는가. */
    boolean any(TaskBook book) {
        return days.stream().anyMatch(d -> book.find(d.id) instanceof Task t && stays(d, t));
    }

    boolean isEmpty() {
        return days.isEmpty();
    }

    /** 끝내지 않았고 날짜와 시작이 놓은 값 그대로인가. */
    private static boolean stays(Day d, Task t) {
        return !t.isDone() && Spot.of(t).equals(d.after);
    }

    private static void back(Day d, Task t, TaskBook book) {
        LocalDate day = d.before.date();
        boolean out = t.period() && (day.isBefore(t.getStartDay()) || day.isAfter(t.getDueDate()));
        t.setDate(out ? book.untimedDay(t) : day);
        t.setStart(out ? null : d.before.start(), !out && d.before.nextDay());
        if (t.getDurationMinutes() == d.placedMinutes) {
            t.setDurationMinutes(d.minutes);
        }
    }
}
