package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 움직임의 값과 시계(design-system.md 11절, D-122). 시계는 가짜 시계로 옮기고 Thread.sleep을 쓰지 않는다. */
class MotionTest {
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
