package planningpet.schedule.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import planningpet.schedule.model.Typed.Read;

/** 06 32번 검사 줄과 docs/porting/typed.md C1a의 경계. */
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
    }

    @Test
    void E_TYPE_1_moreThanSixDigits() {
        assertEquals(new Read(720, MOST), Typed.minutes("1234567"));
        assertEquals(new Read(720, MOST), Typed.minutes("999999"));
    }
}
