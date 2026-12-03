package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.ThemeOn;
import planningpet.usage.MemoryUsageLog;

/** 홈 달력의 사용 기록(docs/data/events-f.md). */
@ExtendWith(ThemeOn.class)
class CalendarEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final CalendarPanel calendar = new CalendarPanel(data, day -> { });

    /** 칸과 "오늘"은 길이 다르고 지난 날이 음수다. 알림이 부르는 pick은 남기지 않는다. */
    @Test
    void datePicked() {
        calendar.refresh();
        click(15);
        click(20);
        calendar.pick(LocalDate.of(2026, 11, 9));
        calendar.refresh(); // "오늘"은 다시 그린 뒤에 켜진다
        calendar.today.doClick(0);
        assertEquals(List.of(Map.of("via", "cell", "days_from_today", -3L), Map.of("via", "cell", "days_from_today", 2L),
                Map.of("via", "today", "days_from_today", 0L)), log.all("date_picked"));
    }

    /** 2026년 11월 1일이 일요일이고 한 주가 월요일부터라 앞의 여섯 칸은 10월이다. */
    private void click(int day) {
        Component cell = calendar.grid.getComponent(5 + day);
        cell.dispatchEvent(new MouseEvent(cell, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    void monthMoved() {
        calendar.prev.doClick(0);
        calendar.next.doClick(0);
        assertEquals(List.of(Map.of("delta", -1L), Map.of("delta", 1L)), log.all("calendar_month_moved"));
    }
}
