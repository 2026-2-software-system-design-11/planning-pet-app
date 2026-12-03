package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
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
    private final FakeDisk disk = new FakeDisk();
    private RunFile run;

    /** 남은 자리, 시각, 다음 쓰기에서 쓰고 실패할 바이트 수(음수면 실패하지 않음). */
    static final class FakeDisk extends RunFile.Disk {
        long usable = RunFile.ROOM;
        long nanos;
        int failAfter = -1;

        @Override
        void write(FileChannel ch, ByteBuffer text) throws IOException {
            if (failAfter >= 0) {
                super.write(ch, text.slice(0, failAfter));
                failAfter = -1;
                throw new IOException("쓰기 실패");
            }
            super.write(ch, text);
        }

        @Override
        long usable(Path folder) {
            return usable;
        }

        @Override
        long nanos() {
            return nanos;
        }
    }

    private Path folder() { return data.resolve("usage"); }

    private Path file() { return folder().resolve("run-20261204T001203Z-1f3a.jsonl"); }

    private RunFile open() {
        run = new RunFile(folder(), "1f3a", AT, new RunInfo("1.0.4", "macos", "installer", false), disk);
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
        assertTrue(open().write(List.of()));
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

    /** 어디서 끊겨도 다시 쓰면 모두 한 번씩 있고, 덜 쓴 줄은 읽는 쪽이 버린다. */
    @Test
    void cutWritesAreWrittenAgain() throws IOException {
        for (int cut = 0; cut < 150; cut += 7) {
            Files.deleteIfExists(file());
            open();
            disk.failAfter = cut;
            assertThrows(IOException.class, () -> run.write(events(1, 2)));
            disk.failAfter = -1;
            run.write(List.of());
            disk.failAfter = cut;
            assertThrows(IOException.class, () -> run.write(events(1, 2)));
            run.write(events(1, 2));
            run.end(2, 0, 2);
            UsageFile f = read();
            assertEquals(List.of(1, List.of(1L, 2L), 2L), List.of(f.heads().size(), f.seqs(), f.end().get("last")), "끊긴 자리 " + cut);
            assertTrue(f.dropped() <= 2);
            run.close();
        }
    }

    /** 남은 자리가 모자라면 쓰지 않고, 10초에 한 번까지 다시 본다. */
    @Test
    void waitsForRoom() throws IOException {
        disk.usable = RunFile.ROOM - 1;
        assertFalse(open().write(events(1)));
        run.end(1, 0, 0);
        assertFalse(Files.exists(file()));
        disk.usable = RunFile.ROOM;
        disk.nanos = 9_999_999_999L;
        assertFalse(run.write(events(1)));
        disk.nanos++;
        assertTrue(run.write(events(1)));
        assertEquals(List.of(1L), read().seqs());
    }

    /** 폴더를 만들 수 없으면 던지고, 만들 수 있게 된 뒤 다시 부르면 쓴다. */
    @Test
    void folderThatCannotBeMade() throws IOException {
        Files.createFile(folder());
        assertThrows(IOException.class, () -> open().write(events(1)));
        Files.delete(folder());
        assertTrue(run.write(events(1)));
        assertEquals(List.of(1L), read().seqs());
    }

    private void deleteAll() throws IOException {
        try (Stream<Path> all = Files.list(folder())) {
            for (Path p : all.toList()) {
                Files.delete(p);
            }
        }
        Files.delete(folder());
    }

    /** 켜 둔 사이 폴더를 지우면 같은 이름과 같은 설치 값으로 다시 만든다. */
    @Test
    void deletedWhileOpen() throws IOException {
        open().write(events(1));
        Object id = head(read(), 0, "install_id");
        String install = Files.readString(folder().resolve(Install.FILE));
        deleteAll();
        run.write(events(2));
        run.write(events(3));
        UsageFile f = read();
        assertEquals(List.of(1, List.of(2L, 3L), id, true), List.of(f.heads().size(), f.seqs(), head(f, 0, "install_id"), head(f, 0, "reopened")));
        assertEquals(install, Files.readString(folder().resolve(Install.FILE)));
    }

    /** 다시 만드는 사이 다른 앱이 다른 설치 값을 두었으면 덮지 않고, 이 실행의 값도 바꾸지 않는다. */
    @Test
    void anotherInstallValueWhileDeleted() throws IOException {
        open().write(events(1));
        Object id = head(read(), 0, "install_id");
        deleteAll();
        Files.createDirectory(folder());
        Install theirs = Install.fresh().open(folder(), "other");
        run.write(events(2));
        assertEquals(List.of(id, "memory"), List.of(head(read(), 0, "install_id"), head(read(), 0, "install_state")));
        assertNotEquals(id, theirs.id());
        assertEquals(theirs.id(), Install.fresh().open(folder(), "other2").id());
    }
}
