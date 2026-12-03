package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.TaskDiff;
import planningpet.usage.MemoryUsageLog;

/** 빠른 추가 칸에 쓰던 글이 끝난 것의 사용 기록(docs/data/events-c.md). */
@ExtendWith(ThemeOn.class)
class QuickComposeTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final MainScreen home = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));

    /** 지금 사건 뒤에 보는 것까지 돈다. */
    private void type(String text) throws Exception {
        SwingUtilities.invokeAndWait(() -> home.type(text));
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static Map<String, Object> ended(String outcome, long len) {
        return Map.of("outcome", outcome, "text_len", len);
    }

    private List<Map<String, Object>> got() {
        return log.without("seconds", "quick_compose_ended");
    }

    /** 저장하지 못하면 쓰는 중이다. 저장하면 하나이고 칸을 비우는 것은 지운 것이 아니다. */
    @Test
    void submitted() throws Exception {
        type("빵 사기");
        home.onQuickAdd = d -> new TaskSave(TaskSave.How.NOT_SAVED, TaskDiff.NONE, null);
        SwingUtilities.invokeAndWait(() -> home.quickButton.doClick(0));
        assertEquals(List.of(), got());
        home.onQuickAdd = d -> new TaskSave(TaskSave.How.SAVED, TaskDiff.NONE, null);
        SwingUtilities.invokeAndWait(() -> home.quickButton.doClick(0));
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of(ended("submitted", 4)), got());
    }

    /** 지우면 가장 길었을 때의 글자 수다. 빈칸만 친 것은 쓴 것이 아니다. 같은 사건에서 뺐다가 다시 넣은 것은 지운 것이 아니다. */
    @Test
    void cleared() throws Exception {
        type(" ");
        type("");
        SwingUtilities.invokeAndWait(() -> {
            home.type("ㅎ");
            home.type("");
            home.type("하");
        });
        type("하루🍞");
        type("하");
        assertEquals(List.of(), got());
        type("");
        assertEquals(List.of(ended("cleared", 3)), got());
    }

    /** 다른 화면으로 가거나 창을 숨기거나 끝내면 하나이고, 다시 고치기 전에는 없다. */
    @Test
    void left() throws Exception {
        JPanel window = new JPanel();
        window.add(home);
        window.addNotify(); // 창 없이 보이는 부품으로 만든다.
        type("빵 사기");
        home.setVisible(false);
        home.setVisible(true);
        window.setVisible(false);
        window.setVisible(true);
        home.quitting();
        assertEquals(List.of(ended("left_screen", 4)), got());
        type("빵");
        window.setVisible(false);
        window.setVisible(true);
        type("빵빵");
        home.quitting();
        assertEquals(List.of(ended("left_screen", 4), ended("hidden", 1), ended("closed", 2)), got());
        window.removeNotify();
    }

    /** 처음부터 시작해 버리는 창의 글은 다음 창이 잇는다(D-153). */
    @Test
    void startedOver() throws Exception {
        JPanel window = new JPanel();
        window.add(home);
        window.addNotify();
        type("빵 사기");
        app.setEnded(latest -> { });
        app.startedOver();
        window.setVisible(false);
        assertEquals(List.of(), got());
    }
}
