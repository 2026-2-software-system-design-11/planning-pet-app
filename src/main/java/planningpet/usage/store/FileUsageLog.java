package planningpet.usage.store;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import planningpet.usage.model.Event;
import planningpet.usage.model.UsageLog;

/** 데이터 폴더의 usage에 실행마다 파일 하나로 적는다(D-160). 부른 스레드는 줄에 넣기만 하고 파일은 스레드 하나가 쓴다. */
public final class FileUsageLog implements UsageLog, AutoCloseable {
    private static final long CLOSE_MILLIS = 1_000;
    private static final int BATCH = 256;
    private final RunFile file;
    private final Thread writer = new Thread(this::run, "사용 기록");
    private final long began = System.nanoTime();
    private final Queue<RunFile.Entry> waiting = new ArrayDeque<>();
    private long seq;
    private boolean closing;

    /** 바로 돌아온다. 폴더와 파일은 쓰는 스레드가 만든다. */
    public static FileUsageLog open(Path dataFolder, Clock clock, RunInfo info) {
        ZonedDateTime started = ZonedDateTime.now(clock);
        FileUsageLog log = new FileUsageLog(new RunFile(dataFolder.resolve("usage"), UUID.randomUUID().toString(), started, info, new RunFile.Disk()));
        log.writer.setDaemon(true);
        log.writer.start();
        return log;
    }

    private FileUsageLog(RunFile file) {
        this.file = file;
    }

    /** 부른 차례가 순번이고 파일의 차례다. */
    @Override
    public synchronized void add(ZonedDateTime at, Event event) {
        if (closing) {
            return;
        }
        seq++;
        waiting.add(new RunFile.Entry(seq, at, (System.nanoTime() - began) / 1_000_000, event));
        notifyAll();
    }

    /** 새 이벤트를 받지 않고, 남은 것과 끝 줄을 쓰기를 기다린다. 두 번 불러도 같다. */
    @Override
    public void close() {
        synchronized (this) {
            closing = true;
            notifyAll();
        }
        try {
            writer.join(CLOSE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        try (file) {
            file.write(List.of());
            while (true) {
                List<RunFile.Entry> batch;
                boolean last;
                synchronized (this) {
                    while (!closing && waiting.isEmpty()) {
                        wait();
                    }
                    batch = waiting.stream().limit(BATCH).toList();
                    last = closing;
                }
                file.write(batch);
                synchronized (this) {
                    batch.forEach(e -> waiting.remove());
                }
                if (batch.isEmpty() && last) {
                    end();
                    return;
                }
            }
        } catch (InterruptedException | IOException e) {
            // 끝나는 길이라 할 일이 없다. 이 스레드를 멈추게 하는 곳은 없고, 닫다가 난 오류 뒤에는 쓸 것이 없다.
        }
    }

    private void end() throws IOException {
        long last;
        synchronized (this) {
            last = seq;
        }
        file.end(last, 0, 0);
    }
}
