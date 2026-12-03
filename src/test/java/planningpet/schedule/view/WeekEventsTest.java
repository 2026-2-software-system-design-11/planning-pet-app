package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.usage.MemoryUsageLog;

/** 일정관리에서 주를 옮긴 사용 기록(docs/data/events-f.md). */
@ExtendWith(ThemeOn.class)
class WeekEventsTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final AppData data = Apps.data(clock);
    private final MemoryUsageLog log = MemoryUsageLog.on(data, clock);
    private final ScheduleScreen screen = screen();

    /** 누름마다 하나이고 누른 뒤의 주를 적는다. 이번 주에서는 "오늘"이 꺼져 있다. */
    @Test
    void pressed() {
        screen.today.doClick(0);
        screen.prev.doClick(0);
        screen.prev.doClick(0);
        screen.next.doClick(0);
        screen.today.doClick(0);
        screen.today.doClick(0);
        screen.next.doClick(0);
        assertEquals(List.of(week("prev", -1), week("prev", -2), week("next", -1), week("today", 0), week("next", 1)), log.all("week_moved"));
    }

    /** 한 주 시작의 설정을 따르고, 앱이 옮긴 주는 남기지 않는다. */
    @Test
    void movedByApp() {
        data.setWeekStart(DayOfWeek.SUNDAY);
        screen.refresh();
        screen.move(LocalDate.of(2026, 11, 22));
        screen.move(LocalDate.of(2026, 11, 15));
        clock.now = LocalDateTime.parse("2026-11-22T10:00");
        screen.refresh();
        assertEquals(LocalDate.of(2026, 11, 22), screen.weekStart());
        assertEquals(List.of(), log.all("week_moved"));
        screen.next.doClick(0);
        assertEquals(List.of(week("next", 1)), log.all("week_moved"));
    }

    private static Map<String, Object> week(String via, long weeks) {
        return Map.of("via", via, "weeks_from_now", weeks);
    }

    private ScheduleScreen screen() {
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        ScheduleScreen s = new ScheduleScreen(data, app, new RewardController(data, app), clock);
        s.refresh();
        return s;
    }
}
