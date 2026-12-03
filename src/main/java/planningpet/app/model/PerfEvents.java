package planningpet.app.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import planningpet.usage.model.Event;

/** 앱이 쓴 것의 기록(docs/data/events-g.md). */
public final class PerfEvents {
    /** 시간을 재는 일. */
    public enum Op { SAVE, REFRESH_HOME, REFRESH_SCHEDULE, REFRESH_ROOM, STATS, REFRESH_SETTINGS, QUICK_PARSE, AUTO_PLACE, PEEK, REFRESH }

    /** 구간의 처음(ms). 첫 구간은 0부터다. */
    private static final int[] FROM = {0, 1, 2, 5, 10, 20, 50, 100, 200, 500, 1000};

    private PerfEvents() {
    }

    /** micros는 짧은 차례로 놓은 걸린 시간(백만분의 1초)이고 비지 않았다. */
    public static Event summarized(AppData data, Op op, int[] micros) {
        List<Long> bins = new ArrayList<>(Collections.nCopies(FROM.length, 0L));
        for (int t : micros) {
            int bin = FROM.length - 1;
            while (t < FROM[bin] * 1000L) {
                bin--;
            }
            bins.set(bin, bins.get(bin) + 1);
        }
        return Event.of("perf_summarized").with("op", op).with("count", micros.length).with("bins", bins).with("p50_ms", rank(micros, 50))
                .with("p95_ms", rank(micros, 95)).with("max_ms", micros[micros.length - 1] / 1000)
                .with("task_count", data.getBook().getTasks().size());
    }

    /** percent번째(올림)의 ms. */
    private static int rank(int[] micros, int percent) {
        return micros[(int) ((micros.length * (long) percent + 99) / 100) - 1] / 1000;
    }

    /** minutes 동안의 표본. cpu는 그동안의 평균(코어 하나가 100)이고 모르면 null이다. visible은 그동안 앱 창이 보였는가이다. */
    public static Event sampled(AppData data, long minutes, Long cpu, long heap, boolean visible, String screen) {
        Event e = Event.of("resource_sampled").with("interval_min", minutes).with("heap_mb", heap).with("window_visible", visible)
                .with("screen", WindowEvents.Screen.of(screen)).with("reduce_motion", data.isReduceMotion());
        return cpu == null ? e : e.with("cpu_pct", cpu);
    }
}
