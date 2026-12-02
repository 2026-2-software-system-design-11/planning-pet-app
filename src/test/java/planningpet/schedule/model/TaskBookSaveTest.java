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

    @Test
    void untouchedFieldsFollowLatest() {
        assertEquals("과제 2장 20 10:00 60분", save(on(18), on(18).minutes(60), task("과제 2장", d(20)).id("과제").at("10:00")));
        assertEquals("과제 19 14:00 30분", save(on(18).at("09:00"), on(19).at("14:00"), on(20).at("10:00")));
    }

    /** #783: 합친 값을 저장할 수 없으면 창의 값이 모두 들어간다. */
    @Test
    void unstorableKeepsWindowValues() {
        assertEquals("과제 18 22:00 60분", save(on(18).at("20:00").minutes(60), on(18).at("22:00").minutes(60),
                task("과제 2장", d(18)).id("과제").at("20:00").minutes(480)));
    }
}
