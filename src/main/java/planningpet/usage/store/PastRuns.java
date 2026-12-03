package planningpet.usage.store;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/** 앞 실행이 어떻게 끝났는가(07 사용 기록). 남의 파일은 읽고 잠가 보기만 한다. open은 켜져 있는 다른 실행의 수다. */
record PastRuns(String runId, End end, String appVersion, int open) {
    /** 없음, 켜져 있음, 끝내기, 끝내기가 아닌 바른 끝, 갑자기 꺼짐, 알 수 없음. */
    enum End { NONE, RUNNING, QUIT, CLOSED, UNCLEAN, UNKNOWN }

    static final PastRuns NONE = new PastRuns(null, End.NONE, null, 0);
    private static final Pattern NAME = Pattern.compile("run-\\d{8}T\\d{6}Z-(.+)\\.jsonl(?:\\.gz)?");
    private static final Pattern VERSION = Pattern.compile("\"app_version\":\"([^\"\\\\]*)\"");

    private static String name(Path p) { return p.getFileName().toString(); }

    private static boolean zipped(Path p) { return name(p).endsWith(".gz"); }

    /** 실행 파일의 글. head는 첫 머리이고 없으면 null이다. unlocked는 켜져 있다는 잠금을 잡지 못한 머리가 있는가다. */
    private record Text(String head, boolean unlocked, boolean quit, boolean ended) {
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
