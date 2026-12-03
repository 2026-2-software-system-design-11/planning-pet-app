package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.usage.MemoryUsageLog;

/** 상점 칸의 사용 기록(docs/data/events-e.md). */
@ExtendWith(ThemeOn.class)
class ShopEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private ShopPanel shop;
    private MemoryUsageLog log;

    @BeforeEach
    void make() {
        data.setPoints(50);
        shop = new ShopPanel(data, new ShopController(data, new AppController(data, new MemoryStore(), e -> { })));
        log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    }

    /** 멈춤 타이머가 울린 것으로 한다. */
    private void pause() {
        assertTrue(shop.searching.isRunning());
        shop.searching.stop();
        shop.searching.getActionListeners()[0].actionPerformed(null);
    }

    /** 바뀌면 하나이고 같은 것을 다시 누르면 없다. 화살표는 값이 없다. 앱이 다시 그리면 없다. */
    @Test
    void viewChanged() {
        shop.shopMode.doClick(0);
        shop.tabs[0].doClick(0);
        shop.next.doClick(0);
        shop.prev.doClick(0);
        shop.tabs[3].doClick(0);
        shop.tabs[3].doClick(0);
        shop.ownedMode.doClick(0);
        shop.ownedMode.doClick(0);
        shop.refresh();
        assertEquals(List.of(Map.of("action", "next", "cards", 6L), Map.of("action", "prev", "cards", 6L),
                Map.of("action", "category", "value", "toy", "cards", 2L),
                Map.of("action", "mode", "value", "owned", "cards", 0L)), log.all("shop_view_changed"));
    }

    /** 칠 때마다가 아니라 멈춘 뒤 하나다. 글은 없고 글자 수만 있다. 지운 칸은 남기지 않는다. */
    @Test
    void searched() {
        shop.search.setText("털");
        shop.search.setText("털실");
        assertEquals(List.of(), log.names());
        pause();
        shop.search.setText("  ");
        pause();
        assertEquals(List.of(Map.of("len", 2L, "result_count", 1L, "mode", "shop")), log.all("shop_searched"));
    }
}
