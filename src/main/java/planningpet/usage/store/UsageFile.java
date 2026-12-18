package planningpet.usage.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import planningpet.usage.model.UsageSink;

/**
 * 사용 로그 파일(docs/research/usage-log.md 3절). 앱 데이터 폴더의 usage 아래에 달마다 폴더 하나를 두고 events.jsonl에 한 줄씩 이어 쓴다
 * (예: usage/2026-12/events.jsonl). 앱 데이터 SQLite 파일과 따로이고 같은 트랜잭션에 넣지 않는다. 부른 스레드는 줄을 대기열에 넣기만 하고, 파일은
 * 스레드 하나가 쓴다. 못 쓰면 그 줄을 버리고 다음 줄부터 다시 쓴다. 줄이 너무 많이 밀리면 새 줄을 버린다.
 */
public final class UsageFile implements UsageSink {
    static final String FOLDER = "usage";
    static final String FILE = "events.jsonl";
    static final String INSTALL = "install-id";
    /** 들고 있을 줄의 수. 사람이 누르는 빠르기로는 닿지 않는다. */
    static final int HELD = 10_000;
    /** 끝날 때 남은 줄을 쓰기를 기다리는 시간(ms). */
    static final long CLOSE_MS = 1_000;
    private static final String END = "";

    private final Path folder;
    private final Clock clock;
    private final BlockingQueue<String> waiting = new ArrayBlockingQueue<>(HELD);
    private final Thread writer = new Thread(this::run, "사용 로그");
    private volatile boolean closing;

    private UsageFile(Path folder, Clock clock) {
        this.folder = folder;
        this.clock = clock;
    }

    /** dataFolder/usage에 쓰는 파일을 열고 쓰는 스레드를 시작한다. 폴더는 처음 쓸 때 만든다. */
    public static UsageFile open(Path dataFolder, Clock clock) {
        UsageFile f = new UsageFile(dataFolder.resolve(FOLDER), clock);
        f.writer.setDaemon(true);
        f.writer.start();
        return f;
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

    @Override
    public void write(String line) {
        if (!closing) {
            waiting.offer(line); // 가득 찼으면 버린다
        }
    }

    @Override
    public void close() {
        if (closing) {
            return;
        }
        closing = true;
        waiting.offer(END);
        try {
            writer.join(CLOSE_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 이번 달의 파일. 실행이 달을 넘기면 다음 줄부터 새 달의 파일에 쓴다. */
    Path file() {
        return folder.resolve(YearMonth.now(clock).toString()).resolve(FILE);
    }

    private void run() {
        List<String> batch = new ArrayList<>();
        while (true) {
            try {
                String first = waiting.poll(1, TimeUnit.MINUTES);
                if (first == null) {
                    continue;
                }
                batch.add(first);
                waiting.drainTo(batch);
            } catch (InterruptedException e) {
                return;
            }
            boolean end = batch.remove(END);
            append(batch);
            batch.clear();
            if (end) {
                return;
            }
        }
    }

    private void append(List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        StringBuilder b = new StringBuilder();
        lines.forEach(l -> b.append(l).append('\n'));
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.writeString(f, b, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException e) {
            // 그 줄들은 버린다(usage-log.md 3절). 다음 줄은 다시 쓴다.
        }
    }
}
