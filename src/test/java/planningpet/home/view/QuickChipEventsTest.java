package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractButton;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.reward.controller.RewardController;
import planningpet.usage.MemoryUsageLog;

/** 빠른 추가 칩의 사용 기록(docs/data/events-c.md). */
@ExtendWith(ThemeOn.class)
class QuickChipEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final MainScreen home = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));

    /** 바뀐 때만이다. 처음 고른 30분과 이미 고른 칩을 다시 누르면 없다. */
    @Test
    void chipPicked() {
        for (String chip : List.of("30분", "15분", "15분", "60분")) {
            button(home, chip).doClick(0);
        }
        assertEquals(List.of(Map.of("minutes", 15L), Map.of("minutes", 60L)), log.all("quick_chip_picked"));
        assertEquals(2, log.names().size());
    }

    /** 창을 숨긴 기록에 칸의 글이 남았는지를 준다. 빈칸만 있으면 거짓이다(#791). */
    @Test
    void textLeft() {
        for (String text : List.of("", "  ", "빵 사기")) {
            home.type(text);
            app.onClose(true);
        }
        assertEquals(List.of(false, false, true), log.all("window_hidden").stream().map(p -> p.get("quick_text_left")).toList());
    }

    private static AbstractButton button(Container in, String text) {
        for (Component c : in.getComponents()) {
            AbstractButton b = c instanceof AbstractButton a && text.equals(a.getText()) ? a : c instanceof Container k ? button(k, text) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }
}
