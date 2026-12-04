package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.ThemeOn;
import planningpet.usage.MemoryUsageLog;

/** 통계의 사용 기록(docs/data/events-f.md). */
@ExtendWith(ThemeOn.class)
class StatsEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final StatsScreen stats = new StatsScreen(data);

    /** 누름 하나에 한 건이고 지난 기간이 음수다. 다시 누름은 기간이 그대로이고 메뉴로 열기는 남기지 않는다. */
    @Test
    void periodChanged() {
        stats.refresh();
        stats.weekButton.doClick(0);
        stats.prevButton.doClick(0);
        stats.prevButton.doClick(0);
        stats.nextButton.doClick(0);
        stats.monthButton.doClick(0);
        stats.monthButton.doClick(0);
        stats.prevButton.doClick(0);
        stats.shown();
        stats.weekButton.doClick(0);
        assertEquals(List.of(period("week", 0), period("prev", -1), period("prev", -2), period("next", -1), period("month", 0),
                period("month", 0), period("prev", -1), period("week", 0)),
                log.all("stats_period_changed"));
    }

    /** 올린 때 하나이고 칸을 옮겨도 늘지 않으며, 나갔다 들어오면 다시 하나다. 데이터가 다시 그려져도 같다. */
    @Test
    void chartHovered() {
        stats.refresh();
        stats.trend.setSize(600, 200);
        move(60);
        move(300);
        stats.refresh();
        move(310);
        assertEquals(1, log.all("chart_hovered").size());
        stats.trend.dispatchEvent(new MouseEvent(stats.trend, MouseEvent.MOUSE_EXITED, 0, 0, -1, 50, 0, false));
        move(300);
        assertEquals(2, log.all("chart_hovered").size());
    }

    private void move(int x) {
        stats.trend.dispatchEvent(new MouseEvent(stats.trend, MouseEvent.MOUSE_MOVED, 0, 0, x, 50, 0, false));
    }

    private static Map<String, Object> period(String action, long from) {
        return Map.of("action", action, "periods_from_now", from);
    }
}
