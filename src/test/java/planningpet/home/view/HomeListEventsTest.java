package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.task;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.home.model.HomeEvents;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.usage.MemoryUsageLog;

/** 홈 목록 거르기의 사용 기록(docs/data/events-d.md). */
@ExtendWith(ThemeOn.class)
class HomeListEventsTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);
    private final AppData data = Apps.data("2026-11-18T10:00", task("보고서", TODAY).at("10:00").task(), task("토익", TODAY).task(),
            task("빨래", TODAY).done(TODAY).task());
    private final AppController app = new AppController(data, new MemoryStore(), e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final MainScreen home = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));

    /** 바뀐 뒤의 줄 수다. 접은 "끝낸 일"은 세지 않고 다시 누름은 없다. */
    @Test
    void filterChanged() {
        home.refresh();
        button("전체").doClick(0);
        button("미완료").doClick(0);
        button("마감 임박").doClick(0);
        button("전체").doClick(0);
        home.rows.doneHead.doClick(0);
        home.refresh();
        button("미완료").doClick(0);
        button("전체").doClick(0);
        assertEquals(List.of(filter("undone", 2), filter("due_soon", 0), filter("all", 3), filter("undone", 2), filter("all", 2)),
                log.all("list_filter_changed"));
    }

    /** 마감 임박에 들지 않는 일을 빠른 추가해 앱이 전체로 돌린 것도 하나다(D-144). */
    @Test
    void filterTurnedByApp() {
        home.onQuickAdd = d -> new TaskController(data, app).add(d, o -> true).done();
        data.onChange(home::refresh);
        button("마감 임박").doClick(0);
        home.quick.setText("새 일");
        home.quick.postActionEvent();
        assertEquals(List.of(filter("due_soon", 0), Map.of("filter", "all", "via", "auto", "visible_rows", 4L)),
                log.all("list_filter_changed"));
    }

    /** 끝낸 일의 기록이 들 지금의 거르기다. */
    @Test
    void filterOfRows() {
        button("미완료").doClick(0);
        assertEquals(HomeEvents.Filter.UNDONE, home.rows.filter.get());
    }

    private static Map<String, Object> filter(String name, long rows) {
        return Map.of("filter", name, "via", "click", "visible_rows", rows);
    }

    private AbstractButton button(String start) {
        List<AbstractButton> found = new ArrayList<>();
        find(home, b -> b.getText() != null && b.getText().startsWith(start), found);
        return found.get(0);
    }

    private static void find(JComponent in, Predicate<AbstractButton> test, List<AbstractButton> found) {
        for (var c : in.getComponents()) {
            if (c instanceof AbstractButton b && test.test(b)) {
                found.add(b);
            }
            if (c instanceof JComponent j) {
                find(j, test, found);
            }
        }
    }
}
