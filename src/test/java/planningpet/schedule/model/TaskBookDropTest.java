package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.common.model.AppDay;

/** 06 4번 끌어 놓기의 model 몫과 docs/porting/drag.md C2a 절의 경계. 따로 정하지 않으면 오늘은 11-17(화)이다. */
class TaskBookDropTest {
    private static TaskBook book(Task... tasks) {
        return new TaskBook(List.of(tasks), () -> 1, () -> d(17));
    }

    @Test
    void eDrop1DropStartEnds() {
        TaskBook b = book();
        assertEquals(0, b.dropStart(-5, 30));
        assertEquals(14 * 60, b.dropStart(14 * 60 + 7, 30));
        assertEquals(23 * 60 + 30, b.dropStart(23 * 60 + 59, 30));
        assertEquals(16 * 60, b.dropStart(20 * 60, 720));
        assertEquals(27 * 60 + 30, b.dropStart(27 * 60 + 58, 25));
        assertEquals(27 * 60 + 35, b.dropStart(28 * 60, 25));
        assertEquals(27 * 60 + 15, b.dropStart(27 * 60 + 40, 45));
    }

    @Test
    void eDrop2DropRangeShape() {
        TaskBook b = book();
        Task later = task("뒤 기간", d(19)).period(d(19), d(22)).task();
        Task oneDay = task("하루 기간", d(17)).period(d(17), d(17)).task();
        Task plain = task("할 일", d(20)).task();
        Task fixed = task("수업", d(17)).kind(Kind.FIXED).at("09:00").task();
        assertEquals(List.of(d(19), d(22)), b.dropRange(later, d(17)));
        assertEquals(List.of(d(17), d(17)), b.dropRange(oneDay, d(17)));
        assertEquals(List.of(d(17)), b.dropRange(plain, d(17)));
        assertEquals(List.of(d(17)), b.dropRange(fixed, d(17)));
    }

    @Test
    void eDrop3AppDayEnd() {
        Task wash = task("빨래", d(17)).task();
        TaskBook b = book(wash);
        assertEquals(List.of(d(17)), b.dropRange(wash, AppDay.of(LocalDateTime.of(2026, 11, 18, 3, 59))));
        assertEquals(List.of(d(18)), b.dropRange(wash, AppDay.of(LocalDateTime.of(2026, 11, 18, 4, 0))));
    }

    @Test
    void tEdit21PastDuePeriodHasNoDay() {
        Task q = task("Q", d(10)).period(d(10), d(16)).task();
        List<LocalDate> range = book(q).dropRange(q, d(18));
        assertEquals(List.of(d(18), d(16)), range);
        assertTrue(range.get(0).isAfter(range.get(1)));
    }
}
