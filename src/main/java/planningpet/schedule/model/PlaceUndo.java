package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 끌어 놓기의 되돌리기(06 4번, D-138). 놓을 날마다 놓기 전 값을 적고 놓기 전으로 돌린다. */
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

    /** 묻지 않고 돌린다. 포인트, 경험치, 끝냄은 바꾸지 않는다. */
    void undo(TaskBook book) {
        for (Day d : days) {
            Task t = book.find(d.id);
            if (t != null) {
                back(d, t);
            }
        }
    }

    private static void back(Day d, Task t) {
        t.setDate(d.before.date());
        t.setStart(d.before.start(), d.before.nextDay());
        t.setDurationMinutes(d.minutes);
    }
}
