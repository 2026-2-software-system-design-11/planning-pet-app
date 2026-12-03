package planningpet.common.view;

import java.awt.Component;
import javax.swing.AbstractButton;

/** 누름 테스트의 가짜 시계(design-system.md 11절). 만들면 Press가 이 시계와 늘 보임을 쓰고, close하면 처음 Motion으로 돌아간다. */
public final class PressClock implements AutoCloseable {
    private final long[] now = {0};
    public final Motion motion = new Motion(() -> now[0], false);

    public PressClock() {
        Press.use(motion, c -> true);
    }

    /** 시계를 ms로 옮기고 한 틱. */
    public void at(int ms) {
        now[0] = ms * 1_000_000L;
        motion.tick();
    }

    /** 단추를 누른 채 안에 둔다(모델의 armed와 pressed). */
    public static void hold(AbstractButton b) {
        b.getModel().setArmed(true);
        b.getModel().setPressed(true);
    }

    @Override
    public void close() {
        Press.use(null, Component::isShowing);
    }
}
