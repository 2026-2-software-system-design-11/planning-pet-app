package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static planningpet.schedule.model.Tasks.d;

import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import planningpet.schedule.model.Typed.Read;
import planningpet.schedule.model.Typed.Why;

/** 06 32번 검사 줄과 docs/porting/typed.md C1a, C1b의 경계. */
class TypedTest {
    private static final String MOST = "최대 720분(12시간)까지 넣을 수 있어요";
    private static final String LEAST = "최소 10분부터 넣을 수 있어요";
    private static final String DAY_END = "하루는 새벽 4시에 끝나서 03:55(다음 날)로 맞췄어요";
    private static final int NEXT = 24 * 60;

    @Test
    void T_TYPE_1_roundsToFive() {
        assertEquals(new Read(25, "5분 단위로 맞췄어요(25분)"), Typed.minutes("27"));
        assertEquals(new Read(75, null), Typed.minutes("75"));
    }

    @Test
    void T_TYPE_2_clampsToEnds() {
        assertEquals(new Read(720, MOST), Typed.minutes("730"));
        assertEquals(new Read(10, LEAST), Typed.minutes("5"));
    }

    @Test
    void T_TYPE_3_textThatIsNotMinutes() {
        for (String text : new String[] {"30abc", "점심"}) {
            Read read = Typed.minutes(text);
            assertTrue(read.rejected(), text);
            assertEquals(new Read(null, Typed.MINUTES_BAD), read, text);
        }
        assertEquals(new Read(30, null), Typed.minutes("30분"));
        assertEquals(new Read(30, "30분으로 읽었어요"), Typed.minutes("반시간"));
    }

    @Test
    void T_TYPE_4_hours() {
        assertEquals(new Read(60, null), Typed.minutes("1시간"));
        assertEquals(new Read(90, null), Typed.minutes("1시간 30분"));
        assertEquals(new Read(90, null), Typed.minutes("1시간 반"));
        assertEquals(new Read(90, null), Typed.minutes("1.5시간"));
        assertEquals(new Read(150, null), Typed.minutes("2시간 반"));
    }

    @Test
    void E_TYPE_1_moreThanSixDigits() {
        assertEquals(new Read(720, MOST), Typed.minutes("1234567"));
        assertEquals(new Read(720, MOST), Typed.minutes("999999"));
    }

    @Test
    void E_TYPE_2_fractionalHoursRound() {
        assertEquals(new Read(75, "5분 단위로 맞췄어요(75분)"), Typed.minutes("1.234시간"));
        assertEquals(new Read(10, LEAST), Typed.minutes("0.1시간"));
        assertEquals(new Read(720, "5분 단위로 맞췄어요(720분)"), Typed.minutes("11.99시간"));
    }

    @Test
    void E_TYPE_3_spaces() {
        assertEquals(new Read(90, null), Typed.minutes(" 1 시간  반 "));
        assertEquals(new Read(90, null), Typed.minutes("90 분"));
        assertEquals(new Read(30, "30분으로 읽었어요"), Typed.minutes("반 시간"));
    }

    @Test
    void E_TYPE_4_fourDigitHours() {
        assertEquals(new Read(null, Typed.MINUTES_BAD), Typed.minutes("1000시간"));
        assertEquals(new Read(720, MOST), Typed.minutes("999시간"));
        assertEquals(new Read(null, Typed.MINUTES_BAD), Typed.minutes("1.2345시간"));
    }

    /** 11-18(수), 마감 없는 시작 시각 칸. */
    private static Read start(String text) {
        return Typed.start(text, d(18), null);
    }

    @Test
    void T_TYPE_5_startRoundsToFive() {
        assertEquals(new Read(545, "5분 단위로 맞췄어요(09:05)"), start("09:03"));
        assertEquals(new Read(1435, "5분 단위로 맞췄어요(23:55)"), start("23:58"));
        assertEquals(new Read(540, null), start("09:00"));
    }

    /** 받지 않았거나 맞춘 까닭(docs/data/events-c.md). */
    @Test
    void why() {
        assertEquals(Arrays.asList(null, Why.UNREADABLE, Why.HALF_HOUR, Why.UNDER_MIN, Why.OVER_MAX, Why.STEP),
                Stream.of("25", "30abc", "반시간", "5", "730", "27").map(t -> Typed.minutes(t).why()).toList());
        assertEquals(Arrays.asList(null, Why.UNREADABLE, Why.STEP, Why.DAY_END, Why.NEXT_DAY, Why.MIDNIGHT_AM, Why.AM_DROPPED, Why.AFTERNOON),
                Stream.of("14", "점심", "09:03", "04:10(다음 날)", "밤 4시", "오전 12시", "오전 14시", "7:30").map(t -> start(t).why()).toList());
        assertEquals(Why.DUE_LIMIT, Typed.start("밤 4시", d(18), d(18)).why());
    }

