package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Dimension;
import java.time.DayOfWeek;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Task;
import planningpet.stats.model.Period;
import planningpet.stats.model.Stats;

/**
 * 추이 칸 틀. 번호는 docs/porting/stats-screen.md S9c 2절. 따로 적지 않으면 칸은 397x200이다.
 * 그림을 프로토타입과 견주지 않고, 적힌 값으로 그린 글과 자리를 칸이 그린 픽셀과 맞춘다.
 */
class TrendChartTest {
    private static final String NOW = "2026-11-17T12:00";
    private static final Period THIS_WEEK = Period.week(d(16), DayOfWeek.MONDAY);

    /** now에 멈춘 앱 데이터에서 기간 p의 추이를 넣은 칸. 오늘은 그 앱 데이터의 오늘이다. */
    private static TrendChart chart(String now, Period p, Task... tasks) {
        AppData data = Apps.data(now, tasks);
        TrendChart c = new TrendChart();
        c.set(new Stats(data).trend(p), data.today(), p.monthly());
        return c;
    }

    /** 06 29번 T-STAT-1의 일정: 11-16 끝낸 운동 할 일, 11-16 할 일, 11-17 할 일, 11-18 할 일. */
    private static Task[] stat1() {
        return new Task[] {task("a", d(16)).category(Category.EXERCISE).done(d(16)).task(), task("b", d(16)).task(),
            task("c", d(17)).task(), task("d", d(18)).task()};
    }

    @Test
    void eTrend6EmptyTextTStat6() {
        TrendChart none = chart(NOW, THIS_WEEK);
        assertTrue(none.empty());
        TrendChart some = chart(NOW, THIS_WEEK, stat1());
        assertFalse(some.empty());
    }

    @Test
    void eTrend7SmallSizes() {
        TrendChart c = chart(NOW, THIS_WEEK, stat1());
        assertEquals(new Dimension(320, 200), c.getPreferredSize());
        assertEquals(new Dimension(200, 150), c.getMinimumSize());
    }
}
