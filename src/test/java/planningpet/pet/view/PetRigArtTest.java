package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;

/** 06 34번 펫 그림 입구. */
class PetRigArtTest {
    /** T-RIG-31: 앉은 높이 비율은 6절 값과 0.01 안이고, 다른 자세도 반 넘게 칠한 위 끝으로 잰다. */
    @Test
    void tRig31HeightRatio() {
        double[][] sit = {{0.57, 0.74, 0.81}, {0.51, 0.65, 0.80}};
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                assertEquals(sit[kind.ordinal()][stage - 1], PetRigArt.heightRatio(kind, stage, Pose.SIT), 0.01, kind + " " + stage);
                for (Pose pose : Pose.values()) {
                    assertTrue(PetRigArt.heightRatio(kind, stage, pose) > 0.45, kind + " " + stage + " " + pose);
                }
            }
        }
        assertTrue(PetRigArt.heightRatio(PetKind.CAT, 2, Pose.EAT) < PetRigArt.heightRatio(PetKind.CAT, 2, Pose.SIT));
    }

    /** T-RIG-32: 홈 카드의 앉은 높이는 상자의 고양이 0.83, 0.85, 0.88배, 강아지 0.72, 0.75, 0.77배다(D-93, D-124). */
    @Test
    void tRig32CardHeights() {
        double[][] want = {{0.94 * 0.88, 0.97 * 0.88, 0.88}, {0.94 * 0.77, 0.97 * 0.77, 0.77}};
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                double h = PetRigArt.cardScale(kind, stage) * PetRigArt.heightRatio(kind, stage, Pose.SIT);
                assertEquals(want[kind.ordinal()][stage - 1], h, 1e-9, kind + " " + stage);
            }
        }
    }
}
