package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 06 34번 T-RIG-2: 리그 parts.json을 읽는 한 줄 JSON 읽기. */
class RigJsonTest {
    @Test
    void tRig2OneLine() {
        assertEquals(Arrays.asList(Map.of("x", 164.0, "p", List.of(-2.5, 100.0)), "머리 \"모자\"\nA", true, false, null, List.of()),
                RigJson.parse(" [{\"x\":164,\"p\":[-2.5,1e2]},\"머리 \\\"모자\\\"\\n\\u0041\",true,false,null,[]] "));
        for (String bad : new String[] {"{\"a\":1", "{\"a\" 1}", "1 2", "nope"}) {
            assertThrows(IllegalArgumentException.class, () -> RigJson.parse(bad), bad);
        }
    }
}
