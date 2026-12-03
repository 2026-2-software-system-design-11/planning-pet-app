package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.swing.JCheckBox;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Press;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;

/** 일정 목록과 시간표의 사용 기록(docs/data/events-d.md). */
@ExtendWith(ThemeOn.class)
class ListEventsTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 18);
    private final AppData data = Apps.data("2026-11-18T10:00", Tasks.task("가", DAY).task(), Tasks.task("나", DAY).seq(2).task(),
            Tasks.task("다", DAY).seq(3).task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-18T10:00"));

    /** 메뉴가 뜬 때마다 하나다. 만들기만 하거나 고르거나 닫힌 것은 남기지 않는다. */
    @Test
    void menuOpened() {
        Task done = Tasks.task("수업", DAY).kind(Kind.FIXED).at("09:00").done(DAY).task();
        JPopupMenu menu = TaskMenu.of(data, ListPlace.TIMETABLE, (t, by) -> { }, t -> { }, done);
        assertEquals(List.of(), log.names());
        PopupMenuEvent e = new PopupMenuEvent(menu);
        menu.getPopupMenuListeners()[0].popupMenuWillBecomeVisible(e);
        menu.getPopupMenuListeners()[0].popupMenuWillBecomeInvisible(e);
        menu.getPopupMenuListeners()[0].popupMenuCanceled(e);
        assertEquals(Map.of("place", "timetable", "kind", "fixed", "is_done", true), log.only("task_menu_opened"));
    }

    /** 한 번에 내려간 줄의 수다. 다른 앱에서 끝낸 줄을 가르고, 체크를 풀어 내려갈 줄이 없으면 남기지 않는다. */
    @Test
    void settled() {
        TaskRows rows = rows();
        check(rows, "가");
        check(rows, "가");
        rows.settle();
        assertEquals(List.of(), log.all("done_row_settled"));
        check(rows, "가");
        check(rows, "나");
        rows.resort.run();
        data.getBook().find("다").finish(DAY, 10, 10, null);
        Press.use(null, c -> true);
        try {
            rows.read();
        } finally {
            Press.use(null);
        }
        rows.settle();
        rows.settle();
        assertEquals(Map.of("row_count", 3L, "other_app_count", 1L), log.only("done_row_settled"));
    }

    /** 접고 편 것과 그때 묶음의 줄 수. 접으면 보이는 줄의 수가 준다. */
    @Test
    void folded() {
        TaskRows rows = rows();
        data.getBook().find("가").finish(DAY, 10, 10, null);
        data.getBook().find("나").finish(DAY, 10, 10, null);
        rows.resort.run();
        assertEquals(3, rows.visible());
        rows.doneHead.doClick(0);
        assertEquals(1, rows.visible());
        rows.doneHead.doClick(0);
        assertEquals(List.of(Map.of("folded", true, "done_count", 2L), Map.of("folded", false, "done_count", 2L)), log.all("done_group_folded"));
        assertEquals(3, rows.visible());
    }

    private TaskRows rows() {
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        TaskRows rows = new TaskRows(data, reward, (t, by) -> { }, t -> { }, (t, day, at, by) -> { });
        rows.resort = () -> rows.showPlan(data.getBook().dayPlan(DAY));
        rows.resort.run();
        return rows;
    }

    private void check(TaskRows rows, String id) {
        rows.resort.run();
        JCheckBox box = find(rows, data.getBook().find(id));
        box.doClick(0);
    }

    private static JCheckBox find(Container c, Task t) {
        for (Component x : c.getComponents()) {
            if (x instanceof JCheckBox b && b.getClientProperty(Task.class) == t) {
                return b;
            }
            JCheckBox in = x instanceof Container k ? find(k, t) : null;
            if (in != null) {
                return in;
            }
        }
        return null;
    }
}
