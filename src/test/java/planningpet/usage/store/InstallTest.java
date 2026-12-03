package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.usage.model.Ref;

/** 설치 값(D-160). */
class InstallTest {
    /** 가명은 종류와 id와 소금값으로 정해지고 id가 들어 있지 않다. */
    @Test
    void hashesDependOnKindIdAndSalt() {
        Install one = new Install("i", "00".repeat(32), Install.State.KEPT);
        String task = one.hash(Ref.task("a"));
        assertEquals("1d733ba280c480ca", task); // python의 hmac으로 셈한 "task:a"의 값.
        assertEquals(4, Set.of(task, one.hash(Ref.task("b")), one.hash(Ref.series("a")),
                new Install("i", "01".repeat(32), Install.State.KEPT).hash(Ref.task("a"))).size());
    }
}
