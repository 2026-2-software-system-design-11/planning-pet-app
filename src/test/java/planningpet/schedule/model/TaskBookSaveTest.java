package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 06 4번 칸마다 고르기(D-131). 창을 연 뒤 다른 앱이 바꾼 일을 저장한다. 오늘은 11-16이고 할 일은 11-18, 30분이다. */
class TaskBookSaveTest {
    /** opened로 연 창에서 wrote를 쓰고, 그 사이 now가 된 일에 저장한 값. */
    private static String save(Tasks.Spec opened, Tasks.Spec wrote, Tasks.Spec now) {
        Task t = now.task();
        TaskBook book = new TaskBook(new ArrayList<>(List.of(t)), () -> 1, () -> d(16));
        book.save(t, TaskDraft.of(opened.task(), d(16)), TaskDraft.of(wrote.task(), d(16)), EditScope.ONLY_THIS);
        return t.getTitle() + " " + t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getDurationMinutes() + "분"
                + (t.period() ? " " + t.getStartDay().getDayOfMonth() + "~" + t.getDueDate().getDayOfMonth() : "");
    }

    private static Tasks.Spec on(int day) {
        return task("과제", d(day)).id("과제");
    }

    /** day부터 22일까지의 기간 할 일. 놓은 날은 placed다. */
    private static Tasks.Spec period(int day, int placed) {
        return on(placed).period(d(day), d(22));
    }

    @Test
    void untouchedFieldsFollowLatest() {
        assertEquals("과제 2장 20 10:00 60분", save(on(18), on(18).minutes(60), task("과제 2장", d(20)).id("과제").at("10:00")));
        assertEquals("과제 19 14:00 30분", save(on(18).at("09:00"), on(19).at("14:00"), on(20).at("10:00")));
    }

    /** S296: 다른 앱이 기간 할 일로 바꾼 일에 시각을 넣는다. S298: 그날이 기간 밖이면 넣지 않는다. */
    @Test
    void timeOntoPeriod() {
        assertEquals("과제 18 16:00 30분 18~22", save(on(18), on(18).at("16:00"), period(18, 18)));
        assertEquals("과제 20 null 30분 20~22", save(on(18), on(18).at("16:00"), period(20, 20)));
        assertEquals("과제 21 10:00 30분 20~22", save(on(18), on(18).at("16:00"), period(20, 21).at("10:00")));
    }

    /** S297: 다른 앱이 시각을 정한 일에 기간을 켠다. 그날이 기간 밖이면 시각을 넣지 않는다. */
    @Test
    void periodOntoTime() {
        assertEquals("과제 18 16:00 30분 18~22", save(on(18), period(18, 18), on(18).at("16:00")));
        assertEquals("과제 20 null 30분 20~22", save(on(18), period(20, 20), on(18).at("16:00")));
    }

    /** 기간을 끈 창은 다른 앱이 놓은 날과 시각을 따라가고(S303), 다른 앱이 놓은 자리는 시각을 건드리지 않은 창의 저장에 남는다. */
    @Test
    void placedPeriod() {
        assertEquals("과제 19 10:00 30분", save(period(18, 18), on(18), period(18, 19).at("10:00")));
        assertEquals("과제 18 14:00 30분", save(period(18, 18), on(18).at("14:00"), period(18, 19).at("10:00")));
        assertEquals("과제 20 10:00 30분", save(period(18, 18), on(20), period(18, 19).at("10:00")));
        assertEquals("과제 18 null 30분 18~22", save(on(18).at("10:00"), on(18), period(18, 19).at("10:00")));
        assertEquals("과제 19 10:00 60분 18~22", save(period(18, 18), period(18, 18).minutes(60), period(18, 19).at("10:00")));
    }

    /** 23:00에 놓인 기간 할 일의 600분은 앱 하나에서 저장된다. 그래서 #783이 아니고 다른 칸이 모두 남는다. */
    @Test
    void latePlacedPeriodKeepsBoth() {
        Tasks.Spec opened = period(18, 18);
        Tasks.Spec placed = task("과제 2장", d(19)).id("과제").at("23:00").period(d(18), d(22));
        assertEquals("과제 2장 19 23:00 600분 18~22", save(opened, period(18, 18).minutes(600), placed));
        assertEquals("보고서 19 23:00 600분 18~22", save(opened, task("보고서", d(18)).id("과제").period(d(18), d(22)),
                placed.minutes(600)));
    }

    /** D-146: 합친 값을 저장할 수 없으면 그 값, 저장할 수 있으면 빈 글. */
    private static String blocked(Tasks.Spec opened, Tasks.Spec wrote, Tasks.Spec now) {
        TaskBook book = new TaskBook(new ArrayList<>(List.of(now.task())), () -> 1, () -> d(16));
        TaskDraft v = book.blocked(opened.task(), TaskDraft.of(opened.task(), d(16)), TaskDraft.of(wrote.task(), d(16)));
        return v == null ? "" : v.title() + " " + v.date().getDayOfMonth() + " " + v.startTime() + " " + v.durationMinutes() + "분"
                + (v.dueDate() == null ? "" : " ~" + v.dueDate().getDayOfMonth());
    }

    @Test
    void unstorableIsBlocked() {
        Tasks.Spec night = on(18).at("20:00").minutes(60);
        Tasks.Spec late = on(18).at("22:00").minutes(60);
        assertEquals("과제 2장 18 22:00 480분", blocked(night, late, task("과제 2장", d(18)).id("과제").at("20:00").minutes(480)));
        assertEquals("과제 18 23:00 600분", blocked(on(18), on(18).minutes(600), on(18).at("23:00")));
        assertEquals("과제 20 null 30분 ~18", blocked(period(16, 16), on(16).period(d(16), d(18)), period(20, 20)));
        assertEquals("", blocked(night, late, on(18).at("20:00").minutes(360)));
        assertEquals("", blocked(night, late, task("다른 일", d(18)).at("20:00").minutes(480)));
    }

    /** 시각을 정해 둔 날이 기간 밖이 되거나(S472, S473), 다른 앱이 켠 기간의 첫날이나 정해 둔 시각이 이 창과 다를 때(S474, S475, S476). */
    @Test
    void periodOfOtherAppIsBlocked() {
        Tasks.Spec placed = on(18).at("16:00").period(d(16), d(22));
        assertEquals("과제 16 16:00 30분 ~17", blocked(period(16, 16), on(16).period(d(16), d(17)), placed));
        assertEquals("과제 20 16:00 30분 ~22", blocked(period(16, 16), period(20, 20), placed));
        Tasks.Spec night = on(18).at("20:00").minutes(60);
        Tasks.Spec late = on(18).at("22:00").minutes(60);
        assertEquals("과제 17 22:00 480분 ~22", blocked(night, late, period(17, 17).minutes(480)));
        assertEquals("과제 19 22:00 480분 ~22", blocked(night, on(19).at("22:00").minutes(60), period(18, 18).minutes(480)));
        assertEquals("과제 18 22:00 480분 ~22", blocked(night, late, on(18).at("10:00").period(d(18), d(22)).minutes(480)));
    }
}
