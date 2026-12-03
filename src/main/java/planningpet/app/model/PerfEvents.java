package planningpet.app.model;

import planningpet.usage.model.Event;

/** 앱이 쓴 것의 기록(docs/data/events-g.md). */
public final class PerfEvents {
    private PerfEvents() {
    }

    /** minutes 동안의 표본. cpu는 그동안의 평균(코어 하나가 100)이고 모르면 null이다. visible은 그동안 앱 창이 보였는가이다. */
    public static Event sampled(AppData data, long minutes, Long cpu, long heap, boolean visible, String screen) {
        Event e = Event.of("resource_sampled").with("interval_min", minutes).with("heap_mb", heap).with("window_visible", visible)
                .with("screen", WindowEvents.Screen.of(screen)).with("reduce_motion", data.isReduceMotion());
        return cpu == null ? e : e.with("cpu_pct", cpu);
    }
}
