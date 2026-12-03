package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.model.WindowEvents;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Reminder;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/** 06 17번을 부르는 dueReminders. 번호는 docs/porting/tray.md 2절. 할 일은 11-16 15:00 "통계 과제"다. */
class AppControllerReminderTest {
    private final AppData data = Apps.data("2026-11-16T14:50", Tasks.task("통계 과제", Tasks.d(16)).at("15:00").task());
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });

    static List<String> texts(AppController app, String time) {
        return app.dueReminders(LocalDateTime.parse("2026-11-16T" + time)).stream().map(Reminder::text).toList();
    }

    @Test
    void E_NTF_8_sentKeptWhileRunning() {
        assertEquals(List.of("통계 과제 10분 뒤 시작"), texts(app, "14:50:00"));
        assertEquals(List.of(), texts(app, "14:50:30"));
    }

    @Test
    void E_NTF_9_restartedAppRemindsAgain() {
        texts(app, "14:50:00");
        AppController again = new AppController(data, new MemoryStore(), e -> { });
        assertEquals(List.of("통계 과제 5분 뒤 시작"), texts(again, "14:55:00"));
    }

    /** 알림 하나에 한 건이고 보낸 알림은 다시 남지 않는다. */
    @Test
    void shownIsRecordedOnce() {
        AppData data = Apps.data("2026-11-16T14:50", Tasks.task("통계 과제", Tasks.d(16)).at("15:00").task(),
                Tasks.task("수업", Tasks.d(16)).kind(Kind.FIXED).at("15:05").series("묶음", Repeat.DAILY).task(),
                Tasks.task("저녁", Tasks.d(16)).at("18:00").task());
        data.setSamples(Set.of("통계 과제"), Map.of());
        MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-16T14:50"));
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        texts(app, "14:49:59");
        assertEquals(List.of(), log.all("reminder_shown"));
        texts(app, "14:50:00");
        Map<String, Object> task = Map.of("task_ref", Ref.task("통계 과제"), "is_sample", true, "kind", "task", "minutes_to_start", 10L,
                "window_visible", false, "window_active", false, "tray_ok", false);
        assertEquals(List.of(task), log.all("reminder_shown"));
        app.setSeen(() -> new WindowEvents.Seen(true, true, true, true));
        texts(app, "14:58:30");
        texts(app, "14:59:00");
        Map<String, Object> fixed = Map.of("task_ref", Ref.task("수업"), "series_ref", Ref.series("묶음"), "is_sample", false, "kind", "fixed",
                "minutes_to_start", 7L, "window_visible", true, "window_active", true, "tray_ok", true);
        assertEquals(List.of(task, fixed), log.all("reminder_shown"));
    }
}
