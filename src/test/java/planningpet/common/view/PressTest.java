package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import javax.swing.JPanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 눌림 진행값(design-system.md 11절, motion-spec.md 11.4절 PR 줄). 가짜 시계를 옮기고 tick하며 Thread.sleep을 쓰지 않는다. */
class PressTest {
    private final long[] now = {0};
    private final Motion m = new Motion(() -> now[0], false);
    private final Press p = Press.of(new JPanel());

    @BeforeEach
    void use() {
        Press.use(m, c -> true);
    }

    @AfterEach
    void back() {
        Press.use(null, Component::isShowing);
    }

    private void at(int ms) {
        now[0] = ms * 1_000_000L;
        m.tick();
    }

    @Test
    void pressGoesToOneIn80ms() {
        p.set(true);
        assertEquals(0, p.value(), 1e-9);
        assertEquals(Motion.FRAME, m.delay());
        at(40);
        assertEquals(Motion.standard(0.5), p.value(), 1e-9);
        at(80);
        assertEquals(1, p.value(), 1e-9);
    }

    @Test
    void releaseComesBackIn160ms() {
        p.set(true);
        at(80);
        p.set(false);
        at(160);
        assertEquals(1 - Motion.standard(0.5), p.value(), 1e-9);
        at(240);
        assertEquals(0, p.value(), 1e-9);
        assertEquals(0, m.delay());
    }

    @Test
    void quickClickStillShowsFullPress() {
        p.set(true);
        at(20);
        p.set(false);
        at(60);
        assertEquals(Motion.standard(0.75), p.value(), 1e-9);
        at(80);
        assertEquals(1, p.value(), 1e-9);
        at(160);
        assertEquals(1 - Motion.standard(0.5), p.value(), 1e-9);
    }

    @Test
    void pressAgainStartsFromDrawnValue() {
        p.set(true);
        at(120);
        p.set(false);
        at(160);
        double back = 1 - Motion.standard(0.25);
        assertEquals(back, p.value(), 1e-9);
        p.set(true);
        at(200);
        assertEquals(back + (1 - back) * Motion.standard(0.5), p.value(), 1e-9);
    }

    @Test
    void pressShorterThanOneMsIsNotShown() {
        p.set(true);
        p.set(false);
        assertEquals(0, p.value(), 1e-9);
        at(16);
        assertEquals(0, p.value(), 1e-9);
        assertEquals(0, m.delay());
    }
}
