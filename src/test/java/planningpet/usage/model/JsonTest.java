package planningpet.usage.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 사용 로그 한 줄의 JSON(docs/research/usage-log.md 3절). */
class JsonTest {
    @Test
    void writesInOrderWithNullsAndEscapes() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("아이템", "YARN_BALL");
        inner.put("결과", null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("순번", 3L);
        m.put("저장", true);
        m.put("글", "따옴표\" 빗금\\ 줄\n탭\t" + (char) 1);
        m.put("대상", inner);
        m.put("빈 것", Map.of());
        assertEquals("{\"순번\": 3, \"저장\": true, \"글\": \"따옴표\\\" 빗금\\\\ 줄\\n탭\\t\\u0001\", "
                + "\"대상\": {\"아이템\": \"YARN_BALL\", \"결과\": null}, \"빈 것\": {}}", Json.of(m));
    }
}
