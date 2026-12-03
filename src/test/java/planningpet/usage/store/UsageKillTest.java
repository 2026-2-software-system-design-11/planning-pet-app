package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;

/** T-USE-8, T-USE-9. 새 JVM의 Loop를 기록 도중 강제 종료(SIGKILL)하고 읽기를 다섯 번 되풀이한다. 창을 열지 않는다. */
class UsageKillTest {
    @TempDir
    Path data;

    private Path file() throws IOException { return files().iterator().next(); }

    /** 다른 프로세스가 잠그고 있는가. */
    private static boolean live(Path file) throws IOException {
        try (FileChannel ch = FileChannel.open(file, StandardOpenOption.READ); FileLock lock = ch.tryLock(RunFile.LIVE_AT, 1, true)) {
            return lock == null;
        }
    }

    /** 이 JVM에서 새 실행을 켰다 끄고 그 머리에 적힌 앞 실행의 끝과 켜져 있는 다른 실행의 수. */
    private List<Object> next() throws IOException {
        Set<Path> before = files();
        FileUsageLog.open(data, Clock.systemDefaultZone(), new RunInfo("1", "macos", "jar", false)).close();
        Set<Path> made = files();
        made.removeAll(before);
        assertEquals(1, made.size());
        Path file = made.iterator().next();
        Map<String, Object> head = UsageFile.read(file).heads().get(0);
        Files.delete(file);
        return List.of(head.get("prev_run_end"), head.get("other_runs_open"));
    }

    private Set<Path> files() throws IOException {
        try (Stream<Path> all = Files.list(data.resolve("usage"))) {
            return all.filter(p -> p.toString().endsWith(".jsonl")).collect(Collectors.toCollection(HashSet::new));
        }
    }

    @Test
    void T_USE_8_killWhileWriting() throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (int run = 0; run < 5; run++) {
            Process p = new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"),
                    Loop.class.getName(), data.toString()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream()));
            long made = 0;
            while (made < 200) {
                made = Long.parseLong(out.readLine());
            }
            Thread.sleep(1_000);
            Path file = file();
            assertTrue(live(file));
            assertEquals(List.of("running", 1L), next()); // T-USE-9
            p.toHandle().destroyForcibly();
            p.waitFor();
            UsageFile f = UsageFile.read(file);
            long last = f.seqs().size();
            assertTrue(last >= made, "파일의 " + last + "건, 1초 앞까지 만든 " + made + "건");
            assertEquals(LongStream.rangeClosed(1, last).boxed().toList(), f.seqs());
            assertEquals(List.of(1, "held"), List.of(f.heads().size(), f.heads().get(0).get("lock")));
            assertNull(f.end());
            assertEquals("unclean", f.outcome());
            assertFalse(live(file));
            assertEquals(List.of("unclean", 0L), next());
            Files.deleteIfExists(file);
            Files.deleteIfExists(Path.of(file + ".gz"));
        }
    }

    /** 새 JVM에서 도는 기록 되풀이. 1ms마다 하나를 적고 순번을 한 줄 찍는다. */
    static final class Loop {
        public static void main(String[] args) throws InterruptedException {
            FileUsageLog log = FileUsageLog.open(Path.of(args[0]), Clock.systemDefaultZone(), new RunInfo("1", "macos", "jar", false));
            for (long n = 1; ; n++) {
                log.add(ZonedDateTime.now(), Event.of("x").with("n", n));
                System.out.println(n);
                System.out.flush();
                Thread.sleep(1);
            }
        }
    }
}
