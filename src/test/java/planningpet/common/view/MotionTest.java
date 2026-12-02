package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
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

    /** 보임 shown[0]인 되풀이 움직임 하나를 건다. 돌려준 값은 다시 그린 수다. */
    private int[] looped(boolean[] shown) {
        int[] drawn = {0};
        m.loop(new JPanel(), () -> {
            drawn[0]++;
            return new Rectangle();
        }, () -> shown[0]);
        return drawn;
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
        r.loop(new JPanel(), Rectangle::new, () -> true);
        assertEquals(List.of(0.0, 0), List.of(r.petSeconds(), r.delay()));
        assertEquals(1.3, m.petSeconds(), 1e-9);
    }

    @Test
    void m8ReducedSkipsToEndAndStays() {
        int[] breaths = looped(new boolean[] {true});
        List<Long> drawn = new ArrayList<>();
        m.play(until(100, drawn));
        at(40);
        m.setReduced(true);
        assertEquals(List.of(0L, 40_000_000L, Motion.END), drawn);
        assertEquals(List.of(true, 0, 0.0, 2), List.of(m.reduced(), m.delay(), m.petSeconds(), breaths[0]));
        at(200);
        m.setReduced(false);
        at(260);
        assertEquals(List.of(3, Motion.AMBIENT, 0.26, 4), List.of(drawn.size(), m.delay(), m.petSeconds(), breaths[0]));
    }

    @Test
    void m4LoopStopsWhileHidden() {
        boolean[] shown = {true};
        int[] drawn = looped(shown);
        assertEquals(Motion.AMBIENT, m.delay());
        shown[0] = false;
        m.seen();
        at(100);
        assertEquals(List.of(0, 0), List.of(m.delay(), drawn[0]));
        shown[0] = true;
        m.seen();
        assertEquals(Motion.AMBIENT, m.delay());
    }

    /** 창에 붙지 않은 부품(isShowing 거짓)은 숨긴 것과 같다. */
    @Test
    void m4DetachedComponentDoesNotLoop() {
        JPanel pet = new JPanel();
        m.loop(pet, Rectangle::new);
        assertEquals(0, m.delay());
        m.unloop(pet);
        assertEquals(0, m.delay());
    }

    @Test
    void m5PlayOverLoop() {
        looped(new boolean[] {true});
        m.play(until(100, new ArrayList<>()));
        assertEquals(Motion.FRAME, m.delay());
        at(100);
        assertEquals(Motion.AMBIENT, m.delay());
    }

    /** T-FACE-15: rush 동안 보이는 펫 칸은 매 틱(16ms) 다시 그리고, 끝나면 숨쉬기 틱으로 돌아간다. 안 보이는 칸은 그리지 않는다. */
    @Test
    void tFace15RushRepaintsEveryFrame() {
        int[] drawn = looped(new boolean[] {true});
        int[] hidden = looped(new boolean[] {false});
        m.rush(Motion.STAGE_FLASH + Motion.STAGE_SETTLE);
        assertEquals(Motion.FRAME, m.delay());
        at(16);
        at(32);
        assertEquals(3, drawn[0]);
        assertEquals(0, hidden[0]);
        at(Motion.STAGE_FLASH + Motion.STAGE_SETTLE);
        assertEquals(Motion.AMBIENT, m.delay());
    }

    @Test
    void m6LoopRepaintsEveryAmbient() {
        int[] drawn = looped(new boolean[] {true});
        at(30);
        assertEquals(0, drawn[0]);
        at(45);
        assertEquals(1, drawn[0]);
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
