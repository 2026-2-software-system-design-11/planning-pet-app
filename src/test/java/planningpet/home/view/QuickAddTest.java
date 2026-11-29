package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 홈 빠른 추가 줄의 Enter와 "추가". 번호는 docs/porting/quick-add.md C4a 2절. */
@ExtendWith(ThemeOn.class)
class QuickAddTest {
    private final List<TaskDraft> sent = new ArrayList<>();
    private final MemoryStore store = new MemoryStore();
    private AppData data;
    private int heard;

    /** 오늘 11-14 15:23, 보고서 10:00 60분과 시각 없는 토익 공부가 있는 홈. 빠른 추가는 받은 초안을 적고 TaskController.add로 넣는다. */
    private MainScreen screen() {
        data = Apps.data("2026-11-14T15:23", task("보고서", d(14)).at("10:00").minutes(60).task(),
                task("토익 공부", d(14)).seq(2).task());
        data.setNextSeq(3);
        AppController app = new AppController(data, store, e -> { });
        MainScreen m = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));
        TaskController tasks = new TaskController(data, app);
        m.onQuickAdd = d -> {
            sent.add(d);
            return tasks.add(d, o -> true);
        };
        data.onChange(m::refresh);
        data.onChange(() -> heard++);
        m.refresh();
        return m;
    }

    /** 일정의 제목을 넣은 차례로. */
    private List<String> titles() {
        return data.getBook().getTasks().stream().map(Task::getTitle).toList();
    }

    /** 목록의 묶음 글과 줄의 제목. */
    private static String rows(MainScreen m) {
        List<String> out = new ArrayList<>();
        for (Component c : m.rows.getComponents()) {
            if (c instanceof JLabel l) {
                out.add(l.getText());
            } else if (c instanceof AbstractButton b) {
                out.add(b.getText());
            } else {
                JComponent check = (JComponent) ((JPanel) ((JPanel) c).getComponent(0)).getComponent(0);
                out.add(((Task) check.getClientProperty(Task.class)).getTitle());
            }
        }
        return String.join(" / ", out);
    }

    @Test
    void T_VAL_1_quickStrips() {
        MainScreen m = screen();
        m.quick.setText("  과제  ");
        m.quick.postActionEvent();
        Task made = data.getBook().getTasks().get(2);
        assertEquals(List.of("과제", d(14), 30, false, ""), List.of(made.getTitle(), made.getDate(), made.getDurationMinutes(),
                made.timed(), m.quick.getText()));
    }

    @Test
    void T_DEF_1_quickSelectedDay() {
        MainScreen m = screen();
        m.showDay(d(20));
        m.quick.setText("과제");
        m.quick.postActionEvent();
        assertEquals(d(20), data.getBook().getTasks().get(2).getDate());
    }

    @Test
    void eQuick1Blank() {
        MainScreen m = screen();
        m.quick.postActionEvent();
        m.quick.setText("   ");
        m.quick.postActionEvent();
        assertEquals(List.of("", "   "), sent.stream().map(TaskDraft::title).toList());
        assertEquals(List.of("   ", 2, 0, 0, false), List.of(m.quick.getText(), titles().size(), store.saves, heard,
                m.quickButton.isEnabled()));
    }

    @Test
    void eQuick2Draft() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of(new TaskDraft(Kind.TASK, "새 일", Category.OTHER, d(14), null, null, 30, "", null, null, false, null,
                d(14), false)), sent);
    }

    @Test
    void eQuick3ButtonIsEnter() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quickButton.doClick();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of(2, sent.get(0)), List.of(sent.size(), sent.get(1)));
        assertEquals(List.of("보고서", "토익 공부", "새 일", "새 일"), titles());
    }

    @Test
    void eQuick4AfterAdd() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of("", false, 1, 1, "보고서 / 시각 없는 할 일 / 토익 공부 / 새 일"),
                List.of(m.quick.getText(), m.quickButton.isEnabled(), store.saves, heard, rows(m)));
    }

    @Test
    void eQuick5Refused() {
        MainScreen m = screen();
        m.onQuickAdd = d -> false;
        m.quick.setText("새 일");
        m.quickButton.doClick();
        assertEquals(List.of("새 일", true, "보고서 / 시각 없는 할 일 / 토익 공부"), List.of(m.quick.getText(),
                m.quickButton.isEnabled(), rows(m)));
    }
}
