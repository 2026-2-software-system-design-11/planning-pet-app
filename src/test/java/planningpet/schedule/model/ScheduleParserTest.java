package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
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

    @Test
    void T_PARSE_3_timeOnlyGoesToPickedDay() {
        check("3시 과제", "2026-11-20 15:00 30 과제", "새벽 1시 과제", "2026-11-20 01:00+ 30 과제",
                "정오 점심", "2026-11-20 12:00 30 점심");
    }

    @Test
    void T_PARSE_5_meridiemLikeTimeField() {
        check("7시 운동", "2026-11-20 19:00 30 운동", "8시 운동", "2026-11-20 20:00 30 운동",
                "9시 운동", "2026-11-20 09:00 30 운동", "내일 7시 운동", "2026-11-15 19:00 30 운동",
                "내일 새벽 1시 운동", "2026-11-15 01:00 30 운동");
    }

    @Test
    void T_PARSE_6_pastAndYearlessDates() {
        check("어제 3시 보고서", "2026-11-13 15:00 30 보고서", "3월 3일 개강", "2027-03-03 null 30 개강",
                "10일 은행", "2026-12-10 null 30 은행");
    }

    @Test
    void T_PARSE_11_roundsToFive() {
        check("3시 7분 회의", "2026-11-20 15:05 30 회의", "2시간 뒤 전화", "2026-11-14 17:25 30 전화");
    }

    @Test
    void T_PARSE_14_weekStart() {
        assertEquals(d(11, 16), draft("다음 주 과제", NOW, DayOfWeek.MONDAY).date());
        assertEquals(d(11, 15), draft("다음 주 과제", NOW, DayOfWeek.SUNDAY).date());
    }

    @Test
    void T_PARSE_7_periodsAndTimeRanges() {
        TaskDraft friday = draft("금요일까지 자소서", NOW, DayOfWeek.MONDAY);
        assertEquals(List.of(d(11, 14), d(11, 20), "자소서"), List.of(friday.date(), friday.dueDate(), friday.title()));
        TaskDraft trip = draft("10일부터 12일까지 여행", NOW, DayOfWeek.MONDAY);
        assertEquals(List.of(d(12, 10), d(12, 12), "여행"), List.of(trip.date(), trip.dueDate(), trip.title()));
        check("3시부터 5시까지 회의", "2026-11-20 15:00 120 회의", "내일 오후 3시부터 5시까지 회의", "2026-11-15 15:00 120 회의");
    }

    @Test
    void T_PARSE_8_repeats() {
        TaskDraft english = draft("매주 월수금 7시 영어", NOW, DayOfWeek.MONDAY);
        assertEquals(List.of(Repeat.weekly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), d(11, 16), d(12, 14)),
                List.of(english.repeat(), english.date(), english.repeatEnd()));
        TaskDraft daily = draft("매일 운동", NOW, DayOfWeek.MONDAY);
        assertEquals(List.of(Repeat.DAILY, d(12, 12)), List.of(daily.repeat(), daily.repeatEnd()));
        check("매주 월수금 7시 영어", "2026-11-16 19:00 30 영어", "매일 운동", "2026-11-14 null 30 운동",
                "격주 월요일 운동", "2026-11-20 null 30 격주 월요일 운동");
    }

    @Test
    void T_PARSE_13_checksStayInDraft() {
        assertEquals(List.of(new FieldError(FieldError.Id.DUE_BEFORE_TODAY, "마감일이 오늘보다 전이에요")),
                draft("어제까지 보고서", NOW, DayOfWeek.MONDAY).validate());
        assertEquals(List.of(new FieldError(FieldError.Id.START_END, TaskDraft.END_PROBLEM)),
                draft("새벽 3시 50분 과제", NOW, DayOfWeek.MONDAY).validate());
    }

    @Test
    void T_PARSE_10_partOfDayAndPossessive() {
        check("점심 약속", "2026-11-20 null 30 점심 약속", "오늘 저녁 운동", "2026-11-14 null 30 저녁 운동",
                "오늘의 일기", "2026-11-20 null 30 오늘의 일기");
    }

    @Test
    void T_PARSE_12_lengthWords() {
        check("통계 과제 2시간", "2026-11-20 null 120 통계 과제", "내일 3시 회의 1시간 반", "2026-11-15 15:00 90 회의",
                "3분 명상", "2026-11-20 null 10 명상", "2시간 30분 3시간", "2026-11-20 null 30 2시간 30분 3시간");
    }

    @Test
    void T_PARSE_16_morningAfternoonAlone() {
        check("오후 수업", "2026-11-20 null 30 오후 수업", "오전 공부", "2026-11-20 null 30 오전 공부",
                "내일 오후 운동", "2026-11-15 null 30 오후 운동");
    }

    @Test
    void T_PARSE_17_dateWordInsideWord() {
        check("3월호 반납", "2026-11-20 null 30 3월호 반납", "오늘도 운동", "2026-11-14 null 30 운동",
                "3시에 회의", "2026-11-20 15:00 30 회의");
    }

    @Test
    void T_PARSE_22_commonTitlesStayAsTyped() {
        for (String title : List.of("팀 회의", "1:1 면담", "2학기 계획", "3장 복습", "OS 과제 3", "알고리즘 5주차", "1차 면접 준비",
                "PT 3회", "영단어 50개", "책 30쪽 읽기", "D-3 과제", "2024 회고", "생일 선물 사기", "3일 연속 운동", "100일 기념 선물",
                "점심 약속", "저녁에 장보기", "아침 운동", "새벽 운동", "밤 산책", "퇴근 후 운동", "중간고사 공부", "1교시 수업",
                "오늘의 일기", "오후 수업", "오전 공부", "3월호 반납")) {
            assertEquals(new Parsed(title, null, null, null, null, null), ScheduleParser.parse(title, NOW, DayOfWeek.MONDAY), title);
        }
    }

    @Test
    void T_PARSE_19_decimalHoursAndDuring() {
        check("통계 과제 1.5시간", "2026-11-20 null 90 통계 과제", "2시간 동안 회의", "2026-11-20 null 120 회의",
                "2시간 뒤 전화", "2026-11-14 17:25 30 전화");
    }

    @Test
    void T_PARSE_18_tildeAndPastMidnightRanges() {
        check("3시~5시 회의", "2026-11-20 15:00 120 회의", "밤 11시부터 1시까지 공부", "2026-11-20 23:00 120 공부");
    }

    @Test
    void T_PARSE_20_nightFourIsNextDay() {
        check("밤 4시 과제", "2026-11-21 04:00 30 과제");
        assertEquals("11월 21일(토) 04:00으로 넣어요",
                ScheduleParser.parse("밤 4시 과제", NOW, DayOfWeek.MONDAY).preview(d(11, 20), 30, NOW, DayOfWeek.MONDAY));
    }

    @Test
    void T_PARSE_21_repeatStartsAtNextComingTime() {
        check("매일 7시 운동", "2026-11-14 19:00 30 운동", "다음 주 월요일부터 매일 7시 운동", "2026-11-16 19:00 30 운동");
    }

    @Test
    void T_PARSE_23_twoDateWordsJoinedByWords() {
        for (String text : List.of("월요일이나 화요일 회의", "오후 3시에서 5시까지 회의", "금요일과 토요일 회의", "3시랑 4시 사이 회의")) {
            assertEquals(new Parsed(text, null, null, null, null, null), ScheduleParser.parse(text, NOW, DayOfWeek.MONDAY), text);
        }
    }

    @Test
    void T_PARSE_24_lengthBeforeAgoIsRelativeTime() {
        check("1시간 반 뒤 전화", "2026-11-14 16:55 30 전화", "1시간 30분 뒤 전화", "2026-11-14 16:55 30 전화");
    }

    @Test
    void T_PARSE_25_colloquialWeekAndMonth() {
        for (String text : List.of("요번주안에 당근 지원", "요번 주 안에 자소서", "요번 주까지 자소서", "요번달 안에 자소서", "이달 안에 보고서",
                "이달 내로 보고서", "이달 말까지 보고서", "이달까지 보고서", "이 달 안에 보고서")) {
            TaskDraft t = draft(text, NOW, DayOfWeek.MONDAY);
            String title = text.contains("당근") ? "당근 지원" : text.substring(text.lastIndexOf(' ') + 1);
            LocalDate due = text.contains("주") ? d(11, 15) : d(11, 30);
            assertEquals(List.of(d(11, 14), due, title), Arrays.asList(t.date(), t.dueDate(), t.title()), text);
        }
        assertEquals("11월 14일(토)부터 11월 15일(일)까지 기간 할 일로 넣어요",
                ScheduleParser.parse("요번주안에 당근 지원", NOW, DayOfWeek.MONDAY).preview(d(11, 20), 30, NOW, DayOfWeek.MONDAY));
        assertEquals("11월 14일(토)부터 11월 30일(월)까지 기간 할 일로 넣어요",
                ScheduleParser.parse("이달 안에 보고서", NOW, DayOfWeek.MONDAY).preview(d(11, 20), 30, NOW, DayOfWeek.MONDAY));
        LocalDateTime tuesday = LocalDateTime.of(2026, 12, 1, 14, 0);
        assertEquals(List.of(d(12, 6), d(12, 5)), Arrays.asList(draft("요번주안에 당근 지원", tuesday, DayOfWeek.MONDAY).dueDate(),
                draft("요번주안에 당근 지원", tuesday, DayOfWeek.SUNDAY).dueDate()));
    }

    @Test
    void T_PARSE_26_monthAndWeekWordsInsideWords() {
        for (String text : List.of("이달의 일기", "요번에 할 일", "요번 달력 정리", "이번 달력 정리", "이번 주도권 회의",
                "이번 주안점 정리", "이번 주내 정리")) {
            assertEquals(new Parsed(text, null, null, null, null, null), ScheduleParser.parse(text, NOW, DayOfWeek.MONDAY), text);
        }
    }

    @Test
    void T_PARSE_27_nonDateWordBesideDateWord() {
        check("이번 주의 회의 내일 3시", "2026-11-15 15:00 30 이번 주의 회의", "이번 달력 정리 내일 3시", "2026-11-15 15:00 30 이번 달력 정리");
    }
}
