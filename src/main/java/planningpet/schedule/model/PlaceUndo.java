package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import planningpet.common.model.Words;

/** 끌어 놓기의 되돌리기(06 4번, D-138). 놓을 날마다 놓기 전 값과 놓은 값을 적고, 놓은 값 그대로인 날만 놓기 전으로 돌린다. */
final class PlaceUndo {
    private final List<Day> days;

    /** 날짜와 시작. */
    record Spot(LocalDate date, LocalTime start, boolean nextDay) {
        static Spot of(Task t) {
            return new Spot(t.getDate(), t.getStartTime(), t.isNextDay());
        }
    }

    private static final class Day {
        final String id;
        final Spot before;
        final int minutes;
        Spot after;
        /** 이 앱이 마지막으로 둔 값. 다른 앱이 바꾼 날과 가린다(S345). */
        Spot mine;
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
            d.mine = d.after;
            d.placedMinutes = t.getDurationMinutes();
        }
    }

    /** 날마다 지금 값. 지워진 날은 없다. */
    Map<String, Spot> now(TaskBook book) {
        Map<String, Spot> out = new HashMap<>();
        days.stream().map(d -> book.find(d.id)).filter(Objects::nonNull).forEach(t -> out.put(t.getId(), Spot.of(t)));
        return out;
    }

    /** 이 앱의 변경이 before에서 after로 바꾼 날의 값을 적는다. */
    void own(Map<String, Spot> before, Map<String, Spot> after) {
        days.stream().filter(d -> !Objects.equals(before.get(d.id), after.get(d.id))).forEach(d -> d.mine = after.get(d.id));
    }

    /** 묻지 않고 돌린다. 포인트, 경험치, 끝냄은 바꾸지 않는다. 남은 날을 알리는 글(06 4번), 없으면 null을 돌려준다. */
    String undo(TaskBook book) {
        boolean back = false;
        boolean done = false;
        boolean own = false;
        boolean other = false;
        boolean late = false;
        for (Day d : days) {
            Task t = book.find(d.id);
            if (t != null && stays(d, t) && !late(d, t)) {
                back(d, t, book);
                back = true;
            } else if (t != null) {
                boolean mine = stays(d, t) || Spot.of(t).equals(d.mine);
                late |= stays(d, t);
                done |= t.isDone();
                own |= !t.isDone() && mine;
                other |= !t.isDone() && !mine;
            }
        }
        if (days.size() == 1 && late) {
            return "끝이 다음 날 04:00을 넘어 되돌리지 않았어요";
        }
        if (!back) {
            return others(book);
        }
        String left = done ? own || other ? "바꾸거나 끝낸 날은" : "끝낸 날은" : own ? "바꾼 날은" : other ? "다른 창에서 바꾼 날은" : null;
        return left == null ? null : left + " 그대로 두고 되돌렸어요";
    }

    /** 돌린 날이 없을 때, 다른 앱이 모든 날에 한 같은 일을 알리는 글(S258, S369부터 S373). 정하지 않은 때는 null. */
    private String others(TaskBook book) {
        Set<String> did = new HashSet<>();
        days.forEach(d -> did.add(otherDid(d, book.find(d.id), days.size() == 1)));
        String one = did.size() == 1 ? did.iterator().next() : null;
        return one == null ? null : "그 사이 다른 창에서 " + one + " 되돌리지 않았어요";
    }

    /** 다른 앱이 그 날에 한 일. 이 앱이 한 일과 글을 정하지 않은 일은 null. */
    private static String otherDid(Day d, Task t, boolean single) {
        if (t == null) {
            return single && d.mine != null ? "지워서" : null;
        }
        Spot now = Spot.of(t);
        if (t.isDone()) {
            return single && now.equals(d.after) ? "끝내서" : null;
        }
        if (now.equals(d.mine) || !t.timed()) {
            return null;
        }
        String at = Task.hhmm(t.startMinute()) + (t.isNextDay() ? "(다음 날)" : "");
        if (now.equals(new Spot(now.date(), d.after.start(), d.after.nextDay()))) {
            at = single ? now.date().getMonthValue() + "월 " + now.date().getDayOfMonth() + "일" : null;
        }
        return at == null ? null : at + Words.ro(at) + " 바꿔서";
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

    /** 놓기 전 날짜가 기간 밖인가. */
    private static boolean out(Day d, Task t) {
        return t.period() && (d.before.date().isBefore(t.getStartDay()) || d.before.date().isAfter(t.getDueDate()));
    }

    /** 돌리면 끝이 다음 날 04:00을 넘는가(S384). */
    private static boolean late(Day d, Task t) {
        Spot b = d.before;
        int start = b.start() == null || out(d, t) ? 0 : (b.nextDay() ? Task.DAY : 0) + b.start().getHour() * 60 + b.start().getMinute();
        return start + (t.getDurationMinutes() == d.placedMinutes ? d.minutes : t.getDurationMinutes()) > Task.DAY_END;
    }

    private static void back(Day d, Task t, TaskBook book) {
        boolean out = out(d, t);
        t.setDate(out ? book.untimedDay(t) : d.before.date());
        t.setStart(out ? null : d.before.start(), !out && d.before.nextDay());
        if (t.getDurationMinutes() == d.placedMinutes) {
            t.setDurationMinutes(d.minutes);
        }
    }
}
