package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 사용 로그 파일(docs/research/usage-log.md 3절 "기기 안 어디에 쓰나"). */
class UsageFileTest {
    @TempDir
    Path folder;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-19T01:00:00Z"), ZoneId.of("Asia/Seoul"));

    /** 앱 데이터 폴더의 usage/달/events.jsonl에 받은 차례대로 한 줄씩 쓴다. 닫은 뒤에 온 줄은 버린다. */
    @Test
    void appendsLinesToMonthFile() throws IOException {
        UsageFile f = UsageFile.open(folder, clock);
        f.write("{\"순번\": 1}");
        f.write("{\"순번\": 2}");
        f.close();
        f.write("{\"순번\": 3}");
        UsageFile again = UsageFile.open(folder, clock);
        again.write("{\"순번\": 1, \"다음 실행\": true}");
        again.close();
        assertEquals(List.of("{\"순번\": 1}", "{\"순번\": 2}", "{\"순번\": 1, \"다음 실행\": true}"),
                Files.readAllLines(folder.resolve("usage/2026-12/events.jsonl")));
    }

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

    /** 폴더를 만들 수 없는 곳이면 이번 실행에만 쓰는 값을 돌려주고, 쓰기는 조용히 버린다. */
    @Test
    void unwritableFolderDoesNotThrow() throws IOException {
        Path file = Files.writeString(folder.resolve("파일"), "폴더가 아니다");
        String id = UsageFile.installId(file);
        assertEquals("임시-", id.substring(0, 3));
        UsageFile f = UsageFile.open(file, clock);
        f.write("{}");
        f.close();
    }
}
