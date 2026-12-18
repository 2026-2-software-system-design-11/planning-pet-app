package planningpet.usage.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * 사용 로그 파일(docs/research/usage-log.md 3절). 앱 데이터 폴더의 usage 아래에 달마다 폴더 하나를 두고 events.jsonl에 한 줄씩 이어 쓴다
 * (예: usage/2026-12/events.jsonl). 앱 데이터 SQLite 파일과 따로이고 같은 트랜잭션에 넣지 않는다. 부른 스레드는 줄을 대기열에 넣기만 하고, 파일은
 * 스레드 하나가 쓴다. 못 쓰면 그 줄을 버리고 다음 줄부터 다시 쓴다. 줄이 너무 많이 밀리면 새 줄을 버린다.
 */
public final class UsageFile {
    static final String FOLDER = "usage";
    static final String FILE = "events.jsonl";
    static final String INSTALL = "install-id";
    /** 들고 있을 줄의 수. 사람이 누르는 빠르기로는 닿지 않는다. */
    static final int HELD = 10_000;
    /** 끝날 때 남은 줄을 쓰기를 기다리는 시간(ms). */
    static final long CLOSE_MS = 1_000;

    private UsageFile() {
    }

    /**
     * 설치 id. dataFolder/usage/install-id에 한 번 만들어 두고 다시 읽는다. 앱 데이터를 처음부터 시작해도 바뀌지 않는다. 읽지도 만들지도
     * 못하면 이번 실행에만 쓰는 값을 돌려준다.
     */
    public static String installId(Path dataFolder) {
        Path file = dataFolder.resolve(FOLDER).resolve(INSTALL);
        try {
            if (Files.exists(file)) {
                String id = Files.readString(file, StandardCharsets.UTF_8).strip();
                if (!id.isEmpty()) {
                    return id;
                }
            }
            String id = UUID.randomUUID().toString();
            Files.createDirectories(file.getParent());
            Files.writeString(file, id + "\n", StandardCharsets.UTF_8);
            return id;
        } catch (IOException | RuntimeException e) {
            return "임시-" + UUID.randomUUID();
        }
    }
}
