package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 06 33번 검사 줄. 지금 11-14(토) 15:23, 고른 날 11-20, 칩 30분, 한 주 시작 월요일. */
class ScheduleParserTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 14, 15, 23);

    private static TaskDraft draft(String text, LocalDateTime now, DayOfWeek weekStart) {
        return ScheduleParser.parse(text, now, weekStart).draft(d(11, 20), 30, d(11, 14));
    }

    /** 글마다 초안의 날짜, 시각("+"는 다음 날), 걸리는 시간, 제목을 한 줄로 견준다. */
    private static void check(String... textThenLine) {
        for (int i = 0; i < textThenLine.length; i += 2) {
            TaskDraft t = draft(textThenLine[i], NOW, DayOfWeek.MONDAY);
            String line = t.date() + " " + t.startTime() + (t.nextDay() ? "+" : "") + " " + t.durationMinutes() + " " + t.title();
            assertEquals(textThenLine[i + 1], line, textThenLine[i]);
        }
    }

    @Test
    void T_PARSE_1_dateAndTime() {
        check("내일 오후 3시 팀 회의", "2026-11-15 15:00 30 팀 회의", "회의 내일 3시 준비", "2026-11-15 15:00 30 회의 준비");
    }

    @Test
    void T_PARSE_2_noDateWords() {
        check("팀 회의", "2026-11-20 null 30 팀 회의", "토익 900점", "2026-11-20 null 30 토익 900점",
                "1주차 과제", "2026-11-20 null 30 1주차 과제");
    }

    @Test
    void T_PARSE_4_todayAndCalendarDay() {
        check("내일 과제", "2026-11-15 null 30 과제");
        LocalDateTime night = LocalDateTime.of(2026, 11, 15, 1, 0); // 앱 날 11-14
        assertEquals(List.of(d(11, 15), d(11, 16)), List.of(draft("오늘 과제", night, DayOfWeek.MONDAY).date(),
                draft("내일 과제", night, DayOfWeek.MONDAY).date()));
    }

    @Test
    void T_PARSE_9_twoDatesAndEmptyTitle() {
        check("내일 10시 아니면 모레 2시", "2026-11-20 null 30 내일 10시 아니면 모레 2시", "내일 3시", "2026-11-15 15:00 30 내일 3시");
    }
}
