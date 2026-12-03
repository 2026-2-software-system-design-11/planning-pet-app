package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;

/** 쓰는 스레드(D-160, 06 37번). */
class FileUsageLogTest {
    private static final RunInfo INFO = new RunInfo("1.0.4", "macos", "installer", false);
    @TempDir
    Path data;

    private FileUsageLog open() {
        return FileUsageLog.open(data, Clock.systemUTC(), INFO);
    }

    private static void add(FileUsageLog log, String name) {
        log.add(ZonedDateTime.now(), Event.of(name));
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> all = Files.list(data.resolve("usage"))) {
            return all.filter(p -> p.toString().endsWith(".jsonl")).toList();
        }
    }

    private UsageFile read() throws IOException {
        return UsageFile.read(files().stream().findFirst().orElseThrow(IOException::new));
    }

    private static List<Long> oneTo(long n) {
        return LongStream.rangeClosed(1, n).boxed().toList();
    }

    @Test
    void T_USE_5_numberedInOrder() throws IOException {
        FileUsageLog log = open();
        List.of("a", "b", "c").forEach(n -> add(log, n));
        log.close();
        log.close();
        add(log, "late");
        UsageFile f = read();
        assertEquals(List.of(oneTo(3), List.of("a", "b", "c")), List.of(f.seqs(), f.events().stream().map(e -> e.get("e")).toList()));
        assertEquals(List.of(3L, 0L, 0L), List.of(f.end().get("last"), f.end().get("lost"), f.end().get("write_failures")));
    }
}
