package planningpet.app.view;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import planningpet.app.controller.Perf;
import planningpet.app.model.AppData;
import planningpet.app.model.PerfEvents;

/** 앱이 쓴 CPU와 메모리와 걸린 시간을 남긴다(docs/data/events-g.md). 스레드를 두지 않고 30초 타이머(Tray)가 tick을 부른다. */
public final class ResourceLog {
    private static final long MINUTE = 60_000_000_000L;
    /** 앱 창이 보이는 동안과 숨은 동안의 간격(분). 임시로 정했다. */
    private static final long SHOWN = 10;
    private static final long HIDDEN = 120;
    private final AppData data;
    private final Perf perf;
    private final BooleanSupplier visible;
    private final Supplier<String> screen;
    private final LongSupplier nanos;
    /** 이 프로세스가 쓴 CPU. 모르면 null이다. */
    private final Supplier<Duration> cpu;
    private boolean started;
    private long at;
    private Duration used;
    private boolean was;

    /** visible은 앱 창이 보이는가, screen은 지금 화면의 이름이다. */
    public ResourceLog(AppData data, Perf perf, BooleanSupplier visible, Supplier<String> screen) {
        this(data, perf, visible, screen, System::nanoTime, ResourceLog::processCpu);
    }

    ResourceLog(AppData data, Perf perf, BooleanSupplier visible, Supplier<String> screen, LongSupplier nanos, Supplier<Duration> cpu) {
        this.data = data;
        this.perf = perf;
        this.visible = visible;
        this.screen = screen;
        this.nanos = nanos;
        this.cpu = cpu;
    }

    /** 이 프로세스가 쓴 CPU만 읽는다. ProcessHandle.info()는 명령줄과 사용자 이름도 함께 읽어 쓰지 않는다. 설치 파일의 기본 모듈에 있지만 없으면 null이다. */
    static Duration processCpu() {
        try {
            long nanos = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getProcessCpuTime();
            return nanos < 0 ? null : Duration.ofNanos(nanos);
        } catch (LinkageError | RuntimeException e) {
            return null;
        }
    }

    /** 처음에는 잴 자리만 잡는다. 간격이 지났거나, 보임이 바뀌었고 1분이 지났으면 하나 남긴다. 그 뒤로 부를 때마다 걸린 시간의 요약을 하나씩 남긴다. */
    public void tick() {
        long now = nanos.getAsLong();
        boolean shown = visible.getAsBoolean();
        if (!started) {
            started = true;
            at = now;
            used = cpu.get();
            was = shown;
            return;
        }
        long minutes = (now - at) / MINUTE;
        if (minutes >= (was ? SHOWN : HIDDEN) || shown != was && minutes >= 1) {
            sample(now, minutes, was);
            perf.due();
        } else {
            perf.next();
        }
        was = shown;
    }

    private void sample(long now, long minutes, boolean shown) {
        Duration next = cpu.get();
        Long percent = used == null || next == null ? null : Math.round(next.minus(used).toNanos() * 100.0 / (now - at));
        Runtime java = Runtime.getRuntime();
        long heap = (java.totalMemory() - java.freeMemory()) / (1024 * 1024);
        data.usage().record(() -> PerfEvents.sampled(data, minutes, percent, heap, shown, screen.get()));
        at = now;
        used = next;
    }
}
