package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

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
}
