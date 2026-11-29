package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.util.ArrayList;
import java.util.List;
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

    @Test
    void eQuick2Draft() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of(new TaskDraft(Kind.TASK, "새 일", Category.OTHER, d(14), null, null, 30, "", null, null, false, null,
                d(14), false)), sent);
    }
}
