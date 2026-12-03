package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.usage.UsageFile;

/** 사용 기록 파일의 줄(D-160). */
class LinesTest {
    @Test
    void readingTakesOnlyWholeObjects() {
        for (String bad : new String[] {"", "1", "{\"a\":1,}", "{\"a\":1}x", "{\"a\":1 }", "{a:1}", "{\"a\":1,\"a\":2}"}) {
            assertNull(UsageFile.object(bad), bad);
        }
        assertEquals(Map.of("a", List.of(1L, "\"\n", true), "b", Map.of()), UsageFile.object("{\"a\":[1,\"\\\"\\u000a\",true],\"b\":{}}"));
    }
}
