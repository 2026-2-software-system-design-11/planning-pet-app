package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;

/** 이 실행의 기록 파일(D-160). */
class RunFileTest {
    private static final ZonedDateTime AT = ZonedDateTime.parse("2026-12-04T09:12:03.101+09:00[Asia/Seoul]");
    @TempDir
    Path data;
    private RunFile run;

    private Path folder() { return data.resolve("usage"); }

    private Path file() { return folder().resolve("run-20261204T001203Z-1f3a.jsonl"); }

    private RunFile open() {
        run = new RunFile(folder(), "1f3a", AT, new RunInfo("1.0.4", "macos", "installer", false));
        return run;
    }

    @AfterEach
    void close() throws IOException {
        if (run != null) {
            run.close();
        }
    }

    private static List<RunFile.Entry> events(long... seqs) {
        return Arrays.stream(seqs).mapToObj(s -> new RunFile.Entry(s, AT, s, Event.of("x"))).toList();
    }

    private UsageFile read() throws IOException { return UsageFile.read(file()); }

    private static Object head(UsageFile f, int i, String name) { return f.heads().get(i).get(name); }

    @Test
    void headAndEvents() throws IOException {
        open().write(List.of());
        assertEquals(1, read().heads().size());
        run.write(events(1, 2));
        run.write(events(3));
        UsageFile f = read();
        assertEquals(List.of(1, List.of(1L, 2L, 3L), 0), List.of(f.heads().size(), f.seqs(), f.dropped()));
        assertEquals(List.of("created", false), List.of(head(f, 0, "install_state"), head(f, 0, "is_internal")));
        assertEquals(5, Files.readString(file()).split("\n", -1).length);
    }
}
