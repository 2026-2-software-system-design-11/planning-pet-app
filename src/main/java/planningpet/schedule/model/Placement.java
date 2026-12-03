package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 06 18번 출력: 놓은 할 일과 놓지 못한 할 일(대상 순서대로). 저장하지 않는다. */
public record Placement(List<Placed> placed, List<Task> unplaced, LocalDate weekStart, LocalDate today) {
    /** 놓은 할 일과 놓은 날, 시작 시각. 기간 할 일은 적용하면 날짜가 day로 바뀐다(D-65). */
    public record Placed(Task task, LocalDate day, LocalTime start, Was was) {
        Placed(Task task, LocalDate day, LocalTime start) {
            this(task, day, start, Was.of(task));
        }
    }

    /** 안을 만들 때의 값(D-139). 최신 값을 읽으면 할 일 객체의 값이 바뀌므로 따로 든다. */
    public record Was(LocalDate date, LocalTime start, boolean nextDay, int minutes) {
        static Was of(Task t) {
            return new Was(t.getDate(), t.getStartTime(), t.isNextDay(), t.getDurationMinutes());
        }
    }

    /** 다시 계산해 놓을 일이 없을 때 안에 있던 할 일의 까닭(D-139): 지움, 끝냄, 시각을 정함, 날짜를 옮김, 날이 바뀜. */
    public enum Gone { DELETED, DONE, TIMED, MOVED, DAY }

    public Placement {
        placed = List.copyOf(placed);
        unplaced = List.copyOf(unplaced);
    }

    /** 대상 수. 일정관리의 자동 배치 단추 활성과 펫 말 SCHEDULE_HINT의 수다. */
    public int count() {
        return placed.size() + unplaced.size();
    }
}
