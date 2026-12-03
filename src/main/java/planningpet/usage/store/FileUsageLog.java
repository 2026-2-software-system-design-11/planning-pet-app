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
    /** 못 쓴 뒤 다시 하기, 쉬는 동안 디스크까지 보내기, 닫을 때 기다리기(ms)와 들고 있을 이벤트의 수(임시). */
    record Limits(long retry, long idle, long close, int held) {
    }

    private enum Cause { CLOSE, RECOVERED }

    private static final Limits LIMITS = new Limits(5_000, 30_000, 1_000, 10_000);
    private static final int BATCH = 256;
    /** 창을 숨기면 오래 쓰지 않을 수 있어 디스크까지 보낸다. */
    private static final String HIDDEN = "window_hidden";
    private final Limits limits;
    private final Clock clock;
    private final RunFile file;
    private final Thread writer = new Thread(this::run, "사용 기록");
    private final long began = System.nanoTime();
    private final Queue<RunFile.Entry> waiting = new ArrayDeque<>();
    private long seq;
    private long lost;
    private boolean closing;
    /** 폴더나 이 실행의 파일이 한도에 닿았다. 이미 든 것까지만 쓴다. */
    private boolean full;
    /** 쓰는 스레드만 쓴다. */
    private long failures;
    /** 마지막으로 알린 순번과 그때의 lost, 그 뒤로 다시 해 본 수. 쓰는 스레드만 쓴다. */
    private long told;
    private long lostTold;
    private long retries;

    /** 바로 돌아온다. 폴더와 파일은 쓰는 스레드가 만든다. */
    public static FileUsageLog open(Path dataFolder, Clock clock, RunInfo info) {
        return open(dataFolder, clock, info, LIMITS, new RunFile.Disk());
    }

    static FileUsageLog open(Path dataFolder, Clock clock, RunInfo info, Limits limits, RunFile.Disk disk) {
        ZonedDateTime started = ZonedDateTime.now(clock);
        FileUsageLog log = new FileUsageLog(limits, clock, new RunFile(dataFolder.resolve("usage"), UUID.randomUUID().toString(), started, info, disk));
        log.writer.setDaemon(true);
        log.writer.start();
        return log;
    }

    private FileUsageLog(Limits limits, Clock clock, RunFile file) {
        this.limits = limits;
        this.clock = clock;
        this.file = file;
    }

    /** 부른 차례가 순번이고 파일의 차례다. 들고 있는 것이나 크기가 한도에 닿으면 새로 온 것을 버리고 세며, 그 순번은 파일에서 빈다. */
    @Override
    public synchronized void add(ZonedDateTime at, Event event) {
        if (closing) {
            return;
        }
        seq++;
        if (full || waiting.size() >= limits.held) {
            lost++;
            return;
        }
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
            writer.join(limits.close);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        try (file) {
            boolean failed = !write(List.of());
            boolean unforced = false;
            RunPacker packer = file.packer();
            while (true) {
                List<RunFile.Entry> batch;
                boolean last;
                synchronized (this) {
                    if (failed || packer == null) {
                        await(failed, unforced);
                    }
                    batch = waiting.stream().limit(BATCH).toList();
                    last = closing;
                }
                if (failed || !batch.isEmpty()) {
                    boolean again = failed;
                    failed = !write(batch);
                    unforced |= !failed;
                    retries += again ? 1 : 0;
                    if (again && !failed) {
                        recovered();
                    }
                }
                if (failed ? last : batch.isEmpty() && last) {
                    if (!failed) {
                        end();
                    }
                    return;
                }
                boolean hidden = batch.stream().anyMatch(e -> e.event().name().equals(HIDDEN));
                if (!failed && unforced && (hidden || batch.isEmpty() && packer == null)) {
                    force();
                    unforced = false;
                }
                if (!failed && batch.isEmpty() && packer != null && !pack(packer)) {
                    packer = null;
                }
            }
        } catch (InterruptedException | IOException e) {
            // 끝나는 길이라 할 일이 없다. 이 스레드를 멈추게 하는 곳은 없고, 닫다가 난 오류 뒤에는 쓸 것이 없다.
        }
    }

    /** 새 이벤트나 닫기를 기다린다. 못 쓴 뒤에는 다시 할 때까지, 디스크까지 보내지 않은 것이 있으면 쉬는 동안만 기다린다. */
    private void await(boolean failed, boolean unforced) throws InterruptedException {
        long until = System.nanoTime() + (failed ? limits.retry : limits.idle) * 1_000_000;
        while (!closing && (failed || waiting.isEmpty())) {
            long left = until - System.nanoTime();
            if (!failed && !unforced) {
                wait();
            } else if (left > 0) {
                wait(left / 1_000_000 + 1);
            } else {
                return;
            }
        }
    }

    /** 다 썼으면 줄에서 뺀다. 못 썼으면 거짓이고 줄에 그대로 있다. */
    private boolean write(List<RunFile.Entry> batch) {
        try {
            if (!file.write(batch)) {
                return false;
            }
            if (file.full()) {
                stop();
            }
        } catch (IOException | RuntimeException | Error e) {
            failures++;
            return false;
        }
        synchronized (this) {
            batch.forEach(e -> waiting.remove());
        }
        return true;
    }

    /** 끝난 실행 하나를 줄인다. 더 없으면 폴더의 크기를 보고 거짓이다. 닫으면 멈춘다. 어떤 오류도 쓰는 스레드를 멈추지 않는다. */
    private boolean pack(RunPacker packer) {
        try {
            if (packer.next(this::closing)) {
                return true;
            }
            if (!closing() && file.folderFull()) {
                stop();
            }
        } catch (RuntimeException | Error e) {
            return false;
        }
        return false;
    }

    synchronized long lost() {
        return lost;
    }

    private synchronized boolean closing() {
        return closing;
    }

    private synchronized void stop() {
        full = true;
    }

    private void force() {
        try {
            file.force();
        } catch (IOException | RuntimeException | Error e) {
            failures++;
        }
    }

    /** 다시 쓰게 된 것을 줄에 넣는다. 닫는 중이면 닫을 때의 알림이 맡고, 앞 알림의 줄만 새것이면 알림이 알림을 부르지 않게 남기지 않는다. */
    private void recovered() {
        try {
            long size = file.size();
            synchronized (this) {
                RunFile.Entry report = closing || told > 0 && seq == told + 1 ? null : report(Cause.RECOVERED, size);
                if (report != null) {
                    waiting.add(report);
                }
            }
        } catch (IOException | RuntimeException | Error e) {
            failures++;
        }
    }

    /** 앞서 알린 뒤의 순번을 알린다(docs/data/events-h.md). 한도에 닿았어도 만든다. 새 순번이 없으면 null이다. */
    private synchronized RunFile.Entry report(Cause cause, long size) {
        if (seq == told) {
            return null;
        }
        Event event = Event.of("collection_reported").with("cause", cause).with("seq_from", told + 1).with("seq_to", seq)
                .with("pending", 0).with("dropped", lost - lostTold).with("retry", retries).with("file_kb", size / 1024);
        RunFile.Entry report = new RunFile.Entry(seq + 1, ZonedDateTime.now(clock), (System.nanoTime() - began) / 1_000_000, event);
        told = seq++;
        lostTold = lost;
        retries = 0;
        return report;
    }

    /** 닫을 때의 알림을 쓴다. 못 쓰면 그 순번은 비고, 끝 줄은 그대로 쓴다. */
    private void reportClose() {
        RunFile.Entry report = null;
        boolean wrote = false;
        try {
            report = report(Cause.CLOSE, file.size());
            wrote = report != null && file.write(List.of(report));
        } catch (IOException | RuntimeException | Error e) {
            failures++;
        }
        if (report != null && !wrote) {
            synchronized (this) {
                lost++;
            }
        }
    }

    private void end() {
        reportClose();
        long last;
        long dropped;
        synchronized (this) {
            last = seq;
            dropped = lost;
        }
        try {
            file.end(last, dropped, failures);
        } catch (IOException | RuntimeException | Error e) {
            failures++;
        }
    }
}
