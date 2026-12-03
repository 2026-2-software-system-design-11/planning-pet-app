package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.usage.MemoryUsageLog;

/** 앱 창의 활성 변화의 사용 기록(docs/data/events-b.md). 창과 5초는 쓰지 않고 남기는 일을 부른다. */
class FocusLogTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private String screen = "홈";
    private Long idle;
    private final FocusLog focus = new FocusLog(data, app, () -> screen, () -> idle);

    /** 시간을 뺀 값. 첫 변화는 마지막 변화보다 앞이다. */
    private List<Map<String, Object>> got() {
        return log.all("window_focus_changed").stream().map(p -> {
            assertTrue((long) p.get("merged_from_ms") >= (long) p.get("merged_to_ms"));
            Map<String, Object> rest = new HashMap<>(p);
            rest.keySet().removeAll(List.of("merged_from_ms", "merged_to_ms"));
            return rest;
        }).toList();
    }

    /** 묶은 것마다 하나이고 마지막 상태와 마지막 화면, 첫 변화 앞에 쉰 초를 적는다. */
    @Test
    void merged() {
        focus.flush();
        focus.changed(true, null);
        focus.flush();
        idle = 7L;
        focus.changed(false, null);
        screen = "통계";
        idle = 1L;
        focus.changed(true, null);
        focus.changed(false, null);
        focus.flush();
        focus.flush();
        assertEquals(List.of(Map.of("gained", true, "screen", "home", "merged_count", 1L),
                Map.of("gained", false, "screen", "stats", "merged_count", 3L, "idle_before_sec", 7L)), got());
    }

    /** 처음부터 시작해 버린 앱 창은 기록하지 않는다(D-153). */
    @Test
    void over() {
        focus.changed(true, null);
        focus.flush();
        app.setEnded(latest -> { });
        app.startedOver();
        focus.changed(false, null);
        focus.flush();
        assertEquals(1, got().size());
    }
}