    @Test
    void T_TYPE_6_pastDayEnd() {
        assertEquals(new Read(NEXT + 235, DAY_END), start("04:10(다음 날)"));
    }

    @Test
    void T_TYPE_7_shortNumbers() {
        assertEquals(new Read(840, null), start("14"));
        assertEquals(new Read(540, null), start("9"));
        assertEquals(new Read(870, null), start("1430"));
        assertEquals(new Read(570, null), start("930"));
        assertEquals(new Read(780, null), start("1"));
        assertEquals(new Read(1140, null), start("7"));
    }

    @Test
    void T_TYPE_9_unreadableStart() {
        for (String text : new String[] {"25:00", "09:75", "점심"}) {
            Read read = start(text);
            assertTrue(read.rejected(), text);
            assertEquals(new Read(null, Typed.START_BAD), read, text);
        }
    }

    @Test
    void E_TYPE_5_fill() {
        assertEquals("00:00", Typed.fill("0"));
        assertNull(Typed.fill("9"));
        assertEquals("14:30", Typed.fill("14:3"));
        assertEquals("00:00(다음 날)", Typed.fill("00:00(다"));
        assertNull(Typed.fill(""));
        assertEquals("13:00", Typed.fill("1"));
        assertEquals(new Read(870, null), start("14:3"));
        assertEquals(new Read(NEXT, null), start("00:00(다"));
    }

    @Test
    void T_TYPE_8_spokenTimes() {
        String[] texts = {"오후 2시", "2시", "8시", "9시", "12시", "오후 2시 반", "2시 30분", "아침 7시",
            "저녁 7시", "밤 9시", "낮 12시", "낮 11시", "새벽 1시", "밤 2시", "밤 12시", "새벽 5시"};
        int[] minutes = {840, 840, 1200, 540, 720, 870, 870, 420,
            1140, 1260, 720, 660, NEXT + 60, NEXT + 120, NEXT, 300};
        for (int i = 0; i < texts.length; i++) {
            assertEquals(new Read(minutes[i], null), start(texts[i]), texts[i]);
        }
    }

    @Test
    void T_TYPE_11_afternoonNumbersAndReason() {
        assertEquals(new Read(1170, "19:30으로 읽었어요"), start("730"));
        assertEquals(new Read(1170, "19:30으로 읽었어요"), start("7:30"));
        assertEquals(new Read(450, null), start("0730"));
        assertEquals(new Read(870, null), start("오후 2:30"));
        assertEquals(new Read(870, null), start("2시 30"));
        assertEquals(new Read(840, "오전을 빼고 14:00으로 읽었어요"), start("오전 14시"));
        assertEquals(new Read(720, null), start("아침 12시"));
        assertEquals(new Read(NEXT + 5, "오전 12시는 밤 자정이라 00:05(다음 날)로 읽었어요"), start("오전 12시 3분"));
        assertEquals(new Read(NEXT + 235, DAY_END), start("03:58(다음 날)"));
    }

    @Test
    void E_TYPE_6_tailPastDayEnd() {
        assertEquals(new Read(NEXT + 235, DAY_END), start("14:00(다음 날)"));
        assertEquals(new Read(NEXT + 235, DAY_END), start("밤 4시(다음 날)"));
    }

    @Test
    void E_TYPE_7_zeroAndLateNight() {
        assertEquals(new Read(720, null), start("오후 0시"));
        assertEquals(new Read(NEXT, null), start("밤 0시"));
        assertEquals(new Read(1080, null), start("밤 6시"));
        assertEquals(new Read(1380, null), start("밤 11시"));
    }

    @Test
    void T_TYPE_10_spokenWordsThatChangeTheDay() {
        assertEquals(new Read(240, "19일(목) 04:00으로 읽었어요", 1), start("밤 4시"));
        assertEquals(new Read(300, "19일(목) 05:00으로 읽었어요", 1), start("밤 5시"));
        assertEquals(new Read(NEXT, "오전 12시는 밤 자정, 00:00(다음 날)로 읽었어요"), start("오전 12시"));
        assertEquals(new Read(840, null), start("오후 14시"));
    }

    @Test
    void T_TYPE_12_nightFourAtMonthEndOrDue() {
        assertEquals(new Read(240, "12월 1일(화) 04:00으로 읽었어요", 1), Typed.start("밤 4시", d(30), null));
        assertEquals(new Read(NEXT + 235, "마감(18일) 안에 두려고 03:55로 맞췄어요"), Typed.start("밤 4시", d(18), d(18)));
    }

    @Test
    void E_TYPE_8_nightFourAtYearEnd() {
        assertEquals(new Read(240, "1월 1일(금) 04:00으로 읽었어요", 1), Typed.start("밤 4시", d(12, 31), null));
        assertEquals(new Read(240, "19일(목) 04:00으로 읽었어요", 1), Typed.start("밤 4시", d(18), d(19)));
    }
}
