package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 끝난 실행의 파일 줄이기(06 37번 T-USE-10, D-160). 다른 프로세스는 RunPackerProcessTest가 본다. */
class RunPackerTest {
    static final String HEAD = "{\"k\":\"run\",\"app_version\":\"1.0.4\",\"lock\":\"held\"}\n";
    static final String END = "{\"k\":\"end\",\"last\":1,\"lost\":0,\"write_failures\":0}\n";
    private static final String TEXT = HEAD + "{\"seq\":1,\"e\":\"x\"}\n".repeat(9_000) + END;
    @TempDir
    Path folder;
    private final RunFileTest.FakeDisk disk = new RunFileTest.FakeDisk();
    private Path own;

    @BeforeEach
    void own() throws IOException {
        own = file("09", "me", HEAD);
        disk.usable = 1L << 40;
    }

    private Path file(String hour, String id, String text) throws IOException {
        return Files.writeString(path(hour, id), text);
    }

    private Path path(String hour, String id) { return folder.resolve("run-20261204T" + hour + "0000Z-" + id + ".jsonl"); }

    private static Path gz(Path p) { return p.resolveSibling(p.getFileName() + ".gz"); }

    static byte[] unzip(Path gz) throws IOException {
        try (InputStream in = new GZIPInputStream(Files.newInputStream(gz))) {
            return in.readAllBytes();
        }
    }

