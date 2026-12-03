package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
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
