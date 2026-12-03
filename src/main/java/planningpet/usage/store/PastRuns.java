package planningpet.usage.store;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/** 앞 실행이 어떻게 끝났는가(07 사용 기록). 남의 파일은 읽고 잠가 보기만 한다. open은 켜져 있는 다른 실행의 수다. */
record PastRuns(String runId, End end, String appVersion, int open) {
    /** 없음, 켜져 있음, 끝내기, 끝내기가 아닌 바른 끝, 갑자기 꺼짐, 알 수 없음. */
    enum End { NONE, RUNNING, QUIT, CLOSED, UNCLEAN, UNKNOWN }

    static final PastRuns NONE = new PastRuns(null, End.NONE, null, 0);
    private static final Pattern NAME = Pattern.compile("run-\\d{8}T\\d{6}Z-(.+)\\.jsonl(?:\\.gz)?");
    private static final Pattern VERSION = Pattern.compile("\"app_version\":\"([^\"\\\\]*)\"");

    /** own의 이름을 뺀 이름이 가장 늦은 실행. 제 파일은 열었다 닫기만 해도 잠금이 풀린다(POSIX). 머리가 없는 파일은 아직 켜지는 중이라 앞 실행으로 치지 않고 잠가 보지도 않는다. */
    static PastRuns look(Path folder, Path own) {
        List<Path> others;
        try (Stream<Path> all = Files.list(folder)) {
            others = all.filter(p -> !p.getFileName().equals(own.getFileName()) && NAME.matcher(name(p)).matches() && !packed(p))
                    .sorted(Comparator.comparing(PastRuns::name).reversed()).toList();
        } catch (IOException e) {
            return NONE;
        }
        int open = (int) others.stream().filter(p -> !zipped(p) && headed(p) && live(p)).count();
        for (Path p : others) {
            PastRuns run = run(p, open);
            if (run != null) {
                return run;
            }
        }
        return new PastRuns(null, End.NONE, null, open);
    }

    /** 줄이지 않은 실행 파일의 이름인가. */
    static boolean isRun(Path p) {
        return !zipped(p) && NAME.matcher(name(p)).matches();
    }

    private static String name(Path p) { return p.getFileName().toString(); }

    private static boolean zipped(Path p) { return name(p).endsWith(".gz"); }

    /** 줄이다 멈춰 원본이 남은 것. 원본을 읽는다. */
    private static boolean packed(Path p) {
        return zipped(p) && Files.exists(p.resolveSibling(name(p).substring(0, name(p).length() - 3)));
    }

    /** 머리를 쓴 파일인가. 켜지는 앱이 제 파일을 잠그기 앞에 잠가 보면 그 앱이 잠그지 못한다. */
    private static boolean headed(Path p) {
        try {
            return Text.read(p).head != null;
        } catch (IOException e) {
            return false;
        }
    }

    /** 다른 실행이 켜져 있는가. 같이 잡는 잠금이라 두 앱이 함께 보아도 서로를 켜진 것으로 보지 않는다. */
    private static boolean live(Path p) {
        try (FileChannel ch = FileChannel.open(p, StandardOpenOption.READ); FileLock lock = ch.tryLock(RunFile.LIVE_AT, 1, true)) {
            return lock == null;
        } catch (OverlappingFileLockException e) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** p의 실행. 머리가 없으면 null이다. 끝난 꼴은 잠가 본 뒤의 글로 정해, 보는 사이 끝난 실행을 갑자기 꺼진 것으로 보지 않는다. */
    static PastRuns run(Path p, int open) {
        Matcher id = NAME.matcher(name(p));
        id.matches();
        try {
            if (Text.read(p).head == null) {
                return null;
            }
            boolean live = !zipped(p) && live(p);
            Text text = Text.read(p);
            Matcher version = VERSION.matcher(text.head);
            return new PastRuns(id.group(1), live ? End.RUNNING : text.end(), version.find() ? version.group(1) : null, open);
        } catch (NoSuchFileException e) {
            Path gz = p.resolveSibling(name(p) + ".gz"); // 보는 사이 다른 앱이 줄였다.
            return zipped(p) || Files.notExists(gz) ? new PastRuns(id.group(1), End.UNKNOWN, null, open) : run(gz, open);
        } catch (IOException e) {
            return new PastRuns(id.group(1), End.UNKNOWN, null, open);
        }
    }

    /** 실행 파일의 글. head는 첫 머리이고 없으면 null이다. unlocked는 켜져 있다는 잠금을 잡지 못한 머리가 있는가다. */
    record Text(String head, boolean unlocked, boolean quit, boolean ended) {
        static Text read(Path p) throws IOException {
            try (InputStream raw = Files.newInputStream(p); InputStream in = zipped(p) ? new GZIPInputStream(raw) : raw) {
                return read(in);
            }
        }

        static Text read(InputStream in) throws IOException {
            BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String head = null;
            boolean unlocked = false;
            boolean quit = false;
            String last = "";
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                if (line.startsWith("{\"k\":\"run\",") && line.endsWith("}")) {
                    head = head == null ? line : head;
                    unlocked |= line.contains("\"lock\":\"none\"");
                }
                quit |= line.contains("\"e\":\"app_quit\"");
                last = line.isEmpty() ? last : line;
            }
            return new Text(head, unlocked, quit, last.startsWith("{\"k\":\"end\",") && last.endsWith("}"));
        }

        /** 켜져 있지 않은 실행의 끝. */
        End end() {
            return ended ? quit ? End.QUIT : End.CLOSED : unlocked ? End.UNKNOWN : End.UNCLEAN;
        }
    }
}
