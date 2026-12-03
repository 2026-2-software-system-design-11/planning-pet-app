package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Rectangle;
import java.util.List;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;

/** #721 펫 숨쉬기 시계(design-system.md 11절, motion-spec 11.5절 BR). 가짜 시계를 옮기고 tick을 손으로 부른다. */
class BreathTest {
    final long[] now = {0};
    final Motion m = new Motion(() -> now[0], false);
    final boolean[] shown = {true};
    final Breath b = new Breath(new JPanel(), () -> Breath.around(100, 200, 50));

    /** BR-1, BR-5: 걸면 앱의 시계 t이고 lag만큼 늦춘다. 움직임 줄이기이면 lag도 없이 0이고 타이머가 선다. */
    @Test
    void br1FollowsClockBr5ReducedStill() {
        now[0] = 1_300_000_000L;
        b.use(m, () -> shown[0]);
        assertEquals(List.of(1.3, 2.4, Motion.AMBIENT), List.of(b.t(), Math.round(b.t(1.1) * 10) / 10.0, m.delay()));
        m.setReduced(true);
        assertEquals(List.of(0.0, 0.0, 0), List.of(b.t(), b.t(1.1), m.delay()));
    }

    /** BR-2: 보이는 동안 AMBIENT마다 펫 둘레(motion-spec 6.3절)만 다시 그리고, 숨기면 타이머가 서고 다시 그리지 않는다. 풀면(Motion 없음) t 0이다. */
    @Test
    void br2RepaintsAroundPetOnlyWhileShown() {
        b.use(m, () -> shown[0]);
        try (Input.Dirty d = Input.dirty()) {
            now[0] = 50_000_000L;
            m.tick();
            assertEquals(List.of(new Rectangle(70, 150, 60, 54)), d.where());
            shown[0] = false;
            m.seen();
            now[0] = 1_000_000_000L;
            m.tick();
            assertEquals(List.of(0, 1), List.of(m.delay(), d.where().size()));
        }
        b.use(null);
        assertEquals(List.of(0, 0.0), List.of(m.delay(), b.t()));
    }
}
