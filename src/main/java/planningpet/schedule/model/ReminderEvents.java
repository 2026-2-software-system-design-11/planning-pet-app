package planningpet.schedule.model;

import planningpet.app.model.AppData;
import planningpet.app.model.WindowEvents;
import planningpet.usage.model.Event;

/** 일정 시작 알림의 사용 기록(docs/data/events-d.md). */
public final class ReminderEvents {
    private ReminderEvents() {
    }

    /** 알림을 띄우라고 부른 것. 실제로 떴는지는 모른다. */
    public static Event shown(AppData data, Reminder r, WindowEvents.Seen seen) {
        return TaskEvents.ref(data, "reminder_shown", r.task()).with("kind", r.task().getKind()).with("minutes_to_start", r.minutes())
                .with("window_visible", seen.visible()).with("window_active", seen.active()).with("tray_ok", seen.tray());
    }
}
