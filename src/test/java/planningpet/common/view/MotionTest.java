package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 움직임의 값과 시계(design-system.md 11절, D-122). 시계는 가짜 시계로 옮기고 Thread.sleep을 쓰지 않는다. */
class MotionTest {
    private final long[] now = {0};
    private final Motion m = new Motion(() -> now[0], false);

    /** 시계를 ms로 옮기고 한 틱. */
    private void at(int ms) {
        now[0] = ms * 1_000_000L;
        m.tick();
    }

    /** ms까지 가는 지나가는 움직임. 그린 시각을 drawn에 적는다. */
    private static Motion.Anim until(int ms, List<Long> drawn) {
        return t -> {
            drawn.add(t);
            return t < ms * 1_000_000L;
        };
    }

    @Test
    void m3TimerOnlyWhilePlaying() {
        assertEquals(List.of(false, 0), List.of(m.running(), m.delay()));
        List<Long> drawn = new ArrayList<>();
        m.play(until(100, drawn));
        at(50);
        assertEquals(List.of(true, Motion.FRAME), List.of(m.running(), m.delay()));
        at(100);
        assertEquals(List.of(0L, 50_000_000L, 100_000_000L), drawn);
        assertEquals(0.1, m.petSeconds(), 1e-9);
        assertEquals(List.of(false, 0), List.of(m.running(), m.delay()));
    }

    @Test
    void m7ReducedDrawsEndAtOnce() {
        now[0] = 1_300_000_000L;
        Motion r = new Motion(() -> now[0], true);
        List<Long> drawn = new ArrayList<>();
        r.play(until(100, drawn));
        assertEquals(List.of(Motion.END), drawn);
        assertEquals(List.of(0.0, 0), List.of(r.petSeconds(), r.delay()));
        assertEquals(1.3, m.petSeconds(), 1e-9);
    }

    @Test
    void m8ReducedSkipsToEndAndStays() {
        List<Long> drawn = new ArrayList<>();
        m.play(until(100, drawn));
        at(40);
        m.setReduced(true);
        assertEquals(List.of(0L, 40_000_000L, Motion.END), drawn);
        assertEquals(List.of(true, 0, 0.0), List.of(m.reduced(), m.delay(), m.petSeconds()));
        m.setReduced(false);
        at(60);
        assertEquals(List.of(3, 0, 0.06), List.of(drawn.size(), m.delay(), m.petSeconds()));
    }

    @Test
    void m1StandardCurve() {
        double[] x = {0.1, 0.25, 0.333, 0.5, 0.75};
        double[] y = {0.156, 0.607, 0.731, 0.878, 0.975};
        for (int i = 0; i < x.length; i++) {
            assertEquals(y[i], Motion.standard(x[i]), 0.0006, "x " + x[i]);
        }
        assertEquals(List.of(0.0, 1.0, 0.0, 1.0), List.of(Motion.standard(0), Motion.standard(1), Motion.standard(-1), Motion.standard(2)));
    }

    @Test
    void m2PressScale() {
        int[][] sizes = {{20, 20}, {28, 28}, {75, 34}, {104, 150}, {156, 40}, {248, 262}, {400, 168}};
        double[] scale = {0.92, 0.92, 0.947, 0.973, 0.974, 0.985, 0.985};
        for (int i = 0; i < sizes.length; i++) {
            assertEquals(scale[i], Motion.pressScale(sizes[i][0], sizes[i][1]), 0.0006, sizes[i][0] + "x" + sizes[i][1]);
        }
    }
}
