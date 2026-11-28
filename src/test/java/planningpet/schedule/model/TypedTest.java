package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import planningpet.schedule.model.Typed.Read;

/** 06 32번 검사 줄과 docs/porting/typed.md C1a, C1b의 경계. */
class TypedTest {
    private static final String MOST = "최대 720분(12시간)까지 넣을 수 있어요";
    private static final String LEAST = "최소 10분부터 넣을 수 있어요";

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

    @Test
    void E_TYPE_5_fill() {
        assertEquals("00:00", Typed.fill("0"));
        assertNull(Typed.fill("9"));
        assertEquals("14:30", Typed.fill("14:3"));
        assertEquals("00:00(다음 날)", Typed.fill("00:00(다"));
        assertNull(Typed.fill(""));
        assertEquals("13:00", Typed.fill("1"));
    }
}
