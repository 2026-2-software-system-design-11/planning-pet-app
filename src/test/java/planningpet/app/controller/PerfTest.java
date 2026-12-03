package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.model.PerfEvents;
import planningpet.app.model.PerfEvents.Op;
import planningpet.app.model.RunEvents;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Usage;

/** 일마다 걸린 시간의 요약(docs/data/events-g.md). */
class PerfTest {
    private static final long MS = 1_000_000;
    private final AppData data = Apps.data("2026-11-18T10:00", Tasks.task("과제", Tasks.d(18)).task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-18T10:00"));
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, e -> { });
    private final Perf perf = app.perf();

    /** 남은 요약의 "일 횟수". */
    private List<String> summaries() {
        return log.all("perf_summarized").stream().map(m -> m.get("op") + " " + m.get("count")).toList();
    }

    /** 구간마다의 횟수와 이 요약 안의 값. 차례가 섞여도 같고 ms로 내린다. */
    @Test
    void binsAndRanks() {
        LongStream.of(1000, 0, 1, 2, 5, 10, 20, 50, 100, 200, 500, 1999, 999).forEach(t -> perf.add(Op.STATS, t * MS));
        perf.add(Op.STATS, MS - 1);
        perf.due();
        perf.next();
        assertEquals(Map.of("op", "stats", "count", 14L, "bins", List.of(2L, 1L, 1L, 1L, 1L, 1L, 1L, 1L, 1L, 2L, 2L), "p50_ms", 20L,
                "p95_ms", 1999L, "max_ms", 1999L, "task_count", 1L), log.only("perf_summarized"));
    }

    /** 하나와 백 개. 95%째는 올림이다. */
    @Test
    void ranksOfOneAndHundred() {
        assertEquals(List.of(7L, 7L), ranks(7));
        assertEquals(List.of(50L, 95L), ranks(IntStream.rangeClosed(1, 100).toArray()));
        assertEquals(List.of(1L, 2L), ranks(1, 2));
    }

    private List<Long> ranks(int... ms) {
        Map<String, Object> p = PerfEvents.summarized(data, Op.SAVE, IntStream.of(ms).map(m -> m * 1000).toArray()).props();
        return List.of((Long) p.get("p50_ms"), (Long) p.get("p95_ms"));
    }

    /** 차례가 된 일을 부를 때마다 하나씩 남기고 비운다. 하지 않은 일은 없다. */
    @Test
    void oneAtATime() {
        perf.next();
        perf.due();
        perf.next();
        assertEquals(List.of(), summaries());
        perf.add(Op.PEEK, MS);
        perf.add(Op.SAVE, MS);
        perf.due();
        perf.add(Op.PEEK, MS);
        perf.add(Op.STATS, MS);
        perf.next();
        assertEquals(List.of("save 1"), summaries());
        perf.next();
        perf.next();
        assertEquals(List.of("save 1", "peek 2"), summaries());
        perf.due();
        perf.next();
        assertEquals(List.of("save 1", "peek 2", "stats 1"), summaries());
    }

    /** 저장은 실패한 것도 세고 던진 것은 세지 않는다. 읽기는 0.5초의 것과 물음 앞의 것을 나눈다. 끝낼 때 app_quit 앞에 모두 남긴다. */
    @Test
    void savesAndReadsUntilQuit() {
        app.change("출석", () -> { });
        store.failing = true;
        app.change("출석", () -> { });
        assertThrows(IllegalStateException.class, () -> app.change("출석", () -> {
            throw new IllegalStateException();
        }));
        app.peek();
        app.peek();
        app.refresh();
        perf.timed(Op.REFRESH_HOME, () -> { }).run();
        assertEquals("값", perf.time(Op.QUICK_PARSE, () -> "값"));
        app.quit(RunEvents.Via.TRAY);
        assertEquals(List.of("save 2", "refresh_home 1", "quick_parse 1", "peek 2", "refresh 1"), summaries());
        assertEquals("app_quit", log.names().get(log.names().size() - 1));
        app.quit(RunEvents.Via.TRAY);
        assertEquals(5, summaries().size());
    }

    /** 모으다 난 오류와 요약하다 난 오류는 본 일과 끝내기를 막지 않는다. 본 일이 던진 것은 그대로 나간다. */
    @Test
    void errorsDoNotStopTheWork() {
        data.useUsage(new Usage(Apps.clock("2026-11-18T10:00"), log));
        int[] done = {0};
        assertEquals("값", perf.time(null, () -> "값"));
        perf.timed(null, () -> done[0]++).run();
        assertThrows(IllegalStateException.class, () -> perf.time(Op.STATS, () -> {
            throw new IllegalStateException();
        }));
        perf.add(Op.SAVE, -5 * MS); // 구간이 없는 값이라 요약하다 던진다.
        perf.add(Op.STATS, MS);
        app.setQuit(() -> done[0] += 10);
        app.quit(RunEvents.Via.TRAY);
        assertEquals(11, done[0]);
        assertEquals(List.of("app_error", "app_error", "perf_summarized", "app_quit"), log.names());
    }
}
