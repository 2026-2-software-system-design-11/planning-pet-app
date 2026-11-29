package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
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
        TimetablePanel panel = new TimetablePanel(data, reward, t -> { }, t -> { });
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
}
