package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.util.Objects;
import org.junit.jupiter.api.Test;

/** 떠 있는 수정 창의 열 때의 값이 다른 앱의 저장을 따라가는 칸(06 4번, S249). */
class FollowTest {
    private static Tasks.Spec at() {
        return task("과제", d(18)).at("14:00");
    }

    private static Tasks.Spec plan() {
        return task("과제", d(18)).period(d(18), d(22));
    }

    /** 창의 값. 기간을 켠 창은 시작 시각이 없다. */
    private static TaskDraft window(Tasks.Spec s) {
        TaskDraft of = TaskDraft.of(s.task(), d(16));
        return (of.dueDate() == null ? of : of.at(null)).seen(of.startMinute());
    }

    private static String follow(Tasks.Spec opened, Tasks.Spec window, Tasks.Spec latest, boolean placeKept, boolean minutesKept) {
        TaskDraft f = window(window).follow(window(opened), TaskDraft.of(latest.task(), d(16)), placeKept, minutesKept);
        return f.title() + " " + f.category().label() + " " + f.date().getDayOfMonth() + " " + (f.dueDate() == null ? "" : f.dueDate().getDayOfMonth() + " ")
                + f.startTime() + " " + f.durationMinutes() + " " + f.memo() + " " + (f.placed() == null ? "" : f.placed().getDayOfMonth()) + " "
                + Objects.toString(f.seen(), "");
    }

    /** 건드리지 않은 칸은 새 값이고 건드린 칸은 열 때의 값이다. */
    @Test
    void T_LIVE_60_columns() {
        Tasks.Spec other = task("보고서", d(19)).at("15:00").minutes(90).memo("초안").category(Category.STUDY);
        assertEquals("보고서 학업 19 15:00 90 초안  900", follow(at(), at(), other, false, false));
        assertEquals("과제 학업 19 14:00 90 초안  840", follow(at(), task("리포트", d(18)).at("16:00"), other, false, false));
        assertEquals("보고서 기타 18 15:00 30   900", follow(at(), task("과제", d(20)).at("14:00").minutes(45).memo("나").category(Category.EXERCISE), other,
                false, false));
        assertEquals("보고서 학업 18 14:00 30 초안  840", follow(at(), at(), other, true, true));
    }

    /** 기간을 켠 것이 모두 같으면 시작일과 마감은 칸마다이고 새로 놓인 날과 시각은 보지 않은 것이다(S303). */
    @Test
    void T_LIVE_61_periodOnBoth() {
        Tasks.Spec other = task("과제", d(20)).period(d(19), d(23)).at("10:00");
        assertEquals("과제 기타 19 23 null 30   ", follow(plan(), plan(), other, false, false));
        assertEquals("과제 기타 19 22 null 30   ", follow(plan(), task("과제", d(18)).period(d(18), d(21)), other, false, false));
        assertEquals("과제 기타 18 22 null 30   ", follow(plan(), plan(), other, true, true));
    }

    /** 어느 쪽이 기간을 켜거나 끄면 자리와 걸리는 시간은 함께다. 하나라도 건드렸으면 모두 그대로다. */
    @Test
    void T_LIVE_62_periodDiffers() {
        Tasks.Spec other = plan().minutes(480).memo("초안");
        assertEquals("과제 기타 18 22 null 480 초안  ", follow(at(), at(), other, false, false));
        assertEquals("과제 기타 18 14:00 30 초안  840", follow(at(), task("과제", d(18)).at("22:00"), other, false, false));
        assertEquals("과제 기타 18 14:00 30 초안  840", follow(at(), task("과제", d(19)).at("14:00"), other, false, false));
        assertEquals("과제 기타 18 14:00 30 초안  840", follow(at(), plan(), other, false, false));
        assertEquals("과제 기타 18 14:00 30   840", follow(plan(), plan(), at(), false, false));
        assertEquals("과제 기타 18 22 null 30   ", follow(plan(), task("과제", d(18)).period(d(18), d(21)), at(), false, false));
    }
}
