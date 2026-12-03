package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.usage.MemoryUsageLog;

/** 저장과 기록의 차례(D-161, 06 37번). */
class AppControllerUsageTest {
    private final AppData data = new AppData(Clock.systemDefaultZone());
    /** 일어난 차례. */
    private final List<String> order = new ArrayList<>();
    private boolean failing;
    private final DataStore store = new DataStore() {
        public LoadResult load() { return LoadResult.firstRun(); }
        public void save(AppData d) throws IOException {
            order.add("저장");
            if (failing) {
                throw new IOException("디스크가 찼다");
            }
        }
    };
    private final AppController app = new AppController(data, store, e -> order.add("창"));

    AppControllerUsageTest() {
        MemoryUsageLog.on(data, Clock.systemDefaultZone()); // 기록이 없으면 기록하는 자리도 부르지 않는다.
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
        assertEquals(List.of("저장", "실패 기록 0", "알림 0", "창"), order);
    }

    @Test
    void neitherWhenTheEditThrows() {
        assertThrows(IllegalStateException.class, () -> change(() -> {
            throw new IllegalStateException();
        }));
        assertEquals(List.of("알림 0"), order);
    }
}
