package planningpet.usage;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Assertions;
import planningpet.app.model.AppData;
import planningpet.usage.model.Event;
import planningpet.usage.model.Usage;
import planningpet.usage.model.UsageLog;

/** 받은 이벤트를 드는 기록. 검사가 함께 쓴다. */
public final class MemoryUsageLog implements UsageLog {
    /** 받은 시각. */
    public final List<ZonedDateTime> times = new CopyOnWriteArrayList<>();
    private final List<Event> events = new CopyOnWriteArrayList<>();

    /** data에 잇는다. 기록하다 난 오류는 던진다. */
    public static MemoryUsageLog on(AppData data, Clock clock) {
        MemoryUsageLog log = new MemoryUsageLog();
        data.useUsage(new Usage(clock, log, e -> {
            throw new AssertionError("기록하다 난 오류", e);
        }));
        return log;
    }

    @Override
    public void add(ZonedDateTime at, Event event) {
        times.add(at);
        events.add(event);
    }

    /** 저장마다 남는 save_timed는 뺀다. 그것은 all로 본다. */
    public List<String> names() {
        return events.stream().map(Event::name).filter(n -> !n.equals("save_timed")).toList();
    }

    /** 그 이름이 꼭 하나일 때의 속성. */
    public Map<String, Object> only(String name) {
        List<Map<String, Object>> found = all(name);
        Assertions.assertEquals(1, found.size(), name + " " + names());
        return found.get(0);
    }

    /** 잴 때마다 다른 속성 하나를 뺀 것. 0 이상의 수인지만 본다. */
    public List<Map<String, Object>> without(String key, String name) {
        return all(name).stream().map(m -> {
            Map<String, Object> rest = new HashMap<>(m);
            Assertions.assertTrue(rest.remove(key) instanceof Long v && v >= 0, key);
            return rest;
        }).toList();
    }

    public List<Map<String, Object>> all(String name) {
        return events.stream().filter(e -> e.name().equals(name)).map(Event::props).toList();
    }
}
