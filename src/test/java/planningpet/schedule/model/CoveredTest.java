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

    /** 한 칸의 글과 단추. */
    private static List<String> one(Covered.Column c, Tasks.Spec other, Tasks.Spec mine) {
        Covered covered = covered(EnumSet.of(c), other, mine);
        assertEquals(1, covered.lines().size());
        return List.of(covered.lines().get(0), covered.button());
    }

    /** 시작 시각, 제목, 걸리는 시간, 유형, 날짜, 마감, 다음 날 시각, 시작일 하나(S250, S420, S421, S544, S545, S433, S550). */
    @Test
    void T_TWO_104_one() {
        assertEquals(List.of("다른 창에서 15:00으로 바꾼 것을 16:00으로 바꿨어요", "15:00으로 되돌리기"), one(START, plan().at("15:00"), plan().at("16:00")));
        assertEquals(List.of("다른 창에서 통계 과제 2장으로 바꾼 것을 통계 과제 3장으로 바꿨어요", "통계 과제 2장으로 되돌리기"),
                one(TITLE, task("통계 과제 2장", d(18)), task("통계 과제 3장", d(18))));
        assertEquals(List.of("다른 창에서 90분으로 바꾼 것을 120분으로 바꿨어요", "90분으로 되돌리기"), one(MINUTES, plan().minutes(90), plan().minutes(120)));
        assertEquals(List.of("다른 창에서 프로젝트로 바꾼 것을 기타로 바꿨어요", "프로젝트로 되돌리기"),
                one(CATEGORY, plan().category(Category.PROJECT), plan()));
        assertEquals(List.of("다른 창에서 11월 19일로 바꾼 것을 11월 20일로 바꿨어요", "11월 19일로 되돌리기"),
                one(DATE, task("통계 과제", d(19)), task("통계 과제", d(20))));
        assertEquals(List.of("다른 창에서 11월 24일로 바꾼 것을 11월 26일로 바꿨어요", "11월 24일로 되돌리기"), one(DUE, period(16, 24), period(16, 26)));
        assertEquals(List.of("다른 창에서 다음 날 02:00으로 바꾼 것을 22:00으로 바꿨어요", "다음 날 02:00으로 되돌리기"),
                one(START, plan().at("02:00").nextDay(), plan().at("22:00")));
        assertEquals(List.of("다른 창에서 11월 19일로 바꾼 것을 11월 20일로 바꿨어요", "11월 19일로 되돌리기"), one(DATE, period(19, 22), period(20, 22)));
    }

    /** 다른 앱이 시각을 뺌(S423), 이 앱이 시각을 뺌(S424). */
    @Test
    void T_TWO_105_cleared() {
        assertEquals(List.of("다른 창에서 시각을 뺀 것을 16:00으로 바꿨어요", "시각 없이 되돌리기"), one(START, plan(), plan().at("16:00")));
        assertEquals(List.of("다른 창에서 15:00으로 바꾼 것의 시각을 뺐어요", "15:00으로 되돌리기"), one(START, plan().at("15:00"), plan()));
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

    /** 여러 칸에 시각을 뺀 것이 섞인 줄은 정해진 글이 없어 S548의 나머지 보기에서 빌렸다. */
    @Test
    void T_TWO_107_manyCleared() {
        many(EnumSet.of(START, MINUTES), plan().at("15:00").minutes(90), plan().minutes(120), "시작 시각: 15:00을 없음으로", "걸리는 시간: 90분을 120분으로");
        many(EnumSet.of(START, MINUTES), plan().minutes(90), plan().at("16:00").minutes(120), "시작 시각: 없음을 16:00으로", "걸리는 시간: 90분을 120분으로");
    }
}
