package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import javax.swing.JButton;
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

    @Test
    void buttonShrinksAndMixesButNotWhenDisabledOrClickedByCode() {
        JButton b = new JButton("자동 배치");
        b.setSize(75, 34);
        Press q = Press.watch(b);
        b.getModel().setArmed(true);
        b.getModel().setPressed(true);
        at(40);
        assertEquals(0.953, q.scale(75, 34), 1e-3);
        Color c = q.mix(Theme.MINT_TOP, Theme.MINT_DEEP);
        assertEquals(Math.round(Theme.MINT_TOP.getRed() + (Theme.MINT_DEEP.getRed() - Theme.MINT_TOP.getRed()) * q.value()), c.getRed());
        at(80);
        assertEquals(Motion.pressScale(75, 34), q.scale(75, 34), 1e-9);
        JButton off = new JButton("꺼짐");
        off.setEnabled(false);
        off.getModel().setArmed(true);
        off.getModel().setPressed(true);
        assertEquals(0, Press.watch(off).value(), 1e-9);
        int[] acted = {0};
        JButton code = new JButton("코드");
        code.addActionListener(e -> acted[0]++);
        Press.watch(code);
        code.doClick(0);
        at(96);
        assertEquals(0, Press.of(code).value(), 1e-9);
        assertEquals(1, acted[0]);
    }

    @Test
    void reducedShowsPressedColorAtOnceWithoutShrinking() {
        Press.use(new Motion(() -> now[0], true), c -> true);
        p.set(true);
        assertEquals(1, p.value(), 1e-9);
        assertEquals(1, p.scale(75, 34), 1e-9);
        assertEquals(Theme.MINT_SOFT, p.mix(Theme.BTN_BOTTOM, Theme.MINT_SOFT));
        now[0] = 10_000_000L;
        p.set(false);
        assertEquals(0, p.value(), 1e-9);
        Press.use(m, c -> false);
        p.set(true);
        assertEquals(1, p.value(), 1e-9);
        assertEquals(0, m.delay());
    }

    @Test
    void circleButtonAndPillListenToTheirModel() {
        CircleButton circle = new CircleButton(Icons.Kind.PENCIL, 28, "고치기", true);
        Pill pill = new Pill("상태", null, 13);
        for (javax.swing.AbstractButton b : new javax.swing.AbstractButton[] {circle, pill}) {
            b.getModel().setArmed(true);
            b.getModel().setPressed(true);
        }
        at(80);
        assertEquals(1, Press.of(circle).value(), 1e-9);
        assertEquals(0.92, Press.of(circle).scale(28, 28), 1e-9);
        assertEquals(1, Press.of(pill).value(), 1e-9);
    }

    @Test
    void switchKnobStretchesWhilePressedThenSlidesToTheNewSide() {
        Switch s = new Switch("미리보기", Icons.Kind.EYE, false);
        s.getModel().setArmed(true);
        s.getModel().setPressed(true);
        at(80);
        assertArrayEquals(new double[] {2, 20}, s.knob(), 1e-9);
        s.getModel().setPressed(false);
        assertTrue(s.isSelected());
        at(160);
        double half = Motion.standard(0.5);
        double stretch = 4 * (1 - half);
        assertArrayEquals(new double[] {2 + half * (16 - stretch), 16 + stretch}, s.knob(), 1e-9);
        at(240);
        assertArrayEquals(new double[] {18, 16}, s.knob(), 1e-9);
        assertEquals(0, m.delay());
    }

    /** #718: 자동 배치가 고민하는 동안 단추를 눌린 모습으로 붙잡는다. 모델이 놓여도 1이고 놓아 주면 RELEASE 동안 돌아온다. */
    @Test
    void heldPressStaysUntilLetGo() {
        JButton b = new JButton("자동 배치");
        Press q = Press.watch(b);
        b.addActionListener(e -> q.hold(true));
        PressClock.hold(b);
        at(20);
        b.getModel().setPressed(false);
        at(300);
        assertEquals(1, q.value(), 1e-9);
        q.hold(false);
        at(380);
        assertEquals(1 - Motion.standard(0.5), q.value(), 1e-9);
        at(460);
        assertEquals(0, q.value(), 1e-9);
    }

    /** 마우스로 20ms에 놓은 단추가 액션 안에서 모달 창을 열어도 80ms부터 돌아와 300ms에 0이다(QA c3). */
    @Test
    void buttonThatOpensAModalComesBackDuringIt() {
        JButton b = new JButton("일정 추가");
        Press.watch(b);
        double[] seen = {-1};
        b.addActionListener(e -> {
            at(300);
            seen[0] = Press.of(b).value();
        });
        PressClock.hold(b);
        at(20);
        b.getModel().setPressed(false);
        assertEquals(0, seen[0], 1e-9);
    }

    /** PR-4를 모델로: 누른 채 밖으로 끌고 나가면(armed 끔) 돌아가고 다시 들어오면 그린 값에서 다시 눌린다. */
    @Test
    void draggingOutAndBackInThroughTheModel() {
        JButton b = new JButton("자동 배치");
        Press q = Press.watch(b);
        PressClock.hold(b);
        at(120);
        b.getModel().setArmed(false);
        at(160);
        double back = 1 - Motion.standard(0.25);
        assertEquals(back, q.value(), 1e-9);
        b.getModel().setArmed(true);
        at(200);
        assertEquals(back + (1 - back) * Motion.standard(0.5), q.value(), 1e-9);
    }

    /** 액션이 단추를 끄면(출석) 흐린 단추는 그 순간 쉼 모습이다. 비활성 부품은 반응하지 않는다(QA D4). */
    @Test
    void buttonTurnedOffByItsActionStopsAtOnce() {
        JButton b = new JButton("출석");
        Press q = Press.watch(b);
        b.addActionListener(e -> b.setEnabled(false));
        PressClock.hold(b);
        at(40);
        b.getModel().setPressed(false);
        assertEquals(0, q.value(), 1e-9);
        at(100);
        assertEquals(0, q.value(), 1e-9);
    }
}
