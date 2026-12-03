package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.model.PerfEvents.Op;
import planningpet.usage.MemoryUsageLog;

/** CPU와 메모리의 표본(docs/data/events-g.md). 시간과 CPU는 검사가 옮긴다. */
class ResourceLogTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-18T10:00"));
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private long seconds;
    private Duration used = Duration.ZERO;
    private boolean visible;
    private final ResourceLog resource = new ResourceLog(data, app.perf(), () -> visible, () -> "일정관리", () -> seconds * 1_000_000_000L, () -> used);

    /** 30초마다 tick을 부르며 minutes를 보내고 1분마다 CPU를 perMinute초 쓴다. */
    private void pass(int minutes, double perMinute) {
        for (int i = 0; i < minutes * 2; i++) {
            seconds += 30;
            used = used.plusMillis(Math.round(perMinute * 500));
            resource.tick();
        }
    }

    /** "간격 CPU 보임"의 목록. 힙은 0보다 큰지만 본다. */
    private List<String> samples() {
        return log.all("resource_sampled").stream().map(m -> {
            Map<String, Object> rest = new HashMap<>(m);
            assertTrue(rest.remove("heap_mb") instanceof Long v && v > 0);
            String text = rest.remove("interval_min") + " " + rest.remove("cpu_pct") + " " + rest.remove("window_visible");
            assertEquals(Map.of("screen", "schedule", "reduce_motion", data.isReduceMotion()), rest);
            return text;
        }).toList();
    }

    /** 보이는 동안 30분마다, 숨은 동안 2시간마다. CPU는 그 간격의 평균이다. */
    @Test
    void everyHalfHourShownAndTwoHoursHidden() {
        visible = true;
        resource.tick();
        pass(29, 6);
        assertEquals(List.of(), samples());
        pass(31, 6);
        assertEquals(List.of("30 10 true", "30 10 true"), samples());
        visible = false;
        pass(119, 0.6);
        assertEquals(2, samples().size());
        pass(1, 0.6);
        assertEquals(List.of("120 1 false"), samples().subList(2, 3));
        pass(120, 120);
        assertEquals(List.of("120 200 false"), samples().subList(3, 4));
    }

    /** 보임이 바뀌면 1분이 지난 것만 앞의 보임으로 남기고, 1분이 되지 않은 것은 뒤에 든다. */
    @Test
    void visibilityChange() {
        visible = true;
        resource.tick();
        pass(3, 0);
        visible = false;
        pass(3, 0);
        assertEquals(List.of("3 0 true"), samples());
        visible = true;
        seconds += 5;
        resource.tick();
        assertEquals(List.of("3 0 true", "2 0 false"), samples());
        visible = false;
        resource.tick();
        assertEquals(2, samples().size());
    }

    /** CPU를 모르면 적지 않고, 다시 알면 그 다음 표본부터 적는다. */
    @Test
    void unknownCpu() {
        visible = true;
        resource.tick();
        used = null;
        seconds += 1800;
        resource.tick();
        used = Duration.ofSeconds(5);
        seconds += 1800;
        resource.tick();
        pass(30, 3);
        assertEquals(List.of("30 null true", "30 null true", "30 5 true"), samples());
    }

    /** 요약은 표본을 남긴 뒤의 타이머마다 하나씩이다. */
    @Test
    void summariesFollowOneByOne() {
        visible = true;
        resource.tick();
        app.perf().timed(Op.STATS, () -> { }).run();
        app.peek();
        pass(29, 0);
        assertEquals(0, log.all("perf_summarized").size());
        pass(1, 0);
        assertEquals(List.of(1, 0), List.of(samples().size(), log.all("perf_summarized").size()));
        seconds += 30;
        resource.tick();
        assertEquals("stats", log.only("perf_summarized").get("op"));
        pass(28, 0);
        assertEquals(List.of(1, 2), List.of(samples().size(), log.all("perf_summarized").size()));
    }

    /** 운영체제에서 CPU를 읽는다. */
    @Test
    void readsThisProcess() {
        long[] at = {0};
        ResourceLog real = new ResourceLog(data, app.perf(), () -> true, () -> "홈", () -> at[0], ResourceLog::processCpu);
        real.tick();
        at[0] = Duration.ofMinutes(30).toNanos();
        real.tick();
        assertTrue(log.only("resource_sampled").get("cpu_pct") instanceof Long v && v >= 0);
    }
}
