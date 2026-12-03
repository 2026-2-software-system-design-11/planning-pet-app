package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;

/** 쓰는 스레드(D-160, 06 37번). */
class FileUsageLogTest {
    private static final RunInfo INFO = new RunInfo("1.0.4", "macos", "installer", false);
    private static final FileUsageLog.Limits QUICK = new FileUsageLog.Limits(20, 60_000, 10_000, 10_000);
    @TempDir
    Path data;
    private final FakeDisk disk = new FakeDisk();

    /** 볼 때마다 10초가 지난 시계. 남은 자리, 실패할 쓰기의 수, 멈춘 쓰기, 디스크까지 보낸 횟수를 둔다. */
    static final class FakeDisk extends RunFile.Disk {
        final AtomicInteger forced = new AtomicInteger();
        final AtomicInteger fails = new AtomicInteger();
        final AtomicInteger looked = new AtomicInteger();
        /** 남은 만큼 쓰기가, 디스크까지 보내기가 Error를 낸다. */
        final AtomicInteger errors = new AtomicInteger();
        final AtomicInteger forceErrors = new AtomicInteger();
        final CountDownLatch stuck = new CountDownLatch(1);
        volatile boolean stick;
        /** 쓰기가 하나 걸러 실패한다. 실패부터다. */
        volatile boolean alternate;
        private boolean failedLast;
        volatile long usable = RunFile.ROOM;
        private long nanos;

