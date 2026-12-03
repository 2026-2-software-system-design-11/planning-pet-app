package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.SaveFailure;
import planningpet.usage.BrokenUsageLog;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Event;
import planningpet.usage.model.Usage;

/** 저장과 기록의 차례(D-161, 06 37번). */
class AppControllerUsageTest {
    private final AppData data = new AppData(Clock.systemDefaultZone());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
    /** 일어난 차례. */
    private final List<String> order = new ArrayList<>();
    private IOException failure = new IOException("디스크가 찼다");
    private boolean failing;
    private final DataStore store = new DataStore() {
        public LoadResult load() { return LoadResult.firstRun(); }
        public void save(AppData d) throws IOException {
            order.add("저장");
            if (failing) {
                throw failure;
            }
        }
    };
    private final AppController app = new AppController(data, store, e -> order.add("창 " + log.names()));

    AppControllerUsageTest() {
        data.onChange(() -> order.add("알림 " + data.getPoints()));
    }

    private boolean change(Runnable edit) {
        return app.change("출석", edit, () -> order.add("기록 " + data.getPoints()), () -> order.add("실패 기록 " + data.getPoints()));
    }

    /** 커밋한 뒤, 화면에 알리기 앞에 한 번. */
    @Test
    void savedIsCalledAfterTheSaveAndBeforeTelling() {
        assertTrue(change(() -> data.setPoints(50)));
        assertEquals(List.of("저장", "기록 50", "알림 50"), order);
    }

    /** T-USE-4: 되돌린 뒤, 알림과 실패 창 앞에 한 번. */
    @Test
    void failedIsCalledBeforeTellingAndTheErrorWindow() {
        failing = true;
        assertFalse(change(() -> data.setPoints(50)));
        assertEquals(List.of("저장", "실패 기록 0", "알림 0", "창 [save_failed]"), order);
    }

    @Test
    void neitherWhenTheEditThrows() {
        assertThrows(IllegalStateException.class, () -> change(() -> {
            throw new IllegalStateException();
        }));
        assertEquals(List.of("알림 0"), order);
    }

    /** T-USE-1의 실패한 저장: 이름, 실패의 종류, 기다린 시간만 남고 예외의 글은 없다. */
    @Test
    void failedSaveIsRecordedOnce() {
        failing = true;
        change(() -> data.setPoints(50));
        assertEquals(Map.of("what", "attend", "error_kind", "other", "wait_ms", 0L), log.only("save_failed"));
        failure = new SaveFailure(SaveFailure.Kind.LOCKED, 3_012, "잠김");
        app.change("토익 공부", () -> { });
        assertEquals(Map.of("what", "other", "error_kind", "locked", "wait_ms", 3_012L), log.all("save_failed").get(1));
        assertEquals(List.of("save_failed", "save_failed"), log.names());
    }

    /** 저장마다 걸린 시간 하나. onSaved와 onFailed 앞이고 잠금을 놓은 뒤다. */
    @Test
    void everySaveIsTimed() {
        List<Object> seen = new ArrayList<>();
        Runnable look = () -> seen.add(log.all("save_timed").size());
        app.change("출석", () -> sleep(30), look, look);
        assertEquals(Map.of("what", "attend", "ok", true, "task_count", 0L), log.without("ms", "save_timed").get(0));
        assertTrue((long) log.only("save_timed").get("ms") >= 30);
        failing = true;
        app.change("출석", () -> { }, look, look);
        assertEquals(Map.of("what", "attend", "ok", false, "task_count", 0L), log.without("ms", "save_timed").get(1));
        assertEquals(List.of(1, 2), seen);
        assertThrows(IllegalStateException.class, () -> app.change("출석", () -> { throw new IllegalStateException(); }));
        assertEquals(2, log.all("save_timed").size());
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 저장은 되었으나 바뀐 것이 없으면 changed도 failed도 부르지 않는다. */
    @Test
    void changedOnlyWhenSomethingChanged() {
        app.make("출석", () -> null, v -> order.add("기록"), () -> order.add("실패 기록"));
        assertEquals(List.of("저장", "알림 0"), order);
        order.clear();
        assertEquals(10, app.make("출석", () -> 10, v -> order.add("기록 " + v)).value());
        assertEquals(List.of("저장", "기록 10", "알림 0"), order);
        order.clear();
        failing = true;
        assertTrue(app.make("출석", () -> 10, v -> order.add("기록 " + v), () -> order.add("실패 기록")).failed());
        assertEquals(List.of("저장", "실패 기록", "알림 0", "창 [save_failed]"), order);
    }

    /** T-USE-2: 기록이 던져도 저장과 값과 알림이 그대로다. */
    @Test
    void brokenRecordsDoNotStopTheSave() {
        BrokenUsageLog broken = new BrokenUsageLog();
        data.useUsage(new Usage(Clock.systemDefaultZone(), broken));
        Runnable record = () -> {
            data.usage().record(() -> Event.of("attended"));
            throw new IllegalStateException("기록의 오류");
        };
        assertTrue(app.change("출석", () -> data.setPoints(50), record, record));
        assertEquals(List.of("저장", "알림 50"), order);
        failing = true;
        order.clear();
        assertFalse(app.change("출석", () -> data.setPoints(60), record, record));
        assertEquals(List.of("저장", "알림 50", "창 []"), order);
        assertTrue(broken.tried >= 2);
    }

    /** 다른 실행의 값을 읽은 때도 저장의 잠금 안이라 거기서 부른 기록을 버린다. 되돌린 저장도 같다. */
    @Test
    void recordsWhileReadingInsideTheSaveAreDropped() {
        MemoryUsageLog kept = new MemoryUsageLog();
        data.useUsage(new Usage(Clock.systemDefaultZone(), kept));
        app.setRead(() -> data.usage().record(() -> Event.of("attended")));
        assertTrue(change(() -> data.setPoints(50)));
        failing = true;
        assertFalse(change(() -> data.setPoints(60)));
        data.usage().record(() -> Event.of("window_shown"));
        assertEquals(List.of("app_error", "save_failed", "window_shown"), kept.names());
    }

    /** 저장의 잠금을 쥔 변경 안에서 부른 기록은 버리고 오류로 알린다. 저장은 그대로다. */
    @Test
    void recordsInsideTheEditAreDropped() {
        MemoryUsageLog kept = new MemoryUsageLog();
        data.useUsage(new Usage(Clock.systemDefaultZone(), kept));
        assertTrue(change(() -> {
            data.usage().record(() -> Event.of("attended"));
            data.setPoints(50);
        }));
        data.usage().record(() -> Event.of("attended"));
        assertEquals(List.of("app_error", "attended"), kept.names());
        assertEquals(List.of("저장", "기록 50", "알림 50"), order);
    }
}
