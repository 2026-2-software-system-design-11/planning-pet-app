package planningpet.app.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 화면이 낸 오류를 데이터 폴더의 글 파일에 남긴다(07 오류 기록, D-128). 일정 제목이나 친 글이 섞일 수 있는 예외 글은 적지 않는다.
 * 받은 예외 하나에 파일을 한 번 읽고, 같은 오류가 이미 있으면 쓰지 않는다.
 */
public final class ErrorLog {
    public static final String FILE = "planningpet-errors.log";
    /** 파일 크기의 한도(바이트). */
    static final int LIMIT = 64 * 1024;
    /** 예외 하나에 적는 자리의 수와 적는 원인 예외의 수. */
    private static final int FRAMES = 20;
    private static final int CAUSES = 5;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
    private final Path file;
    private final Clock clock;
    private final String version;

    public ErrorLog(Path folder, Clock clock, String version) {
        this.file = folder.resolve(FILE);
        this.clock = clock;
        this.version = version;
    }

    /** 파일을 읽거나 쓰지 못하거나 기록하다 오류가 나면 적지 않는다. 앱은 계속 돈다. */
    public void record(Throwable error) {
        try {
            String old = Files.exists(file) && Files.size(file) <= LIMIT
                    ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : "";
            String body = body(error);
            if (old.contains(body)) {
                return;
            }
            String all = old + LocalDateTime.now(clock).format(TIME) + "\n" + body;
            if (all.getBytes(StandardCharsets.UTF_8).length > LIMIT) {
                all = all.substring(old.length());
            }
            Files.writeString(file, all);
        } catch (IOException | RuntimeException | Error e) {
            // 기록하지 못했다. 알릴 곳도 남길 곳도 없어 넘어간다(D-128).
        }
    }

    /** 시각을 뺀 글. 빈 줄로 끝나 앞부분만 같은 오류를 같은 오류로 보지 않는다. */
    private String body(Throwable error) {
        StringBuilder out = new StringBuilder("플래닝펫 " + version + ", " + System.getProperty("os.name") + " "
                + System.getProperty("os.version") + ", Java " + System.getProperty("java.version") + "\n");
        Throwable e = error;
        for (int n = 0; e != null && n <= CAUSES; n++, e = e.getCause()) {
            out.append(n == 0 ? "" : "원인 ").append(e.getClass().getName()).append('\n');
            StackTraceElement[] frames = e.getStackTrace();
            for (int i = 0; i < Math.min(FRAMES, frames.length); i++) {
                out.append("  ").append(frames[i]).append('\n');
            }
        }
        return out.append('\n').toString();
    }
}