        @Override
        void write(FileChannel ch, ByteBuffer text) throws IOException {
            if (stick) {
                try {
                    stuck.await();
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
            failedLast = alternate && !failedLast;
            if (failedLast) {
                throw new IOException("하나 걸러 실패");
            }
            if (errors.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
                super.write(ch, text.slice(0, text.limit() / 2));
                throw new OutOfMemoryError("쓰기 오류");
            }
            if (fails.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
                super.write(ch, text.slice(0, text.limit() / 2));
                throw new IOException("쓰기 실패");
            }
            super.write(ch, text);
        }

        @Override
        void force(FileChannel ch) {
            forced.incrementAndGet();
            if (forceErrors.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
                throw new OutOfMemoryError("보내기 오류");
            }
        }

        @Override
        long usable(Path folder) {
            looked.incrementAndGet();
            return usable;
        }

        @Override
        long nanos() {
            nanos += 10_000_000_000L;
            return nanos;
        }
    }

    private FileUsageLog open(FileUsageLog.Limits limits) {
        return FileUsageLog.open(data, Clock.systemUTC(), INFO, limits, disk);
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

    private boolean wrote(Predicate<UsageFile> what) {
        try {
            return what.test(read());
        } catch (IOException e) {
            return false;
        }
    }

    /** 검사가 넣은 이벤트의 순번. 파일이 알리는 collection_reported도 순번을 쓴다. */
    private static List<Long> added(UsageFile f) {
        return f.events().stream().filter(e -> !e.get("e").equals("collection_reported")).map(e -> (Long) e.get("seq")).toList();
    }

    private static List<Object> names(UsageFile f) {
        return f.events().stream().map(e -> e.get("e")).filter(e -> !e.equals("collection_reported")).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> reports(UsageFile f) {
        return f.events().stream().filter(e -> e.get("e").equals("collection_reported")).map(e -> new TreeMap<>((Map<String, Object>) e.get("p")))
                .map(p -> (Map<String, Object>) p).toList();
    }

    private static Map<String, Object> report(String cause, long from, long to, long dropped, Object retry, long kb) {
        return new TreeMap<>(Map.of("cause", cause, "seq_from", from, "seq_to", to, "pending", 0L, "dropped", dropped, "retry", retry, "file_kb", kb));
    }

    private static void until(BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 2_000 && !done.getAsBoolean(); i++) {
            Thread.sleep(5);
        }
        assertTrue(done.getAsBoolean());
    }

    private static List<Long> oneTo(long n) {
        return LongStream.rangeClosed(1, n).boxed().toList();
    }

    @Test
    void T_USE_5_numberedInOrder() throws IOException {
        FileUsageLog log = open(QUICK);
        List.of("a", "b", "c").forEach(n -> add(log, n));
        log.close();
        log.close();
        add(log, "late");
        UsageFile f = read();
        assertEquals(List.of(oneTo(3), List.of("a", "b", "c")), List.of(added(f), names(f)));
        assertEquals(List.of(4L, 0L, 0L), List.of(f.end().get("last"), f.end().get("lost"), f.end().get("write_failures")));
        assertEquals(List.of(report("close", 1, 3, 0, 0L, 0)), reports(f));
        assertEquals(oneTo(4), f.seqs());
        assertEquals(1, disk.forced.get());
    }

    /** 여러 스레드가 함께 불러도 순번이 빠지지 않고 파일의 차례가 순번의 차례다. */
    @Test
    void manyThreads() throws Exception {
        FileUsageLog log = open(QUICK);
        List<Thread> all = IntStream.range(0, 4).mapToObj(i -> new Thread(() -> IntStream.range(0, 1_000).forEach(n -> add(log, "x")))).toList();
        all.forEach(Thread::start);
        for (Thread t : all) {
            t.join();
        }
        log.close();
        assertEquals(oneTo(4_000), added(read()));
    }

    /** 쓰다 끊기면 들고 있다가 이어 쓴다. */
    @Test
    void failedWritesAreKept() throws Exception {
        disk.fails.set(3);
        FileUsageLog log = open(QUICK);
        add(log, "a");
        add(log, "b");
        until(() -> disk.fails.get() == 0);
        log.close();
        UsageFile f = read();
        assertEquals(List.of(List.of("a", "b"), 3L), List.of(names(f), f.end().get("write_failures")));
    }

    @Test
    void T_USE_6_writesOnceTheFolderCanBeWritten() throws Exception {
        Files.createFile(data.resolve("usage"));
        FileUsageLog log = open(QUICK);
        add(log, "a");
        Thread.sleep(100);
        assertTrue(Files.isRegularFile(data.resolve("usage")));
        Files.delete(data.resolve("usage"));
        until(() -> Files.isDirectory(data.resolve("usage")));
        add(log, "b");
        log.close();
        assertEquals(List.of("a", "b"), names(read()));
    }

    /** 끝까지 쓸 수 없으면 기록이 없고, 부른 쪽은 아무것도 겪지 않는다. */
    @Test
    void neverWritable() throws IOException {
        Files.writeString(data.resolve("usage"), "남의 글");
        FileUsageLog log = open(QUICK);
        add(log, "a");
        log.close();
        assertEquals("남의 글", Files.readString(data.resolve("usage")));
    }

    /** 들고 있을 수를 넘으면 새로 온 것을 버리고 센다. 그 순번은 빈다. */
    @Test
    void heldUpToALimit() throws Exception {
        disk.usable = 0;
        FileUsageLog log = open(new FileUsageLog.Limits(20, 10, 10_000, 3));
        for (int i = 0; i < 5; i++) {
            add(log, "x");
        }
        Thread.sleep(100);
        assertTrue(disk.looked.get() < 200, "쉬지 않고 다시 한다 " + disk.looked); // 20ms마다 한 번
        disk.usable = RunFile.ROOM;
        until(() -> disk.forced.get() > 0);
        add(log, "x");
        log.close();
        UsageFile f = read();
        assertEquals(List.of(1L, 2L, 3L, 6L, 7L, 8L), f.seqs());
        assertEquals(List.of(8L, 2L, 0L), List.of(f.end().get("last"), f.end().get("lost"), f.end().get("write_failures")));
        assertEquals(List.of(List.of(4L, 5L), "closed"), List.of(f.missing(), f.outcome()));
        Object retry = reports(f).get(0).get("retry");
        assertTrue((long) retry >= 2, "다시 해 본 수 " + retry);
        assertEquals(List.of(report("recovered", 1, 5, 2, retry, 0), report("close", 6, 7, 0, 0L, 0)), reports(f));
    }

    /** 쓰다가, 디스크까지 보내다가 난 Error는 쓰는 스레드를 멈추지 않는다. */
    @Test
    void errorDoesNotStopTheWriter() throws Exception {
        FileUsageLog log = open(QUICK);
        disk.errors.set(2);
        add(log, "x");
        until(() -> wrote(f -> !f.events().isEmpty()));
        disk.forceErrors.set(1);
        add(log, "window_hidden");
        until(() -> disk.forceErrors.get() == 0);
        add(log, "x");
        log.close();
        UsageFile f = read();
        assertEquals(List.of("x", "window_hidden", "x"), names(f));
        assertTrue((long) f.end().get("write_failures") >= 3, f.end().toString());
    }

    /** 남긴 것이 없으면 알리지 않고, 잇달아 알려도 순번이 이어진다. */
    @Test
    void reportsFollowEachOther() throws Exception {
        open(QUICK).close();
        assertEquals(List.of(List.of(), 0L), List.of(read().events(), read().end().get("last")));
        Files.delete(files().get(0));
        FileUsageLog log = open(QUICK);
        until(() -> wrote(f -> !f.heads().isEmpty()));
        for (int i = 1; i <= 3; i++) {
            int n = i;
            disk.fails.set(1);
            add(log, "x");
            until(() -> wrote(f -> reports(f).size() == n));
        }
        log.close();
        UsageFile f = read();
        assertEquals(oneTo(7), f.seqs());
        assertEquals(List.of(report("recovered", 1, 1, 0, 1L, 0), report("recovered", 2, 3, 0, 1L, 0), report("recovered", 4, 5, 0, 1L, 0),
                report("close", 6, 6, 0, 0L, 0)), reports(f).stream().peek(p -> p.put("file_kb", 0L)).toList());
    }

    /** 알림을 쓰다 실패한 것은 알리지 않아 쓰기가 하나 걸러 실패해도 파일이 자라지 않는다. */
    @Test
    void reportsDoNotFeedThemselves() throws Exception {
        FileUsageLog log = open(QUICK);
        until(() -> wrote(f -> !f.heads().isEmpty()));
        disk.alternate = true;
        add(log, "x");
        until(() -> wrote(f -> !reports(f).isEmpty()));
        Thread.sleep(300); // 다시 하기는 20ms마다다.
        disk.alternate = false;
        log.close();
        UsageFile f = read();
        assertEquals(List.of(report("recovered", 1, 1, 0, 1L, 0), report("close", 2, 2, 0, 1L, 0)), reports(f));
        assertEquals(oneTo(3), f.seqs());
    }

    /** 닫을 때의 알림을 쓰지 못해도 끝 줄은 쓴다. 그 순번은 비고 lost에 든다. */
    @Test
    void endLineSurvivesTheReport() throws Exception {
        for (AtomicInteger broken : List.of(disk.errors, disk.fails)) {
            FileUsageLog log = open(QUICK);
            add(log, "x");
            until(() -> wrote(f -> f.events().size() == 1));
            broken.set(1);
            log.close();
            UsageFile f = read();
            assertEquals(oneTo(1), f.seqs());
            assertEquals(List.of(2L, 1L, 1L), List.of(f.end().get("last"), f.end().get("lost"), f.end().get("write_failures")));
            Files.delete(files().get(0));
        }
    }

    /** 끝 줄을 쓰다 난 Error는 스레드 밖으로 나가지 않는다. */
    @Test
    void errorInTheEndLineStaysInside() throws Exception {
        List<Throwable> out = new CopyOnWriteArrayList<>();
        Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> out.add(e));
        try {
            FileUsageLog log = open(QUICK);
            add(log, "x");
            until(() -> wrote(f -> f.events().size() == 1));
            disk.errors.set(2); // 알림과 끝 줄
            log.close();
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(was);
        }
        assertEquals(List.of(), out);
        assertNull(read().end());
        assertEquals(oneTo(1), read().seqs());
    }

    /** 창을 숨긴 뒤와 쉬는 동안에만 디스크까지 보낸다. 쉬는 동안은 한 번이다. */
    @Test
    void forcedWhenHiddenOrIdle() throws Exception {
        FileUsageLog busy = open(QUICK);
        add(busy, "x");
        until(() -> wrote(f -> !f.events().isEmpty()));
        assertEquals(0, disk.forced.get());
        add(busy, "window_hidden");
        until(() -> disk.forced.get() == 1);
        busy.close();
        assertEquals(2, disk.forced.get());
        Files.delete(files().get(0)); // 줄이는 일도 디스크까지 보낸다.
        try (FileUsageLog idle = open(new FileUsageLog.Limits(20, 50, 10_000, 10))) {
            add(idle, "x");
            until(() -> disk.forced.get() == 3);
            Thread.sleep(200);
            assertEquals(3, disk.forced.get());
        }
    }

    /** 디스크가 멈춰도 부른 스레드는 기다리지 않고, 닫기는 정한 만큼만 기다린다. */
    @Test
    void stuckDiskDoesNotHoldTheCaller() throws Exception {
        disk.stick = true;
        FileUsageLog log = open(new FileUsageLog.Limits(20, 60_000, 100, 10));
        assertTimeout(Duration.ofSeconds(2), () -> IntStream.range(0, 1_000).forEach(i -> add(log, "x")));
        assertTimeout(Duration.ofSeconds(2), log::close);
        add(log, "late"); // 닫은 뒤에는 쓰지도 세지도 않는다.
        disk.stuck.countDown();
        until(() -> wrote(f -> f.end() != null));
        log.close();
        assertEquals(List.of(oneTo(10), 990L), List.of(added(read()), read().end().get("lost")));
    }

    /** T-USE-10: 켜면 끝난 실행을 줄인다. 줄이는 실행의 기록은 그대로 이어진다. */
    @Test
    void endedRunsArePackedWhileIdle() throws Exception {
        disk.usable = 2 * RunFile.ROOM; // 줄일 자리
        FileUsageLog first = open(QUICK);
        add(first, "a");
        first.close();
        Path ended = files().get(0);
        byte[] text = Files.readAllBytes(ended);
        Path gz = Path.of(ended + ".gz");
        FileUsageLog second = open(QUICK);
        until(() -> Files.exists(gz) && Files.notExists(ended));
        add(second, "b");
        second.close();
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(gz))) {
            assertArrayEquals(text, in.readAllBytes());
        }
        assertEquals(List.of(oneTo(1), "closed"), List.of(added(read()), read().heads().get(0).get("prev_run_end")));
    }

