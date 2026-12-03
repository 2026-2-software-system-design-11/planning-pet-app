package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.model.Ref;

/** 설치 값(D-160). */
class InstallTest {
    @TempDir
    Path folder;

    private Path file() { return folder.resolve(Install.FILE); }

    private List<String> names() throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.map(p -> p.getFileName().toString()).toList();
        }
    }

    @Test
    void madeOnceAndKept() throws IOException {
        Install first = Install.fresh().open(folder, "run1");
        Install second = Install.fresh().open(folder, "run2");
        assertEquals(List.of(Install.State.CREATED, Install.State.KEPT), List.of(first.state(), second.state()));
        assertEquals(List.of(first.id(), first.salt()), List.of(second.id(), second.salt()));
        assertEquals(List.of(Install.FILE), names());
        assertNotEquals(Install.fresh().salt(), Install.fresh().salt());
    }

    @Test
    void togetherAllGetTheSame() throws Exception {
        for (boolean linked : new boolean[] {true, false}) {
            Files.deleteIfExists(file());
            Set<String> seen = ConcurrentHashMap.newKeySet();
            CyclicBarrier start = new CyclicBarrier(8);
            CyclicBarrier linking = new CyclicBarrier(8);
            Install.Linker none = (link, existing) -> {
                wait(linking); // 모두 파일이 없음을 본 뒤에 만든다.
                throw new UnsupportedOperationException();
            };
            List<Thread> all = IntStream.range(0, 8).mapToObj(i -> new Thread(() -> {
                try {
                    wait(start);
                    Install got = linked ? Install.fresh().open(folder, "run" + i)
                            : Install.fresh().open(folder, "run" + i, none, () -> LockSupport.parkNanos(20_000_000));
                    seen.add(got.id() + got.salt() + (got.state() == Install.State.MEMORY));
                } catch (Exception e) {
                    seen.add(e.toString());
                }
            })).toList();
            all.forEach(Thread::start);
            for (Thread t : all) {
                t.join();
            }
            assertEquals(1, seen.size(), seen.toString());
            assertEquals(List.of(Install.FILE), names());
        }
    }

    private static void wait(CyclicBarrier barrier) throws IOException {
        try {
            barrier.await();
        } catch (InterruptedException | BrokenBarrierException e) {
            throw new IOException(e);
        }
    }

    /** 하드 링크가 없는 곳에서 남이 덜 쓴 글은 다시 읽는다. 끝내 덜 쓴 글이면 이 실행만의 값이다. */
    @Test
    void waitsForAHalfWrittenFile() throws IOException {
        Install whole = Install.fresh().open(folder, "run1");
        String text = Files.readString(file());
        Files.delete(file());
        Install mine = Install.fresh();
        Install.Linker theirs = (link, existing) -> {
            Files.writeString(link, text.substring(0, 20));
            throw new IOException("하드 링크 없음");
        };
        int[] waited = {0};
        Install got = mine.open(folder, "run2", theirs, () -> {
            if (++waited[0] == 3) {
                assertEquals(text.substring(0, 20), read());
                write(text);
            }
        });
        assertEquals(List.of(whole.id(), Install.State.KEPT, 3), List.of(got.id(), got.state(), waited[0]));
        Files.delete(file());
        waited[0] = 0;
        got = mine.open(folder, "run2", theirs, () -> waited[0]++);
        assertEquals(List.of(mine, 10, text.substring(0, 20)), List.of(got, waited[0], read()));
    }

    private String read() {
        try {
            return Files.readString(file());
        } catch (IOException e) {
            return fail(e);
        }
    }

    private void write(String text) {
        try {
            Files.writeString(file(), text);
        } catch (IOException e) {
            fail(e);
        }
    }

    /** 꼴에 맞지 않는 글은 고치거나 덮지 않는다. */
    @Test
    void brokenFilesAreLeftAsTheyAre() throws IOException {
        String good = "{\"format\":1,\"install_id\":\"8c0f0000-0000-0000-0000-000000000000\",\"salt\":\"" + "0a".repeat(32) + "\"}";
        Install mine = Install.fresh();
        for (String bad : new String[] {"", "{", good.replace(":1", ":2"), good + "x", good.replace("0a0a", "0A0A"), "\u00ff"}) {
            write(bad);
            assertEquals(List.of(mine, bad), List.of(mine.open(folder, "run2"), read()));
        }
        write(good + "\r\n");
        assertEquals(Install.State.KEPT, mine.open(folder, "run2").state());
    }

    @Test
    void folderThatCannotBeWrittenThrowsAndCanBeTriedAgain() throws IOException {
        Install mine = Install.fresh();
        Path missing = folder.resolve("usage");
        assertThrows(IOException.class, () -> mine.open(missing, "run1"));
        Files.createDirectory(missing);
        assertEquals(new Install(mine.id(), mine.salt(), Install.State.CREATED), mine.open(missing, "run1"));
    }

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
