package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.IllegalComponentStateException;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;

/** 설정 "목록 누르기"를 켠 목록 줄의 한 번 누르기. 번호는 docs/porting/list-click.md C3a 2절. */
class ListClickTest {
    private final Task homework = task("과제", d(18)).task();
    private final Task laundry = task("빨래", d(18)).done(d(17)).task();
    /** 수정, 삭제, 시각 함수가 받은 것과 시각 함수가 받은 단추. */
    private final List<String> heard = new ArrayList<>();
    private final List<Component> anchors = new ArrayList<>();

    /** now의 앱 데이터에 tasks를 두고 "목록 누르기"를 켠 목록. */
    private TaskRows rows(String now, Task... tasks) {
        AppData data = Apps.data(now, tasks);
        data.setListClickTime(true);
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        return new TaskRows(data, reward, (t, by) -> heard.add("수정 " + t.getTitle()), (t, by) -> heard.add("삭제 " + t.getTitle()),
                (t, day, at, by) -> {
                    heard.add("시각 " + t.getTitle() + " " + day);
                    anchors.add(at);
                });
    }

    /** week면 일정관리 줄(줄 앞 날짜 day), 아니면 홈 줄이다. 목록의 날은 day다. 앱처럼 Theme.clear 뒤 폭 200으로 배치한다. */
    private static JPanel row(TaskRows r, Task t, LocalDate day, boolean week) {
        JPanel p = r.row(t, week ? null : "", week ? day : null, day);
        Theme.clear(p);
        Snap.layOut(p, 200, p.getPreferredSize().height);
        return p;
    }

    /** 줄의 시각 단추. 일정관리 줄은 둘째 줄 단추 칸의 처음, 홈 줄은 오른쪽 칸의 처음이다. */
    private static TimePill pill(JPanel p, boolean week) {
        JPanel east = (JPanel) p.getComponent(week ? 3 : 2);
        JPanel cell = week ? (JPanel) east.getComponent(east.getComponentCount() - 1) : east;
        return (TimePill) cell.getComponent(0);
    }

    /** 부품에 그 단추와 누름 수의 MOUSE_CLICKED를 보낸다. 팝업 깃발은 서지 않는다. */
    private static void click(Component c, int button, int count) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, count, false, button));
    }

    @Test
    void tEdit16OnceOpensSecondDoesNothing() {
        TaskRows r = rows("2026-11-17T10:00", homework, laundry);
        List<Component> pills = new ArrayList<>();
        for (boolean week : new boolean[] {true, false}) {
            JPanel p = row(r, homework, d(18), week);
            click(p.getComponent(1), MouseEvent.BUTTON1, 1);
            click(p.getComponent(1), MouseEvent.BUTTON1, 2);
            pills.add(pill(p, week));
        }
        assertEquals(List.of("시각 과제 2026-11-18", "시각 과제 2026-11-18"), heard);
        assertEquals(pills, anchors);
    }

    @Test
    void tEdit42PastDueRowDoesNothing() {
        Task q = task("Q", d(10)).period(d(10), d(16)).task();
        Input.mouse(row(rows("2026-11-18T10:00", q), q, d(16), true), MouseEvent.MOUSE_CLICKED);
        assertEquals(List.of(), heard);
    }

    @Test
    void eLclick1RightButtonMenuStays() {
        JPanel p = row(rows("2026-11-17T10:00", homework), homework, d(18), true);
        for (Component c : List.of(p, p.getComponent(1))) {
            MouseEvent menu = new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 5, 1, true, MouseEvent.BUTTON3);
            assertThrows(IllegalComponentStateException.class, () -> c.dispatchEvent(menu));
        }
        assertEquals(List.of(), heard);
    }

    @Test
    void eLclick2LockedRowsDoNothing() {
        Task period = task("지원서", d(16)).minutes(60).period(d(16), d(22)).task();
        TaskRows r = rows("2026-11-17T10:00", laundry, period);
        Input.mouse(row(r, laundry, d(18), true), MouseEvent.MOUSE_CLICKED);
        Input.mouse(row(r, laundry, d(18), false), MouseEvent.MOUSE_CLICKED);
        Input.mouse(row(r, period, d(16), false), MouseEvent.MOUSE_CLICKED);
        assertEquals(List.of(), heard);
    }

    @Test
    void eLclick3OnlyLeftSingleClick() {
        JPanel p = row(rows("2026-11-17T10:00", homework), homework, d(18), false);
        click(p, MouseEvent.BUTTON2, 1);
        click(p, MouseEvent.BUTTON3, 1);
        click(p, MouseEvent.BUTTON1, 0);
        click(p, MouseEvent.BUTTON1, 3);
        Input.mouse(p, MouseEvent.MOUSE_PRESSED);
        Input.mouse(p, MouseEvent.MOUSE_RELEASED);
        assertEquals(List.of(), heard);
        Input.mouse(p, MouseEvent.MOUSE_CLICKED);
        assertEquals(List.of("시각 과제 2026-11-18"), heard);
    }
}