    /** 폴더가 한도에 닿으면 새 이벤트를 적지 않고 센다. 앞 기록은 그대로다. */
    @Test
    void fullFolderStopsNewEvents() throws Exception {
        Path big = Files.createDirectories(data.resolve("usage")).resolve("big");
        try (RandomAccessFile f = new RandomAccessFile(big.toFile(), "rw")) {
            f.setLength(RunPacker.FOLDER_MAX);
        }
        FileUsageLog log = open(QUICK);
        until(() -> wrote(f -> true));
        long[] added = {0};
        until(() -> {
            add(log, "x");
            added[0]++;
            return log.lost() > 0;
        });
        log.close();
        UsageFile f = read();
        assertEquals((Long) f.end().get("last"), f.seqs().size() + (Long) f.end().get("lost"));
        assertEquals(RunPacker.FOLDER_MAX, Files.size(big));
    }

    /** 이 실행의 파일이 한도에 닿으면 이미 받은 것까지 쓰고 끝 줄을 적는다. */
    @Test
    void fullRunStopsNewEvents() throws Exception {
        FileUsageLog log = open(QUICK);
        Event large = Event.of("x").with("n", Collections.nCopies(200, Long.MAX_VALUE));
        for (int i = 0; i < 4_300; i++) {
            log.add(ZonedDateTime.now(), large);
        }
        until(() -> {
            add(log, "late");
            return log.lost() > 0;
        });
        log.close();
        UsageFile f = read();
        assertTrue(Files.size(files().get(0)) >= RunPacker.RUN_MAX);
        long last = (Long) f.end().get("last") - 1;
        assertEquals(List.of(report("close", 1, last, (Long) f.end().get("lost"), 0L, RunPacker.RUN_MAX / 1024)), reports(f).stream()
                .peek(p -> p.computeIfPresent("file_kb", (k, kb) -> Math.min((Long) kb, RunPacker.RUN_MAX / 1024))).toList());
        assertEquals((Long) f.end().get("last"), f.seqs().size() + (Long) f.end().get("lost"));
    }

    @Test
    void T_USE_7_twoRunsTogether() throws IOException {
        FileUsageLog one = open(QUICK);
        FileUsageLog two = FileUsageLog.open(data, Clock.systemUTC(), INFO, QUICK, new FakeDisk());
        add(one, "a");
        add(two, "b");
        one.close();
        two.close();
        Set<Object> installs = new HashSet<>();
        Set<Object> runs = new HashSet<>();
        for (Path p : files()) {
            UsageFile f = UsageFile.read(p);
            installs.add(f.heads().get(0).get("install_id"));
            runs.add(f.heads().get(0).get("run_id"));
            assertEquals(oneTo(1), added(f));
        }
        assertEquals(List.of(2, 1, 2), List.of(files().size(), installs.size(), runs.size()));
    }
}
