package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Covered.Column.CATEGORY;
import static planningpet.schedule.model.Covered.Column.DATE;
import static planningpet.schedule.model.Covered.Column.DUE;
import static planningpet.schedule.model.Covered.Column.MINUTES;
import static planningpet.schedule.model.Covered.Column.START;
import static planningpet.schedule.model.Covered.Column.TITLE;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 덮은 칸의 짧은 글과 단추(06 4번, D-148). 글은 설문의 장면에서 그대로 옮겼다. */
class CoveredTest {
    private static Tasks.Spec plan() {
        return task("통계 과제", d(18));
    }

    private static Tasks.Spec period(int first, int due) {
        return task("통계 과제", d(first)).period(d(first), d(due));
    }

    private static Covered covered(Set<Covered.Column> columns, Tasks.Spec other, Tasks.Spec mine) {
        return new Covered("과제", columns, other.draft(), mine.draft());
    }

    /** 여러 칸의 줄. 단추는 "되돌리기"다. */
    private static void many(Set<Covered.Column> columns, Tasks.Spec other, Tasks.Spec mine, String... lines) {
        Covered c = covered(columns, other, mine);
        assertEquals(List.of(lines), c.lines());
        assertEquals("되돌리기", c.button());
    }

    /** 둘, 셋, 네 칸, 기간을 둘 다 켠 칸, 다음 날 시각(S277, S425, S546, S548, S555, S556). */
    @Test
    void T_TWO_106_many() {
        Tasks.Spec two = task("통계 과제 2장", d(18)).at("15:00").minutes(90).category(Category.PROJECT);
        Tasks.Spec three = task("통계 과제 3장", d(18)).at("16:00").minutes(120);
        String title = "제목: 통계 과제 2장을 통계 과제 3장으로";
        String minutes = "걸리는 시간: 90분을 120분으로";
        many(EnumSet.of(TITLE, MINUTES), two, three, title, minutes);
        many(EnumSet.of(TITLE, START, MINUTES), two, three, title, "시작 시각: 15:00을 16:00으로", minutes);
        many(EnumSet.of(TITLE, CATEGORY, START, MINUTES), two, three, title, "유형: 프로젝트를 기타로", "시작 시각: 15:00을 16:00으로", minutes);
        many(EnumSet.of(START, MINUTES), plan().at("02:00").nextDay().minutes(90), plan().at("22:00").minutes(180),
                "시작 시각: 다음 날 02:00을 22:00으로", "걸리는 시간: 90분을 180분으로");
        many(EnumSet.of(DUE, MINUTES), period(18, 22).minutes(90), period(18, 25).minutes(120), "마감: 11월 22일을 11월 25일로", minutes);
        many(EnumSet.of(DATE, DUE, MINUTES), period(19, 22).minutes(90), period(20, 25).minutes(120),
                "시작일: 11월 19일을 11월 20일로", "마감: 11월 22일을 11월 25일로", minutes);
        many(EnumSet.of(DATE, MINUTES), task("통계 과제", d(19)).minutes(90), task("통계 과제", d(20)).minutes(120),
                "날짜: 11월 19일을 11월 20일로", minutes);
    }
}
