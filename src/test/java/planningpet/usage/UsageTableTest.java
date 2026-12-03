package planningpet.usage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UsageTableTest {
    private static final String HEAD = "{\"k\":\"run\",\"lock\":\"held\"}\n";

    private static String event(int seq, String name) {
        return "{\"seq\":" + seq + ",\"e\":\"" + name + "\"}\n";
    }

    /** 실행의 끝과 빠진 것, 이벤트의 수를 센다. 원본이 남은 줄인 파일은 세지 않고, 폴더의 자리는 찍지 않는다. */
    @Test
    void countsRunsAndEvents(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve("install.json"), "{}");
        Files.writeString(folder.resolve("run-1.jsonl"), HEAD + event(1, "a") + event(3, "b") + "{\"se");
        Files.writeString(folder.resolve("run-1.jsonl.gz"), "덜 줄인 것");
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(folder.resolve("run-2.jsonl.gz")))) {
            out.write((HEAD + event(1, "b") + event(2, "app_quit") + "{\"k\":\"end\",\"last\":4,\"lost\":2,\"write_failures\":0}\n").getBytes());
        }
        assertEquals(List.of(
                "run\toutcome\tevents\tmissing\tlost\tdropped",
                "run-1.jsonl\tunclean\t2\t1\t\t1",
                "run-2.jsonl.gz\tquit\t2\t2\t2\t0",
                "a\t1", "app_quit\t1", "b\t2"), UsageTable.lines(folder));
    }
}
