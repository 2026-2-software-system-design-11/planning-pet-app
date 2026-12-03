package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Motion;
import planningpet.common.view.PressClock;

/** 따라보기(D-127 (8), design-system.md 11절 "펫 표정"). */
class PetGazeTest {
    private static final Point2D HEAD = new Point2D.Double(100, 100);

    /** T-FACE-11: 방향은 길이 1까지이고, 나가면 300ms 동안 STANDARD로 돌아오며 그 끝에 따라보기가 끝난다. 움직임 줄이기이면 없다. */
    @Test
    void tFace11GazeReturnsSmoothly() {
        try (PressClock clock = new PressClock()) {
            PetGaze gaze = new PetGaze();
            gaze.at(HEAD, new Point2D.Double(130, 60), 200);
            assertEquals(0.3, gaze.x(), 1e-9);
            assertEquals(-0.4, gaze.y(), 1e-9);
            gaze.at(HEAD, new Point2D.Double(400, 100), 200);
            assertEquals(1, gaze.x(), 1e-9);
            int[] drawn = {0};
            gaze.leave(() -> drawn[0]++);
            clock.at(150);
            assertEquals(1 - Motion.standard(0.5), gaze.x(), 1e-9);
            assertTrue(gaze.on());
            clock.at(300);
            assertEquals(0, gaze.x(), 1e-9);
            assertFalse(gaze.on());
            assertEquals(3, drawn[0]);
            clock.motion.setReduced(true);
            gaze.at(HEAD, new Point2D.Double(400, 100), 200);
            assertFalse(gaze.on());
        }
    }
}
