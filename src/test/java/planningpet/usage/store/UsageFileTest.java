package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 사용 로그 파일(docs/research/usage-log.md 3절 "기기 안 어디에 쓰나"). */
class UsageFileTest {
    @TempDir
    Path folder;

    /** 설치 id는 처음에 만들어 두고 다음 실행도 같은 값을 읽는다. 파일이 비었으면 새로 만든다. */
    @Test
    void installIdStays() throws IOException {
        String first = UsageFile.installId(folder);
        assertEquals(first, UsageFile.installId(folder));
        Files.writeString(folder.resolve("usage/install-id"), "  \n");
        String next = UsageFile.installId(folder);
        assertNotEquals(first, next);
        assertEquals(36, next.length());
    }
}
