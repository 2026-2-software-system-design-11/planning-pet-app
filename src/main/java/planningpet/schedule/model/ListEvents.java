package planningpet.schedule.model;

import planningpet.usage.model.Event;

/** 일정 목록과 시간표의 사용 기록(docs/data/events-d.md). */
public final class ListEvents {
    private ListEvents() {
    }

    public static Event menuOpened(ListPlace place, Task t) {
        return Event.of("task_menu_opened").with("place", place).with("kind", t.getKind()).with("is_done", t.isDone());
    }

    /** 누른 뒤 접혔는가와 묶음의 줄 수. */
    public static Event folded(boolean folded, int done) {
        return Event.of("done_group_folded").with("folded", folded).with("done_count", done);
    }

    /** 내려간 줄의 수와 그 가운데 다른 앱에서 끝낸 줄의 수. */
    public static Event settled(int rows, int otherApp) {
        return Event.of("done_row_settled").with("row_count", rows).with("other_app_count", otherApp);
    }
}