    /** 폴더에서 내 파일을 뺀 이름. */
    private Set<String> names() throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(p -> !p.equals(own)).map(p -> p.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static Set<String> of(Path... paths) {
        return Stream.of(paths).map(p -> p.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
    }

    private RunPacker packer() { return new RunPacker(folder, own, "me", disk); }

    private static int all(RunPacker packer) {
        int n = 0;
        while (packer.next(() -> false)) {
            n++;
        }
        return n;
    }

    /** 줄인 것을 풀면 같은 글이다. 갑자기 꺼진 실행도 줄인다. 내 파일, 머리 없는 파일, 켜져 있는지 알 수 없는 파일, 다른 파일은 그대로다. */
    @Test
    void packsFinishedRuns() throws IOException {
        Path ended = file("05", "a", TEXT);
        Path killed = file("06", "b", HEAD + "{\"seq\":1");
        Path unlockedEnded = file("07", "c", HEAD.replace("held", "none") + END);
        Path unknown = file("04", "d", HEAD.replace("held", "none"));
        Path starting = file("03", "e", "{\"k\":\"ru");
        Path other = Files.writeString(folder.resolve("install.json"), "{}");
        assertEquals(3, all(packer()));
        assertEquals(of(gz(ended), gz(killed), gz(unlockedEnded), unknown, starting, other), names());
        assertArrayEquals(TEXT.getBytes(), unzip(gz(ended)));
        assertEquals(HEAD + "{\"seq\":1", new String(unzip(gz(killed))));
        assertEquals(HEAD, Files.readString(own));
        assertEquals(0, all(packer()));
    }

    /** 이름이 이른 것부터 한 실행에 20개다. */
    @Test
    void twentyAtMost() throws IOException {
        for (int i = 0; i < 22; i++) {
            file(String.format("%02d", i), "r", HEAD + END);
        }
        assertEquals(20, all(packer()));
        assertEquals(2, names().stream().filter(n -> n.endsWith(".jsonl")).count());
        assertTrue(Files.exists(path("21", "r")) && Files.exists(path("20", "r")));
    }

    @Test
    void liveRunStays() throws IOException {
        Path live = file("05", "a", TEXT);
        try (FileChannel ch = FileChannel.open(live, StandardOpenOption.WRITE)) {
            ch.tryLock(RunFile.LIVE_AT, 1, false);
            assertEquals(0, all(packer()));
            assertEquals(of(live), names());
        }
        assertEquals(1, all(packer()));
    }

    /** 풀어서 다르면 원본이 남고 줄인 것을 두지 않는다. */
    @Test
    void differentTextIsNotKept() throws IOException {
        Path run = file("05", "a", TEXT);
        RunPacker wrong = new RunPacker(folder, own, "me", disk) {
            @Override
            void zip(FileChannel from, Path to) throws IOException {
                try (FileChannel less = FileChannel.open(Files.writeString(folder.resolve("less.txt"), HEAD), StandardOpenOption.READ)) {
                    super.zip(less, to);
                }
            }
        };
        assertEquals(0, all(wrong));
        assertEquals(TEXT, Files.readString(run));
        assertEquals(of(run, folder.resolve("less.txt")), names());
    }

    /** 어느 단계에서 실패해도 원본이 남고, 다음에 켤 때 줄인 것 하나만 남는다. */
    @Test
    void failsAtAnyStep() throws IOException {
        for (String step : List.of("zip", "cut", "link", "linked", "delete")) {
            Path run = file("05", "a", TEXT);
            all(failing(step));
            assertEquals(TEXT, Files.readString(run), step);
            assertFalse(names().stream().anyMatch(n -> n.endsWith(".tmp")), step);
            assertEquals(1, all(packer()), step);
            assertEquals(of(gz(run)), names(), step);
            assertArrayEquals(TEXT.getBytes(), unzip(gz(run)), step);
            Files.delete(gz(run));
        }
    }

    /** step에서 실패한다. cut은 줄인 글을 반만 쓴 뒤, linked는 줄인 것의 이름을 둔 뒤다. */
    private RunPacker failing(String step) {
        return new RunPacker(folder, own, "me", disk) {
            @Override
            void zip(FileChannel from, Path to) throws IOException {
                fail("zip");
                super.zip(from, to);
                if (step.equals("cut")) {
                    byte[] whole = Files.readAllBytes(to);
                    Files.write(to, Arrays.copyOf(whole, whole.length / 2));
                }
            }

            @Override
            void link(Path gz, Path tmp) throws IOException {
                fail("link");
                super.link(gz, tmp);
                fail("linked");
            }

            @Override
            void delete(Path file) throws IOException {
                fail("delete");
                super.delete(file);
            }

            private void fail(String here) throws IOException {
                if (here.equals(step)) {
                    throw new IOException(step);
                }
            }
        };
    }

    /** 앞서 남은 줄인 것이 다르거나 풀 수 없으면 둘 다 그대로다. */
    @Test
    void brokenOldPackStays() throws IOException {
        Path run = file("05", "a", TEXT);
        for (byte[] old : List.of("망가진 글".getBytes(), new byte[0])) {
            Files.write(gz(run), old);
            assertEquals(0, all(packer()));
            assertEquals(TEXT, Files.readString(run));
            assertArrayEquals(old, Files.readAllBytes(gz(run)));
        }
    }

    /** 견준 뒤 글이 늘거나 같은 이름의 다른 파일이 되면 지우지 않는다. */
    @Test
    void changedWhilePackingStays() throws IOException {
        Path run = file("05", "a", TEXT);
        boolean keys = Files.readAttributes(run, BasicFileAttributes.class).fileKey() != null; // 없는 곳(Windows)은 연 파일의 이름을 다시 쓸 수 없다.
        for (boolean replaced : keys ? new boolean[] {false, true} : new boolean[] {false}) {
            all(new RunPacker(folder, own, "me", disk) {
                @Override
                void link(Path gz, Path tmp) throws IOException {
                    super.link(gz, tmp);
                    if (replaced) {
                        Files.delete(run);
                    }
                    Files.writeString(run, "새 글", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                }
            });
            assertTrue(Files.readString(run).endsWith("새 글"));
            Files.delete(gz(run));
            Files.writeString(run, TEXT);
        }
    }

    /** 멈추라면 멈춘다. 남은 자리가 모자라면 하지 않는다. */
    @Test
    void stopsAndNeedsRoom() throws IOException {
        Path run = file("05", "a", TEXT);
        int[] asked = {0};
        assertFalse(packer().next(() -> asked[0]++ == 2));
        assertTrue(asked[0] >= 3);
        disk.usable = RunFile.ROOM;
        assertEquals(0, all(packer()));
        assertEquals(of(run), names());
        assertEquals(TEXT, Files.readString(run));
    }

    /** 멈춘 앱이 남긴 임시 파일은 그 파일을 줄일 때 지운다. */
    @Test
    void leftoversAreCleaned() throws IOException {
        Path run = file("05", "a", TEXT);
        Files.writeString(folder.resolve(gz(run).getFileName() + ".past.tmp"), "덜 쓴 글");
        assertEquals(1, all(packer()));
        assertEquals(of(gz(run)), names());
    }

    /** 경로의 꼴이 다르거나 엉뚱해도 이름이나 실행 값이 같으면 내 파일이라 줄이지 않는다. */
    @Test
    void ownByName() throws IOException {
        Files.writeString(own, HEAD + END);
        assertEquals(0, all(new RunPacker(folder, folder.resolve(".").resolve(own.getFileName()), "other", disk)));
        assertEquals(0, all(new RunPacker(folder, folder.resolve("x"), "me", disk)));
        assertEquals(HEAD + END, Files.readString(own));
    }

    /** 앞서 남은 줄인 것의 자리가 링크면 글이 같아도 원본을 지우지 않는다. */
    @Test
    void linkedOldPackStays() throws IOException {
        Assumptions.assumeFalse(System.getProperty("os.name").startsWith("Windows"), "링크를 만들 권한이 없다");
        Path run = file("05", "a", TEXT);
        all(packer());
        Path outside = Files.move(gz(run), folder.resolve("outside.gz"));
        Files.writeString(run, TEXT);
        Files.createSymbolicLink(gz(run), outside);
        assertEquals(0, all(packer()));
        assertEquals(TEXT, Files.readString(run));
    }

    @Test
    void usedCountsEveryFile() throws IOException {
        file("05", "a", "12345");
        Files.writeString(folder.resolve("install.json"), "123");
        assertEquals(HEAD.length() + 8, RunPacker.used(folder));
        assertFalse(RunPacker.folderFull(folder));
        assertFalse(RunPacker.folderFull(folder.resolve("없는 폴더")));
        try (RandomAccessFile big = new RandomAccessFile(path("05", "a").toFile(), "rw")) {
            big.setLength(RunPacker.FOLDER_MAX - HEAD.length() - 4);
            assertFalse(RunPacker.folderFull(folder));
            big.setLength(RunPacker.FOLDER_MAX - HEAD.length() - 3);
            assertTrue(RunPacker.folderFull(folder));
        }
    }
}
