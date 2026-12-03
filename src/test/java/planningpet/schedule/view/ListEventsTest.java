package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Press;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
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
        JPopupMenu menu = TaskMenu.of(data, ListPlace.TIMETABLE, (t, by) -> { }, (t, by) -> { }, done);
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
        assertEquals(List.of(Map.of("list", "home", "folded", true, "done_count", 2L), Map.of("list", "home", "folded", false, "done_count", 2L)),
                log.all("done_group_folded"));
        assertEquals(3, rows.visible());
    }

    /** 창을 연 길과 자리를 넘긴다. 줄을 눌러 시각 단추가 눌린 것과 단추를 누른 것을 가른다. */
    @Test
    void openedBy() {
        List<By> heard = new ArrayList<>();
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        TaskRows rows = new TaskRows(data, reward, (t, by) -> heard.add(by), (t, by) -> { }, (t, day, at, by) -> heard.add(by));
        Task t = data.getBook().find("가");
        JPanel home = rows.row(t, "", null, DAY);
        JPanel week = rows.row(t, null, DAY, DAY);
        for (JPanel row : List.of(home, week)) {
            for (Component c : List.of(row, find(row, CircleButton.class), find(row, TimePill.class), row)) {
                data.setListClickTime(heard.size() % 4 == 3);
                if (c instanceof AbstractButton b) {
                    b.doClick(0);
                } else {
                    c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, data.isListClickTime() ? 1 : 2, false, MouseEvent.BUTTON1));
                }
            }
        }
        assertEquals(List.of(new By(From.DOUBLE_CLICK, ListPlace.HOME), new By(From.PENCIL, ListPlace.HOME),
                new By(From.HOME_PILL, ListPlace.HOME), new By(From.ROW_CLICK, ListPlace.HOME),
                new By(From.DOUBLE_CLICK, ListPlace.SCHEDULE_LIST), new By(From.PENCIL, ListPlace.SCHEDULE_LIST),
                new By(From.SCHEDULE_CLOCK, ListPlace.SCHEDULE_LIST), new By(From.ROW_CLICK, ListPlace.SCHEDULE_LIST)), heard);
    }

    private TaskRows rows() {
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        TaskRows rows = new TaskRows(data, reward, (t, by) -> { }, (t, by) -> { }, (t, day, at, by) -> { });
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

    private static <T extends Component> T find(Container c, Class<T> type) {
        for (Component x : c.getComponents()) {
            T in = type.isInstance(x) ? type.cast(x) : x instanceof Container k ? find(k, type) : null;
            if (in != null) {
                return in;
            }
        }
        return null;
    }
}
