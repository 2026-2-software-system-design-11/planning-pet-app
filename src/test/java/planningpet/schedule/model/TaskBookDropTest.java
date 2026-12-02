package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.common.model.AppDay;

/** 06 4번 끌어 놓기의 model 몫과 docs/porting/drag.md C2a 절의 경계. 따로 정하지 않으면 오늘은 11-17(화)이다. */
class TaskBookDropTest {
    private static TaskBook book(Task... tasks) {
        return new TaskBook(List.of(tasks), () -> 1, () -> d(17));
    }

    /** 운동 반복(매일, 시각 없음, 30분)의 day일 사본. */
    private static Tasks.Spec copy(int day) {
        return task("운동", d(day)).id("운동" + day).seq(day).series("S", Repeat.DAILY);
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

    @Test
    void tEdit17PlacedValue() {
        Task hw = task("과제", d(17)).task();
        TaskBook b = book(hw);
        b.placeAt(hw, d(19), b.dropStart(14 * 60 + 7, 30), EditScope.ONLY_THIS);
        assertEquals(d(19), hw.getDate());
        assertEquals(LocalTime.of(14, 0), hw.getStartTime());
        assertEquals(30, hw.getDurationMinutes());
        assertEquals("14:00~14:30", b.timeText(hw));
    }

    @Test
    void tEdit18PulledStart() {
        Task review = task("복습", d(17)).minutes(60).task();
        TaskBook b = book(review);
        int start = b.dropStart(27 * 60 + 40, 60);
        b.placeAt(review, d(17), start, EditScope.ONLY_THIS);
        assertEquals(27 * 60, start);
        assertEquals(d(17), review.getDate());
        assertEquals(LocalTime.of(3, 0), review.getStartTime());
        assertTrue(review.isNextDay());
        assertEquals(Task.DAY_END, review.endMinute());
    }

    @Test
    void tEdit19RangeAndPeriodPlaced() {
        Task wash = task("빨래", d(17)).task();
        Task p = task("P", d(16)).period(d(16), d(20)).task();
        TaskBook b = book(wash, p);
        assertEquals(List.of(d(17)), b.dropRange(wash, d(17)));
        assertEquals(List.of(d(17), d(20)), b.dropRange(p, d(17)));
        b.placeAt(p, d(18), 10 * 60, EditScope.ONLY_THIS);
        assertEquals(d(18), p.getDate());
        assertEquals(LocalTime.of(10, 0), p.getStartTime());
        assertEquals(d(16), p.getStartDay());
        assertEquals(d(20), p.getDueDate());
    }

    @Test
    void tEdit20ThisAndAfter() {
        Task[] week = new Task[7];
        for (int i = 0; i < 7; i++) {
            week[i] = copy(16 + i).task();
        }
        book(week).placeAt(week[2], d(18), 7 * 60, EditScope.THIS_AND_AFTER);
        for (int i = 0; i < 7; i++) {
            assertEquals(d(16 + i), week[i].getDate());
            assertEquals(i < 2 ? null : LocalTime.of(7, 0), week[i].getStartTime());
        }
    }

    @Test
    void eDrop4NextDayStart() {
        Task hw = task("과제", d(17)).at("14:00").task();
        TaskBook b = book(hw);
        b.placeAt(hw, d(19), 25 * 60 + 30, EditScope.ONLY_THIS);
        assertEquals(d(19), hw.getDate());
        assertEquals(LocalTime.of(1, 30), hw.getStartTime());
        assertTrue(hw.isNextDay());
        assertEquals("01:30~02:00(다음 날)", b.timeText(hw));
        b.placeAt(hw, d(20), 9 * 60, EditScope.ONLY_THIS);
        assertEquals(d(20), hw.getDate());
        assertEquals(LocalTime.of(9, 0), hw.getStartTime());
        assertFalse(hw.isNextDay());
    }

    @Test
    void eDrop5ThisAndAfterKeeps() {
        Task[] week = {copy(16).task(), copy(17).at("06:00").task(), copy(18).task(), copy(19).done(d(19)).task(),
                copy(20).task(), copy(21).minutes(60).memo("다리").task(), copy(22).task()};
        book(week).placeAt(week[2], d(20), 7 * 60, EditScope.THIS_AND_AFTER);
        assertEquals(d(20), week[2].getDate());
        for (int i = 4; i < 7; i++) {
            assertEquals(d(16 + i), week[i].getDate());
            assertEquals(LocalTime.of(7, 0), week[i].getStartTime());
            assertEquals(30, week[i].getDurationMinutes());
        }
        assertEquals("다리", week[5].getMemo());
        assertNull(week[0].getStartTime());
        assertEquals(LocalTime.of(6, 0), week[1].getStartTime());
        assertNull(week[3].getStartTime());
        assertEquals(d(19), week[3].getDate());
    }

    private static void drop(TaskBook b, Task t, LocalDate day, int start, EditScope scope) {
        b.watchUndo(() -> {
            b.keep(t, scope);
            b.placeAt(t, day, start, scope);
        }).run();
    }

    /** keep이 적은 값으로 undoPlace가 돌린다(docs/porting/drag.md C2b E-DROP-6). 처음 undoPlace는 아무것도 하지 않는다. */
    @Test
    void eDrop6UndoPlace() {
        Task hw = task("과제", d(17)).task();
        TaskBook b = book(hw);
        b.undoPlace();
        drop(b, hw, d(19), 14 * 60, EditScope.ONLY_THIS);
        b.undoPlace();
        assertEquals(List.of(d(17), false), List.of(hw.getDate(), hw.timed()));
        Task[] week = {copy(18).task(), copy(19).done(d(19)).at("06:00").task(), copy(20).at("01:30").nextDay().minutes(60).task()};
        b = book(week);
        drop(b, week[0], d(20), 7 * 60, EditScope.THIS_AND_AFTER);
        b.undoPlace();
        assertEquals(List.of(d(18), false), List.of(week[0].getDate(), week[0].timed()));
        assertEquals(List.of(d(19), LocalTime.of(6, 0)), List.of(week[1].getDate(), week[1].getStartTime()));
        assertEquals(List.of(d(20), LocalTime.of(1, 30), true, 60),
                List.of(week[2].getDate(), week[2].getStartTime(), week[2].isNextDay(), week[2].getDurationMinutes()));
    }
}
