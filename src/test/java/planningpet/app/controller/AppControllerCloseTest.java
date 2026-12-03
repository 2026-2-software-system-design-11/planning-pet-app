package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.model.RunEvents;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;

/** 06 25번 창 닫기와 끝내기. 번호는 docs/porting/tray.md 2절. 지금은 11-16(월) 14:50이다. */
class AppControllerCloseTest {
    private final AppData data = Apps.data("2026-11-16T14:50");
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final AppController app = new AppController(data, store, errors::add);
    private int heard;

    AppControllerCloseTest() {
        data.onChange(() -> heard++);
    }

    @Test
    void T_WIN_1_firstCloseNotices() {
        app.onWindowShown();
        int saves = store.saves;
        assertEquals(CloseAction.HIDE_WITH_NOTICE, app.onClose(true));
        assertFalse(app.isWindowVisible());
        assertTrue(data.isTrayNoticeShown());
        assertEquals(saves + 1, store.saves);
    }

    @Test
    void T_WIN_2_laterCloseHides() {
        data.setTrayNoticeShown(true);
        app.onWindowShown();
        int saves = store.saves;
        assertEquals(CloseAction.HIDE, app.onClose(true));
        assertFalse(app.isWindowVisible());
        assertEquals(saves, store.saves);
    }

    @Test
    void T_WIN_3_noTrayQuits() {
        assertEquals(CloseAction.QUIT, app.onClose(false));
        assertFalse(data.isTrayNoticeShown());
        assertEquals(0, store.saves);
    }

    /** 숨긴 것마다 하나를 기록한다(#791). 트레이가 없어 끝낸 것은 아니다. */
    @Test
    void eventsOfHidden() {
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        boolean[] typed = new boolean[1];
        app.setQuickTyped(() -> typed[0]);
        app.onWindowShown();
        app.onClose(false);
        assertEquals(List.of(), log.all("window_hidden"));
        store.failing = true;
        app.onClose(true);
        store.failing = false;
        typed[0] = true;
        app.onWindowShown();
        app.onClose(true);
        app.onWindowShown();
        app.onClose(true);
        assertEquals(List.of(hidden(true, false), hidden(true, true), hidden(false, true)), log.without("seconds_shown", "window_hidden"));
    }

    /** 앱 창이 없는 첫 화면(D-153)에는 빠른 추가 칸이 없고 앱 창을 연 적도 없다. */
    @Test
    void eventsOfFirstScreenHidden() {
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.onClose(true);
        assertEquals(Map.of("first_notice", true), log.only("window_hidden"));
    }

    private static Map<String, Object> hidden(boolean notice, boolean typed) {
        return Map.of("first_notice", notice, "quick_text_left", typed);
    }

    @Test
    void E_CLOSE_1_noticeSaveFails() {
        store.failing = true;
        assertEquals(CloseAction.HIDE_WITH_NOTICE, app.onClose(true));
        assertEquals(CloseAction.HIDE_WITH_NOTICE, app.onClose(true));
        assertFalse(data.isTrayNoticeShown());
        String text = "처음 창 닫기 안내 저장에 실패해서 바꾸기 전으로 돌렸어요.";
        assertEquals(List.of(text, text), errors);
    }

    @Test
    void E_CLOSE_2_closedWindowWaitsForNewDay() {
        data.setLastOpenDay(Tasks.d(16));
        data.setTrayNoticeShown(true);
        DayWatcher watcher = new DayWatcher(data, app);
        app.onWindowShown();
        String line = app.getBubble().getLine();
        app.onClose(true);
        heard = 0;
        watcher.tick(LocalDateTime.of(2026, 11, 17, 4, 0, 10));
        assertEquals(line, app.getBubble().getLine());
        assertEquals(Tasks.d(16), data.getLastOpenDay());
        assertEquals(1, heard);
    }

    @Test
    void E_CLOSE_3_quitRunsGivenExit() {
        app.quit(RunEvents.Via.TRAY);
        int[] quits = {0};
        app.setQuit(() -> quits[0]++);
        app.quit(RunEvents.Via.TRAY);
        assertEquals(1, quits[0]);
    }

    /** app_quit은 끝내기 앞에 적고 실행에 하나다. */
    @Test
    void quitIsRecordedOnceBeforeExit() {
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        List<String> names = new ArrayList<>();
        app.setQuit(() -> names.addAll(log.names()));
        app.quit(RunEvents.Via.QUIT_KEY);
        app.quit(RunEvents.Via.TRAY);
        assertEquals(List.of("app_quit", "app_quit"), names);
        assertEquals(Map.of("via", "quit_key"), log.only("app_quit"));
    }
}
