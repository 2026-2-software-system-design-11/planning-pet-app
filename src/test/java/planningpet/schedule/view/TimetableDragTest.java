package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static planningpet.schedule.model.Tasks.d;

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

    /** 앱 시각 now와 일정 tasks로 11-16 주의 시간표를 만들어 752 x 1232로 둔다. */
    private static TimetablePanel panel(String now, Task... tasks) {
        AppData data = Apps.data(now, tasks);
        RewardController reward = new RewardController(data, new AppController(data, new MemoryStore(), e -> { }));
        TimetablePanel panel = new TimetablePanel(data, reward, t -> { }, t -> { });
        panel.monday = d(16);
        panel.setSize(752, H);
        return panel;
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
}
