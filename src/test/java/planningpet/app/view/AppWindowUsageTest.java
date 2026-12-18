package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.awt.Component;
import java.awt.Container;
import javax.swing.AbstractButton;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.usage.Recorded;

/** 앱 창이 남기는 사용 로그(docs/research/usage-log.md 2-1 앱 창 숨김, 2-2 화면 이동). */
class AppWindowUsageTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final Recorded usage = new Recorded();
    private final AppController app = new AppController(data, new MemoryStore(), e -> { }, usage.log);

    private AppWindow window() {
        AppWindow w = new AppWindow(data, app);
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            w.addScreen(name, "", new JPanel());
        }
        return w;
    }

    private static AbstractButton button(Component c, String text) {
        if (c instanceof AbstractButton b && text.equals(b.getText())) {
            return b;
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                AbstractButton found = button(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** 이동 전 화면, 이동한 화면, 이동 방법을 남긴다. 보이는 화면을 다시 눌러도 남기지 않는다. */
    @Test
    void screenMovesWithMethod() {
        AppWindow w = window();
        button(w.root(), "나의 방").doClick();
        button(w.root(), "나의 방").doClick();
        w.root().getActionMap().get("nav-1").actionPerformed(null);
        w.root().getActionMap().get("quick-add").actionPerformed(null);
        w.show("통계", "알림 누름");
        assertEquals(List.of(
                "화면 이동/화면 이동 {\"전\": \"홈\", \"후\": \"나의 방\", \"방법\": \"사이드바\"}",
                "화면 이동/화면 이동 {\"전\": \"나의 방\", \"후\": \"홈\", \"방법\": \"Cmd/Ctrl+숫자\"}",
                "화면 이동/화면 이동 {\"전\": \"홈\", \"후\": \"통계\", \"방법\": \"알림 누름\"}"), usage.events());
    }

    /** 창 닫기로 트레이에 숨기면 앱 창 숨김이다. 트레이가 없어 끝내면 앱 끝내기다. */
    @Test
    void closeHidesOrQuits() {
        AppWindow w = window();
        usage.lines.clear();
        w.close(true, () -> { }, () -> { });
        w.close(false, () -> { }, () -> { });
        List<String> names = usage.events().stream().filter(e -> e.startsWith("앱 창/")).toList();
        assertEquals(List.of("앱 창/앱 창 숨김 {}", "앱 창/앱 끝내기 {}"), names);
    }
}
