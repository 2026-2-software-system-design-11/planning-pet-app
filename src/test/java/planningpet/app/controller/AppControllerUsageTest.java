package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.usage.Recorded;

/** 앱 controller가 남기는 사용 로그(docs/research/usage-log.md 2-1 앱 끝내기, 2-4 저장된 행동). */
class AppControllerUsageTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final Recorded usage = new Recorded();
    private final AppController app = new AppController(data, store, errors::add, usage.log);

    /** 저장하면 바꾸기 전 포인트와 바뀐 뒤 포인트, 저장 참을 남긴다. 실패해 되돌렸으면 저장 거짓이고 포인트는 되돌린 값이다. */
    @Test
    void savedActionKeepsPointsAndResult() {
        app.change("출석", () -> data.setPoints(data.getPoints() + 20));
        store.failing = true;
        app.change("아이템 사기", () -> data.setPoints(data.getPoints() - 20));
        assertEquals(List.of("저장된 행동/출석 {\"전 포인트\": 0} 20 true", "저장된 행동/아이템 사기 {\"전 포인트\": 20} 20 false"),
                usage.events(true));
        assertEquals(1, errors.size());
    }

    /** 트레이 끝내기, Cmd+Q, 트레이 없이 창 닫기가 모두 지나는 quit가 앱 끝내기를 남긴다. */
    @Test
    void quitIsLogged() {
        app.quit();
        assertEquals(List.of("앱 창/앱 끝내기 {}"), usage.events());
    }

    /** 사용 로그를 넘기지 않은 controller는 아무것도 남기지 않는다. */
    @Test
    void defaultIsOff() {
        assertEquals(planningpet.usage.controller.UsageLog.OFF, new AppController(data, store, errors::add).usage());
    }
}
