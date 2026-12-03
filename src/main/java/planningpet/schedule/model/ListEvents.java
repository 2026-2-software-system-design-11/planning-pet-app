package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import planningpet.usage.model.Event;

/** 일정 목록과 시간표의 사용 기록(docs/data/events-d.md, week_moved는 events-f.md). */
public final class ListEvents {
    private ListEvents() {
    }

    public static Event menuOpened(ListPlace place, Task t) {
        return Event.of("task_menu_opened").with("place", place).with("kind", t.getKind()).with("is_done", t.isDone());
    }

    /** 누른 뒤 접혔는가와 묶음의 줄 수. list는 그 묶음이 있는 목록이다. */
    public static Event folded(ListPlace list, boolean folded, int done) {
        return Event.of("done_group_folded").with("list", list).with("folded", folded).with("done_count", done);
    }

    /** 내려간 줄의 수와 그 가운데 다른 앱에서 끝낸 줄의 수. */
    public static Event settled(int rows, int otherApp) {
        return Event.of("done_row_settled").with("row_count", rows).with("other_app_count", otherApp);
    }

    /** 일정관리의 보이는 주를 옮긴 단추. */
    public enum WeekVia { PREV, NEXT, TODAY }

    /** week는 누른 뒤 보이는 주의 첫날, now는 오늘이 든 주의 첫날이다. 지난 주가 음수다. */
    public static Event weekMoved(WeekVia via, LocalDate week, LocalDate now) {
        return Event.of("week_moved").with("via", via).with("weeks_from_now", ChronoUnit.WEEKS.between(now, week));
    }
}
