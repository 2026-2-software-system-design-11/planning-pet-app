package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.store.PastRuns.End;

/** 앞 실행의 끝(07 사용 기록, 06 37번). 다른 프로세스의 잠금은 UsageKillTest가 본다. */
class PastRunsTest {
    private static final String HEAD = "{\"k\":\"run\",\"app_version\":\"1.0.4\",\"lock\":\"held\"}\n";
    private static final String EVENT = "{\"seq\":1,\"e\":\"x\"}\n";
    private static final String QUIT = "{\"seq\":2,\"e\":\"app_quit\"}\n";
    private static final String END = "{\"k\":\"end\",\"last\":2,\"lost\":0,\"write_failures\":0}\n";
    @TempDir
    Path folder;
    private Path own;

    @BeforeEach
    void own() throws IOException {
        own = file("09", "me", HEAD);
    }

    private Path file(String hour, String id, String text) throws IOException {
        return Files.writeString(folder.resolve("run-20261204T" + hour + "0000Z-" + id + ".jsonl"), text);
    }

    private static byte[] zip(String text) throws IOException {
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(zip)) {
            out.write(text.getBytes());
        }
        return zip.toByteArray();
    }

    private PastRuns look() { return PastRuns.look(folder, own); }

    @Test
    void noneWithoutOthers() throws IOException {
        Files.writeString(folder.resolve("install.json"), "{}");
        Files.writeString(folder.resolve("run-x.jsonl"), HEAD);
        assertEquals(PastRuns.NONE, look());
        assertEquals(PastRuns.NONE, PastRuns.look(folder.resolve("없는 폴더"), own));
    }

    @Test
    void endsByWhatIsWritten() throws IOException {
        Map<String, End> all = new TreeMap<>();
        all.put(HEAD + EVENT + QUIT + END, End.QUIT);
        all.put(HEAD + EVENT + END, End.CLOSED);
        all.put(HEAD + EVENT, End.UNCLEAN);
        all.put(HEAD + QUIT, End.UNCLEAN);
        all.put(HEAD + EVENT + END.substring(0, 9), End.UNCLEAN);
        all.put("{\"k\":\"ru\n" + HEAD + EVENT + "\n", End.UNCLEAN);
        all.put(HEAD.replace("held", "none") + EVENT, End.UNKNOWN);
        all.put(HEAD.replace("held", "none") + END, End.CLOSED);
        all.put(HEAD + HEAD.replace("held", "none") + EVENT, End.UNKNOWN);
        for (var e : all.entrySet()) {
            file("08", "past", e.getKey());
            assertEquals(new PastRuns("past", e.getValue(), "1.0.4", 0), look(), e.getKey());
            String end = e.getValue().name().toLowerCase(Locale.ROOT);
            assertEquals(end, UsageFile.read(folder.resolve("run-20261204T080000Z-past.jsonl")).outcome(), e.getKey());
        }
    }

    /** 경로의 꼴이 달라도 내 파일은 앞 실행이 아니다. */
    @Test
    void ownByName() {
        assertEquals(PastRuns.NONE, PastRuns.look(folder, folder.resolve(".").resolve(own.getFileName())));
    }

    /** 이름이 가장 늦은 실행. 머리가 없으면 아직 켜지는 중이다. */
    @Test
    void latestWithAHead() throws IOException {
        file("06", "old", HEAD + END);
        file("07", "past", HEAD + EVENT);
        file("08", "starting", "");
        assertEquals(new PastRuns("past", End.UNCLEAN, "1.0.4", 0), look());
        file("10", "late", HEAD + END);
        assertEquals("late", look().runId());
    }

    /** 줄인 파일도 읽는다. 원본이 남아 있으면 원본을 읽는다. */
    @Test
    void zipped() throws IOException {
        Path gz = Files.write(folder.resolve("run-20261204T080000Z-past.jsonl.gz"), zip(HEAD + QUIT + END));
        assertEquals(new PastRuns("past", End.QUIT, "1.0.4", 0), look());
        file("08", "past", HEAD + EVENT);
        assertEquals(End.UNCLEAN, look().end());
        Files.delete(folder.resolve("run-20261204T080000Z-past.jsonl"));
        Files.writeString(gz, "망가진 글");
        assertEquals(new PastRuns("past", End.UNKNOWN, null, 0), look());
    }

    /** 켜져 있으면 끝 줄이 있어도 켜져 있는 것이다. 켜져 있는 다른 실행을 모두 센다. */
    @Test
    void running() throws IOException {
        Path past = file("08", "past", HEAD + END);
        Path older = file("07", "older", HEAD);
        try (FileChannel a = lock(past); FileChannel b = lock(older)) {
            assertEquals(new PastRuns("past", End.RUNNING, "1.0.4", 2), look());
        }
        assertEquals(new PastRuns("past", End.CLOSED, "1.0.4", 0), look());
    }

    /** 머리를 쓰기 앞의 파일은 잠가 보지도 세지도 않는다. 잠가 보면 켜지는 앱이 제 파일을 잠그지 못한다. */
    @Test
    void startingIsNotTouched() throws IOException {
        try (FileChannel a = lock(file("08", "starting", "{\"k\":\"ru"))) {
            assertEquals(PastRuns.NONE, look());
        }
    }

    /** 보는 사이 다른 앱이 줄여 원본이 없어졌으면 줄인 것을 읽는다. 둘 다 없으면 알 수 없다. */
    @Test
    void packedWhileLooking() throws IOException {
        Path gone = folder.resolve("run-20261204T080000Z-past.jsonl");
        assertEquals(new PastRuns("past", End.UNKNOWN, null, 0), PastRuns.run(gone, 0));
        Files.write(folder.resolve("run-20261204T080000Z-past.jsonl.gz"), zip(HEAD + QUIT + END));
        assertEquals(new PastRuns("past", End.QUIT, "1.0.4", 0), PastRuns.run(gone, 0));
    }

    private static FileChannel lock(Path p) throws IOException {
        FileChannel ch = FileChannel.open(p, StandardOpenOption.WRITE);
        ch.tryLock(RunFile.LIVE_AT, 1, false);
        return ch;
    }
}
