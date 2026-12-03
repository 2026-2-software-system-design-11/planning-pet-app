package planningpet.usage.store;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * 끝난 실행의 파일을 줄인다(07 사용 기록, D-160). 다시 풀어 바이트가 같은지 본 뒤에만 원본을 지운다. 어디서 멈춰도 원본이나 줄인 것 하나는
 * 온전하고 다음에 켤 때 이어 한다.
 */
class RunPacker {
    /** 폴더와 실행 하나의 한도(임시). 넘으면 새 이벤트를 적지 않는다. */
    static final long FOLDER_MAX = 200L << 20;
    static final long RUN_MAX = 16L << 20;
    /** 줄이는 동안 혼자 잠그는 자리. 켜져 있다는 자리와 다르다. */
    static final long PACK_AT = RunFile.LIVE_AT - 1;
    private static final int MOST = 20;
    private final Path folder;
    private final Path own;
    private final String runId;
    private final RunFile.Disk disk;
    private Iterator<Path> left;
    private int tried;
    private BooleanSupplier stop = () -> false;

    RunPacker(Path folder, Path own, String runId, RunFile.Disk disk) {
        this.folder = folder;
        this.own = own;
        this.runId = runId;
        this.disk = disk;
    }

    /** 폴더가 다 찼는가. 읽지 못하면 아니다. */
    static boolean folderFull(Path folder) {
        return used(folder) >= FOLDER_MAX;
    }

    static long used(Path folder) {
        long sum = 0;
        try (Stream<Path> all = Files.list(folder)) {
            for (Path p : all.toList()) {
                sum += Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).size();
            }
        } catch (IOException | UncheckedIOException e) {
            return 0;
        }
        return sum;
    }

    /** 오래된 것부터 하나를 줄인다. 더 없거나 이 실행에서 할 만큼 했거나 stop이면 거짓이다. 줄이지 못하거나 멈춘 파일은 그대로다. */
    boolean next(BooleanSupplier stop) {
        this.stop = stop;
        try {
            left = left == null ? list().iterator() : left;
            while (tried < MOST && left.hasNext() && !stop.getAsBoolean()) {
                if (pack(left.next())) {
                    tried++;
                    return true;
                }
            }
        } catch (IOException | UncheckedIOException e) {
            return false;
        }
        return false;
    }

    private List<Path> list() throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(p -> !mine(p) && PastRuns.isRun(p) && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
        }
    }

    /** 이 실행의 파일인가. 열었다 닫기만 해도 켜져 있다는 잠금이 풀리므로(POSIX) 경로의 꼴이 아니라 이름으로 본다. */
    private boolean mine(Path p) {
        return p.getFileName().equals(own.getFileName()) || name(p).endsWith("-" + runId + ".jsonl");
    }

    /** 끝난 실행이면 줄인다. 잠금은 닫을 때까지 쥔다. 잠그기 앞에 머리를 보아 켜지는 앱의 파일은 잠그지 않는다. */
    private boolean pack(Path file) {
        boolean chosen = false;
        try {
            Object key = key(file);
            try (FileChannel ch = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
                if (text(ch).head() == null) {
                    return false;
                }
                try (FileLock live = ch.tryLock(RunFile.LIVE_AT, 1, true); FileLock alone = ch.tryLock(PACK_AT, 1, false)) {
                    PastRuns.Text text = text(ch);
                    chosen = live != null && alone != null && (text.ended() || !text.unlocked());
                    return chosen && pack(file, key, ch);
                }
            }
        } catch (IOException | UncheckedIOException | OverlappingFileLockException | UnsupportedOperationException e) {
            tried += chosen ? 1 : 0; // 디스크가 찼거나 하드 링크가 없으면 파일마다 되풀이하지 않는다.
            return false;
        }
    }

    private boolean pack(Path file, Object key, FileChannel ch) throws IOException {
        Path gz = file.resolveSibling(file.getFileName() + ".gz");
        long size = ch.size();
        clean(gz);
        if (Files.exists(gz, LinkOption.NOFOLLOW_LINKS)) { // 앞서 원본을 지우기 앞에 멈췄다.
            if (!Files.isRegularFile(gz, LinkOption.NOFOLLOW_LINKS) || !same(ch, gz)) {
                return false;
            }
        } else if (!make(ch, gz)) {
            return false;
        }
        if (ch.size() != size || !Objects.equals(key, key(file))) { // 그사이 글이 늘었거나 같은 이름의 다른 파일이다.
            return false;
        }
        sync();
        delete(file);
        return true;
    }

    /** 같은 파일을 줄이는 앱은 하나라 남아 있는 임시 파일은 멈춘 앱의 것이다. */
    private void clean(Path gz) throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            for (Path p : all.filter(p -> name(p).startsWith(name(gz) + ".") && name(p).endsWith(".tmp")).toList()) {
                Files.delete(p);
            }
        }
    }

    private boolean make(FileChannel ch, Path gz) throws IOException {
        if (disk.usable(folder) - ch.size() < RunFile.ROOM) {
            return false;
        }
        Path tmp = gz.resolveSibling(name(gz) + "." + runId + ".tmp");
        try {
            zip(ch, tmp);
            if (!same(ch, tmp)) {
                return false;
            }
            link(gz, tmp);
            return true;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** 디스크까지 보낸다. */
    void zip(FileChannel from, Path to) throws IOException {
        try (FileChannel out = FileChannel.open(to, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            GZIPOutputStream zip = new GZIPOutputStream(Channels.newOutputStream(out));
            InputStream in = Channels.newInputStream(from.position(0));
            for (byte[] part = part(in); part.length > 0; part = part(in)) {
                zip.write(part);
            }
            zip.finish();
            disk.force(out);
        }
    }

    /** gz를 풀면 from과 바이트가 같은가. 풀 수 없으면 IOException이다. */
    private boolean same(FileChannel from, Path gz) throws IOException {
        InputStream want = Channels.newInputStream(from.position(0));
        try (InputStream raw = Files.newInputStream(gz); InputStream got = new GZIPInputStream(raw)) {
            byte[] a;
            do {
                a = part(want);
                if (!Arrays.equals(a, part(got))) {
                    return false;
                }
            } while (a.length > 0);
            return true;
        }
    }

    private byte[] part(InputStream in) throws IOException {
        if (stop.getAsBoolean()) {
            throw new InterruptedIOException();
        }
        return in.readNBytes(1 << 16);
    }

    /** 있으면 덮지 않고 실패한다. */
    void link(Path gz, Path tmp) throws IOException {
        Files.createLink(gz, tmp);
    }

    void delete(Path file) throws IOException {
        Files.deleteIfExists(file);
    }

    /** 줄인 파일의 이름이 원본을 지우기 앞에 디스크에 있게 한다. 폴더를 열 수 없는 곳(Windows)은 넘어간다. */
    private void sync() {
        try (FileChannel dir = FileChannel.open(folder, StandardOpenOption.READ)) {
            dir.force(true);
        } catch (IOException e) {
            return;
        }
    }

    /** 닫지 않는다. 닫으면 잠금이 풀린다. */
    private static PastRuns.Text text(FileChannel ch) throws IOException {
        return PastRuns.Text.read(Channels.newInputStream(ch.position(0)));
    }

    private static Object key(Path file) throws IOException {
        return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).fileKey();
    }

    private static String name(Path p) { return p.getFileName().toString(); }
}
