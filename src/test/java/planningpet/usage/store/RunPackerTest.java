package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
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
}
