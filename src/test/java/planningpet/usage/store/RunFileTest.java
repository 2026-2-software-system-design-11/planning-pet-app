package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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
    void headEventsAndEnd() throws IOException {
        open().write(List.of());
        assertEquals(1, read().heads().size());
        run.write(events(1, 2));
        run.write(events(3));
        run.end(3, 0, 0);
        UsageFile f = read();
        assertEquals(List.of(1, List.of(1L, 2L, 3L), 3L, 0), List.of(f.heads().size(), f.seqs(), f.end().get("last"), f.dropped()));
        assertEquals(List.of("created", "held", false), List.of(head(f, 0, "install_state"), head(f, 0, "lock"), head(f, 0, "is_internal")));
        assertEquals(6, Files.readString(file()).split("\n", -1).length);
    }

    @Test
    void internalMark() throws IOException {
        Files.createDirectories(folder());
        Files.createFile(folder().resolve("internal"));
        open().write(List.of());
        assertEquals(true, head(read(), 0, "is_internal"));
    }

    /** 닫을 때까지 잠근다. */
    @Test
    void lockedWhileOpen() throws IOException {
        open().write(List.of());
        try (FileChannel other = FileChannel.open(file(), StandardOpenOption.READ)) {
            assertThrows(OverlappingFileLockException.class, () -> other.tryLock(RunFile.LIVE_AT, 1, true));
            run.close();
            assertTrue(other.tryLock(RunFile.LIVE_AT, 1, true).isValid());
        }
    }
}
