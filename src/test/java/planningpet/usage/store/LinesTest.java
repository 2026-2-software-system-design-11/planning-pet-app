package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 사용 기록 파일의 줄(D-160). */
class LinesTest {
    private enum Place { HOME }

    private static final ZonedDateTime AT = ZonedDateTime.parse("2026-12-04T09:12:03.456789+09:00[Asia/Seoul]");

    private static String event(Event e) {
        return Lines.event(2, AT, 355, e, ref -> "h-" + ref.kind());
    }

    @Test
    void eventIsOneLine() {
        assertEquals("{\"seq\":2,\"t\":\"2026-12-04T09:12:03.456+09:00\",\"up\":355,\"day\":\"2026-12-04\",\"e\":\"task_completed\","
                + "\"p\":{\"task_ref\":\"h-TASK\",\"list\":\"home\",\"points\":10,\"sample\":false,\"due\":\"2026-12-31\","
                + "\"refs\":[\"h-SERIES\",3]}}\n",
                event(Event.of("task_completed").with("task_ref", Ref.task("t1")).with("list", Place.HOME).with("points", 10)
                        .with("sample", false).with("due", LocalDate.of(2026, 12, 31)).with("refs", List.of(Ref.series("s"), 3))));
    }

    /** 속성이 없으면 p가 없고, 04:00 앞은 전날이며, UTC의 오프셋도 적는다. */
    @Test
    void noPropsAppDayAndOffset() {
        assertEquals("{\"seq\":1,\"t\":\"2026-12-04T03:59:59.000+00:00\",\"up\":0,\"day\":\"2026-12-03\",\"e\":\"x\"}\n",
                Lines.event(1, ZonedDateTime.parse("2026-12-04T03:59:59Z"), 0, Event.of("x"), Ref::id));
    }

    @Test
    void readingTakesOnlyWholeObjects() {
        for (String bad : new String[] {"", "1", "{\"a\":1,}", "{\"a\":1}x", "{\"a\":1 }", "{a:1}", "{\"a\":1,\"a\":2}"}) {
            assertNull(UsageFile.object(bad), bad);
        }
        assertEquals(Map.of("a", List.of(1L, "\"\n", true), "b", Map.of()), UsageFile.object("{\"a\":[1,\"\\\"\\u000a\",true],\"b\":{}}"));
    }
}
