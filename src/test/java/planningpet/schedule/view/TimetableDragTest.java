package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;
import static planningpet.schedule.view.TimetablePanelTest.over;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JViewport;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;

/** 끄는 동안의 시간표. 번호는 docs/porting/drag.md C2d 2절. 보이는 주는 11-16부터, 시간표는 752 x 1232라 날 칸 폭은 100이다. */
class TimetableDragTest {
    private static final int H = TimetablePanel.HOUR * TimetablePanel.HOURS;
    /** 기간 할 일 P, 11-16~11-20, 30분, 시각 없음(T-EDIT-23). */
    private final Task p = task("P", d(16)).period(d(16), d(20)).task();

    /** 앱 시각 now와 일정 tasks로 11-16 주의 시간표를 만들어 752 x 1232로 둔다. */
    private static TimetablePanel panel(String now, Task... tasks) {
        AppData data = Apps.data(now, tasks);
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        TimetablePanel panel = new TimetablePanel(data, reward, (t, by) -> { }, (t, by) -> { });
        panel.monday = d(16);
        panel.setSize(752, H);
        return panel;
    }

    /** 11-16부터 day-16번째 날 칸의 가운데, 14:08 자리. */
    private static Point at1408(int day) {
        return new Point(52 + (day - 16) * 100 + 50, 622);
    }

    @Test
    void tEdit23DimmedAndText() {
        TimetablePanel panel = panel("2026-11-17T10:00", p);
        panel.drag(p);
        assertEquals(List.of(d(16), d(21), d(22)), panel.dimmed());
        assertNull(panel.dragText());
        List<String> seen = new ArrayList<>();
        for (int day : new int[] {19, 16, 21}) {
            seen.add(panel.dragTo(at1408(day)) + " " + panel.dragText());
        }
        assertEquals(List.of("false 14:00~14:30", "true 지난 날", "true 11/17~11/20만 돼요"), seen);
        panel.drag(null);
        assertEquals(List.of(), panel.dimmed());
        assertNull(panel.dragText());
    }

    /** 다음 줄을 끌기 시작하면 놓은 자리 옆 글 상자가 바로 닫힌다. 끌기를 끝낼 때는 닫지 않는다. */
    @Test
    void eTdrag6DragStartClosesNote() {
        TimetablePanel panel = panel("2026-11-17T10:00", p);
        panel.note.open("지난 날에는 놓을 수 없어요", null, 300, 500, 250, null);
        panel.drag(null);
        assertTrue(panel.note.isVisible() && panel.note.timer.isRunning());
        panel.drag(p);
        assertFalse(panel.note.isVisible() || panel.note.timer.isRunning());
    }

    /** 놓지 못한 까닭 글은 손을 놓은 자리에서 오른쪽 아래로 12 옆에 3초 보인다. 물음에서 취소하면 상자가 없다. */
    @Test
    void eTdrag5WhyBesideHand() {
        Task t = task("과제", d(17)).task();
        TimetablePanel panel = panel("2026-11-17T10:00", t);
        panel.dropped(null, null, t, new Point(150, 600));
        assertFalse(panel.note.isVisible());
        panel.dropped("지난 날에는 놓을 수 없어요", null, t, new Point(150, 600));
        assertEquals(List.of(new Point(162, 612), false, 3000), List.of(panel.note.getLocation(),
                panel.note.undo.isVisible(), panel.note.timer.getInitialDelay()));
    }

    @Test
    void eTdrag1SpotEdges() {
        TimetablePanel panel = panel("2026-11-17T10:00");
        List<String> spots = new ArrayList<>();
        for (Point at : List.of(new Point(51, 10), new Point(52, 0), new Point(751, 1231), new Point(752, 10),
                new Point(100, -1), new Point(100, 1232))) {
            spots.add(String.valueOf(panel.spotAt(at)));
        }
        assertEquals(List.of("null", "Spot[day=2026-11-16, minute=0]", "Spot[day=2026-11-22, minute=1678]", "null", "null",
                "null"), spots);
        panel.setSize(58, H);
        assertNull(panel.spotAt(new Point(55, 10)));
    }

    @Test
    void eTdrag2BoxSize() {
        TimetablePanel panel = panel("2026-11-17T10:00");
        assertEquals(List.of(new Dimension(98, 22), new Dimension(98, 66), new Dimension(98, 16)), List.of(
                panel.boxSize(p), panel.boxSize(task("A", d(17)).minutes(90).task()),
                panel.boxSize(task("B", d(17)).minutes(10).task())));
        panel.setSize(402, H);
        assertEquals(new Dimension(48, 22), panel.boxSize(p));
    }

    /** 놓을 수 있는 날은 민트 상자, 놓을 수 없는 날은 흐린 칸 위의 회색 상자다. 끌지 않으면 아무것도 덧칠하지 않는다. */
    @Test
    void eTdrag3BoxColor() {
        TimetablePanel panel = panel("2026-11-17T10:00", p);
        assertEquals(Theme.CARD_TOP.getRGB(), Snap.paint(panel).getRGB(440, 632));
        panel.drag(p);
        panel.dragTo(at1408(19));
        assertEquals(over(Theme.CARD_TOP, new Color(0xC7, 0xF0, 0xE4, 170)), Snap.paint(panel).getRGB(440, 632));
        panel.dragTo(at1408(16));
        Color dim = new Color(over(Theme.CARD_TOP, new Color(0x8A, 0x96, 0xA0, 70)), true);
        assertEquals(over(dim, new Color(0xB0, 0xB8, 0xC0, 150)), Snap.paint(panel).getRGB(140, 632));
    }

    /** 새벽 4시 전에는 앞날이 앱의 오늘이라 놓을 수 있는 밝은 날이다(D-15). */
    @Test
    void eTdrag4BeforeFourIsYesterday() {
        Task t = task("과제", d(17)).task();
        TimetablePanel night = panel("2026-11-18T03:30", t);
        night.drag(t);
        TimetablePanel morning = panel("2026-11-18T04:00", t);
        morning.drag(t);
        assertEquals(List.of(List.of(d(16)), List.of(d(16), d(17))), List.of(night.dimmed(), morning.dimmed()));
    }

    /** 보이는 칸 752 x 400, 맨 위 13:00(y 572)에서 시간표 안, 같은 높이의 목록 위, 머리줄 위에 0.3초씩 둔다. */
    @Test
    void tEdit27Roll() {
        assertEquals(List.of(66.0, 240.0, 240.0, -210.0, 0.0), List.of(TimetablePanel.rollSpeed(371, 400),
                TimetablePanel.rollSpeed(400, 400), TimetablePanel.rollSpeed(450, 400), TimetablePanel.rollSpeed(5, 400),
                TimetablePanel.rollSpeed(200, 400)));
        TimetablePanel panel = panel("2026-11-17T10:00");
        JViewport view = new JViewport();
        view.setView(panel);
        view.setSize(752, 400);
        panel.setSize(752, H);
        view.setViewPosition(new Point(0, 572));
        List<String> seen = new ArrayList<>();
        for (Point inView : List.of(new Point(100, 397), new Point(752, 397), new Point(100, -10))) {
            Point got = panel.roll(inView, 300);
            seen.add(view.getViewPosition().y + " " + (got == null ? "null" : got.x + "," + got.y));
        }
        assertEquals(List.of("620 100,1017", "620 null", "568 null"), seen);
    }
}
