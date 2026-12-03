package planningpet.usage.store;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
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

    /** 디스크에 하는 일. 검사가 실패와 남은 자리를 흉내 낸다. */
    static class Disk {
        void write(FileChannel ch, ByteBuffer text) throws IOException {
            while (text.hasRemaining()) {
                ch.write(text);
            }
        }

        void force(FileChannel ch) throws IOException {
            ch.force(false);
        }

        long usable(Path folder) throws IOException {
            return Files.getFileStore(folder).getUsableSpace();
        }

        long nanos() {
            return System.nanoTime();
        }
    }

    /** 켜져 있는 동안 잠그는 자리. 글이 있는 자리가 아니라 다른 프로세스가 글을 읽을 수 있다. */
    static final long LIVE_AT = Long.MAX_VALUE - 1;
    /** 남은 자리가 이보다 적으면 쓰지 않는다. 마지막 자리는 저장이 쓴다(임시). */
    static final long ROOM = 64L << 20;
    private static final long ROOM_NANOS = 10_000_000_000L;
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'", Locale.ROOT);
    private final Path folder;
    private final Path file;
    private final String runId;
    private final ZonedDateTime started;
    private final RunInfo info;
    private final Disk disk;
    private Install install = Install.fresh();
    private FileChannel ch;
    private boolean locked;
    private PastRuns past;
    /** 이 열기에서 머리를 썼는가, 이 실행에서 머리를 쓴 적이 있는가. */
    private boolean head;
    private boolean opened;
    /** 앞선 쓰기가 가운데서 끊겼을 수 있는가. */
    private boolean cut;
    private boolean room;
    private Long roomAt;

    RunFile(Path folder, String runId, ZonedDateTime started, RunInfo info, Disk disk) {
        this.folder = folder;
        this.file = folder.resolve("run-" + NAME.format(started.withZoneSameInstant(ZoneOffset.UTC)) + "-" + runId + ".jsonl");
        this.runId = runId;
        this.started = started;
        this.info = info;
        this.disk = disk;
    }

    /** 머리가 없으면 머리부터 쓰고 entries를 쓴다. 남은 자리가 모자라면 쓰지 않고 거짓이다. */
    boolean write(List<Entry> entries) throws IOException {
        Files.createDirectories(folder);
        if (!room()) {
            return false;
        }
        open();
        StringBuilder text = new StringBuilder();
        entries.forEach(e -> text.append(Lines.event(e.seq, e.at, e.up, e.event, install::hash)));
        put(text.toString());
        return true;
    }

    /** 끝 줄을 쓰고 디스크까지 보낸다. 남은 자리가 모자라면 쓰지 않는다. */
    void end(long last, long lost, long writeFailures) throws IOException {
        if (write(List.of())) {
            put(Lines.end(last, lost, writeFailures));
            disk.force(ch);
        }
    }

    /** 끝난 실행을 줄이는 것. 자기 파일은 쓰는 바로 그 경로로 뺀다. */
    RunPacker packer() {
        return new RunPacker(folder, file, runId, disk);
    }

    /** 이 실행의 파일이 한도에 닿았는가. */
    boolean full() throws IOException {
        return size() >= RunPacker.RUN_MAX;
    }

    /** 이 실행의 파일 크기. 아직 열지 않았으면 0이다. */
    long size() throws IOException {
        return ch == null ? 0 : ch.position();
    }

    /** 폴더가 한도에 닿았는가. 파일을 모두 보므로 실행에 한 번만 부른다. */
    boolean folderFull() {
        return RunPacker.folderFull(folder);
    }

    void force() throws IOException {
        disk.force(ch);
    }

    private boolean room() throws IOException {
        long now = disk.nanos();
        if (roomAt == null || now - roomAt >= ROOM_NANOS) {
            room = disk.usable(folder) >= ROOM;
            roomAt = now;
        }
        return room;
    }

    /** 없으면 만들고, 켜 둔 사이 지워졌을 때만 같은 이름으로 다시 만든다. 이름에 실행 값이 있어 있는 파일은 이 실행의 것이다. */
    private void open() throws IOException {
        if (ch != null && Files.notExists(file)) {
            close();
        }
        if (ch == null) {
            keep(install.open(folder, runId));
            ch = FileChannel.open(file, opened ? StandardOpenOption.CREATE : StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            ch.position(ch.size());
            cut = ch.size() > 0;
            locked = lock();
        }
        if (!head) {
            past = past == null ? look() : past;
            boolean internal = Files.exists(folder.resolve("internal"));
            put(Lines.run(new Lines.Run(install, runId, started, info, internal, locked, past, opened)));
            head = true;
            opened = true;
        }
    }

    /** 실행 동안 설치 값은 바뀌지 않는다. 다시 만드는 사이 다른 앱이 다른 값을 두었으면 들고 있던 값을 이 실행만의 값으로 쓴다. */
    private void keep(Install found) {
        boolean theirs = opened && !found.id().equals(install.id());
        install = theirs ? new Install(install.id(), install.salt(), Install.State.MEMORY) : found;
    }

    /** 자기 파일을 열면 잠금이 풀리므로(POSIX) 쓰는 바로 그 경로를 뺀다. */
    private PastRuns look() {
        try {
            return PastRuns.look(folder, file);
        } catch (RuntimeException e) {
            return PastRuns.NONE;
        }
    }

    /** 프로세스가 죽으면 운영체제가 놓는다. */
    private boolean lock() {
        try {
            return ch.tryLock(LIVE_AT, 1, false) != null;
        } catch (IOException | OverlappingFileLockException e) {
            return false;
        }
    }

    private void put(String text) throws IOException {
        if (text.isEmpty()) {
            return;
        }
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(cut ? "\n" + text : text);
        cut = true;
        disk.write(ch, bytes);
        cut = false;
    }

    /** 잠금도 놓는다. 다시 쓰면 다시 연다. */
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
