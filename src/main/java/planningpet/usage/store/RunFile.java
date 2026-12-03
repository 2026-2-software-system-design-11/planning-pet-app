package planningpet.usage.store;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import planningpet.usage.model.Event;

/** 이 실행의 기록 파일(D-160). 쓰는 스레드 하나만 부른다. 쓰지 못하면 IOException이고 다시 부르면 이어 쓴다. */
final class RunFile implements Closeable {
    /** 아직 쓰지 않은 이벤트. up은 실행을 시작한 뒤의 ms다. */
    record Entry(long seq, ZonedDateTime at, long up, Event event) {
    }

    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'", Locale.ROOT);
    private final Path folder;
    private final Path file;
    private final String runId;
    private final ZonedDateTime started;
    private final RunInfo info;
    private Install install = Install.fresh();
    private FileChannel ch;
    /** 이 열기에서 머리를 썼는가. */
    private boolean head;

    RunFile(Path folder, String runId, ZonedDateTime started, RunInfo info) {
        this.folder = folder;
        this.file = folder.resolve("run-" + NAME.format(started.withZoneSameInstant(ZoneOffset.UTC)) + "-" + runId + ".jsonl");
        this.runId = runId;
        this.started = started;
        this.info = info;
    }

    /** 머리가 없으면 머리부터 쓰고 entries를 쓴다. */
    void write(List<Entry> entries) throws IOException {
        Files.createDirectories(folder);
        open();
        StringBuilder text = new StringBuilder();
        entries.forEach(e -> text.append(Lines.event(e.seq, e.at, e.up, e.event, install::hash)));
        put(text.toString());
    }

    /** 없으면 만들고 머리를 쓴다. */
    private void open() throws IOException {
        if (ch == null) {
            install = install.open(folder, runId);
            ch = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        }
        if (!head) {
            boolean internal = Files.exists(folder.resolve("internal"));
            put(Lines.run(new Lines.Run(install, runId, started, info, internal, false, false)));
            head = true;
        }
    }

    private void put(String text) throws IOException {
        if (text.isEmpty()) {
            return;
        }
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(text);
        while (bytes.hasRemaining()) {
            ch.write(bytes);
        }
    }

    /** 다시 쓰면 다시 연다. */
    @Override
    public void close() throws IOException {
        FileChannel was = ch;
        ch = null;
        head = false;
        if (was != null) {
            was.close();
        }
    }
}
