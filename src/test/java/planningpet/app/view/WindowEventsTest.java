package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.usage.MemoryUsageLog;

/** 앱 창의 사용 기록(docs/data/events-f.md). */
@ExtendWith(ThemeOn.class)
class WindowEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final AppWindow window = new AppWindow(data, app);

    @BeforeEach
    void screens() {
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            window.addScreen(name, "", new JPanel());
        }
    }

    /** 메뉴 한 번에 하나이고, 같은 화면을 다시 누르면 앞 화면과 같다. 앱이 옮긴 show는 없다. */
    @Test
    void menu() {
        menu("일정관리").doClick(0);
        menu("일정관리").doClick(0);
        window.show("통계");
        menu("설정").doClick(0);
        assertEquals(List.of(viewed("schedule", "home", "menu"), viewed("schedule", "schedule", "menu"), viewed("settings", "stats", "menu")),
                log.all("screen_viewed"));
        assertEquals(List.of("screen_viewed", "screen_viewed", "screen_viewed"), log.names());
    }

    /** 창이 처음 뜬 때 하나이고 앞 화면이 없다. 빠른 추가 칸에 글이 남았는지를 함께 적는다. */
    @Test
    void initial() {
        boolean[] typed = new boolean[1];
        app.setQuickTyped(() -> typed[0]);
        window.root().addNotify(); // 창 없이 보이는 부품으로 만든다.
        window.root().removeNotify();
        window.root().addNotify();
        typed[0] = true;
        menu("통계").doClick(0);
        assertEquals(List.of(Map.of("screen", "home", "via", "initial", "quick_text_left", false),
                Map.of("screen", "stats", "prev_screen", "home", "via", "menu", "quick_text_left", true)), log.all("screen_viewed"));
    }

    /** 키마다 하나이고 누르기 앞의 화면을 적는다. K와 숫자 키는 화면 기록도 있다. */
    @Test
    void shortcuts() {
        press("nav-3");
        press("new-task");
        press("quick-add");
        assertEquals(List.of(used("nav_3", "home"), used("n", "room"), used("k", "room")), log.all("shortcut_used"));
        assertEquals(List.of(viewed("room", "home", "shortcut"), viewed("home", "room", "shortcut")), log.all("screen_viewed"));
        assertEquals(List.of("shortcut_used", "screen_viewed", "shortcut_used", "shortcut_used", "screen_viewed"), log.names());
    }

    /** 처음 자리와 그대로인 크기는 없고 바뀐 크기만이다. */
    @Test
    void resized() {
        for (int width : List.of(1120, 1120, 1300)) {
            window.root().setSize(width, 700);
            window.resized();
        }
        assertEquals(List.of(Map.of("width", 1300L, "height", 700L)), log.all("window_resized"));
    }

    /** 출석을 누른 화면(docs/data/events-e.md). */
    @Test
    void attended() {
        window.show("설정");
        window.attend.doClick(0);
        assertEquals("settings", log.only("attended").get("screen"));
    }

    private JToggleButton menu(String name) {
        List<JToggleButton> found = new ArrayList<>();
        find(window.root(), name, found);
        return found.get(0);
    }

    private static void find(JComponent in, String name, List<JToggleButton> found) {
        for (var c : in.getComponents()) {
            if (c instanceof JToggleButton b && name.equals(b.getText())) {
                found.add(b);
            } else if (c instanceof JComponent j) {
                find(j, name, found);
            }
        }
    }

    private void press(String key) {
        window.root().getActionMap().get(key).actionPerformed(null);
    }

    private static Map<String, Object> viewed(String screen, String before, String via) {
        return Map.of("screen", screen, "prev_screen", before, "via", via);
    }

    private static Map<String, Object> used(String key, String screen) {
        return Map.of("key", key, "screen", screen);
    }
}
