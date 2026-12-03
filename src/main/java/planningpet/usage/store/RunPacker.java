package planningpet.usage.store;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Iterator;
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
        } catch (IOException e) {
            return 0;
        }
        return sum;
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

    private static String name(Path p) { return p.getFileName().toString(); }
}
