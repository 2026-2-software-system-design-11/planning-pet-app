package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 06 33번 draft. 고른 날 11-20, 칩 30분, 오늘 11-14. */
class ParsedTest {
    private static TaskDraft draft(Parsed p) {
        return p.draft(d(11, 20), 30, d(11, 14));
    }

    @Test
    void T_PARSE_2_nothingReadIsTodaysQuickAdd() {
        TaskDraft t = draft(new Parsed("팀 회의", null, null, null, null, null));
        assertEquals(Arrays.asList(Kind.TASK, "팀 회의", Category.OTHER, d(11, 20), null, null, 30, "", null, null, false,
                d(11, 14)), Arrays.asList(t.kind(), t.title(), t.category(), t.date(), t.dueDate(), t.startTime(),
                t.durationMinutes(), t.memo(), t.repeat(), t.repeatEnd(), t.nextDay(), t.today()));
    }

    @Test
    void T_PARSE_3_readValuesWin() {
        TaskDraft t = draft(new Parsed("과제", d(11, 15), 24 * 60 + 60, 90, null, null));
        assertEquals(List.of(d(11, 15), LocalTime.of(1, 0), true, 90),
                List.of(t.date(), t.startTime(), t.nextDay(), t.durationMinutes()));
    }

    @Test
    void T_PARSE_7_periodKeepsDue() {
        TaskDraft t = draft(new Parsed("자소서", d(11, 14), null, null, d(11, 20), null));
        assertEquals(List.of(d(11, 14), d(11, 20)), List.of(t.date(), t.dueDate()));
    }

    @Test
    void T_PARSE_8_repeatEndsInFourWeeks() {
        TaskDraft t = draft(new Parsed("운동", d(11, 14), null, null, null, Repeat.DAILY));
        assertEquals(List.of(Repeat.DAILY, d(12, 12)), List.of(t.repeat(), t.repeatEnd()));
    }

    @Test
    void T_PARSE_15_preview() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 14, 15, 23);
        String[] said = {"내일 오후 3시 팀 회의", "11월 15일(일) 15:00으로 넣어요", "내일 과제", "11월 15일(일)에 넣어요",
            "새벽 1시 과제", "11월 20일(금) 01:00(다음 날)로 넣어요", "통계 과제 2시간", "11월 20일(금), 120분으로 넣어요",
            "금요일까지 자소서", "11월 14일(토)부터 11월 20일(금)까지 기간 할 일로 넣어요",
            "매주 월수금 7시 영어", "11월 16일(월)부터 매주 월, 수, 금 19:00으로 넣어요. 12월 14일(월)에 끝나요",
            "어제 3시 보고서", "11월 13일(금) 15:00으로 넣어요. 지금보다 전이에요", "팀 회의", null};
        for (int i = 0; i < said.length; i += 2) {
            Parsed p = ScheduleParser.parse(said[i], now, DayOfWeek.MONDAY);
            assertEquals(said[i + 1], p.preview(d(11, 20), 30, now, DayOfWeek.MONDAY), said[i]);
        }
        Parsed sunday = ScheduleParser.parse("매주 월일 운동", now, DayOfWeek.SUNDAY);
        assertEquals("11월 15일(일)부터 매주 일, 월 넣어요. 12월 13일(일)에 끝나요", sunday.preview(d(11, 20), 30, now, DayOfWeek.SUNDAY));
    }
}
