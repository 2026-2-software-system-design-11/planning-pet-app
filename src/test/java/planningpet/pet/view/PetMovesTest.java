package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;

/** 06 34번 파츠 움직임과 자세(design-system.md 11절 "펫 파츠 움직임"). */
class PetMovesTest {
    private static Map<String, AffineTransform> at(PetRig rig, Pose pose, double t) {
        return PetRigPaint.transforms(rig, PetMoves.look(rig, pose, t, true).moves());
    }

    private static Point2D map(AffineTransform a, double x, double y) {
        return a.transform(new Point2D.Double(x, y), null);
    }

    /** T-RIG-10: 몸은 바닥을 기준으로 부풀고, 머리는 세로로 늘지 않고 몸을 따라 오른다. */
    static void assertBreath(PetRig rig, Pose pose, double t, double k) {
        Map<String, AffineTransform> a = at(rig, pose, t);
        PetRig.Part head = rig.byId.get("head_base");
        assertEquals(k, a.get("body_core").getScaleY(), 1e-9, rig.name + " " + pose);
        assertEquals(0, map(a.get("body_core"), rig.centerX, rig.groundY).distance(rig.centerX, rig.groundY), 1e-9);
        assertEquals(1, Math.abs(a.get("head_base").getDeterminant()), 1e-9);
        Point2D pivot = map(a.get("head_base"), head.px(), head.py());
        assertEquals(head.py() - (rig.groundY - head.py()) * (k - 1), pivot.getY(), 0.5, rig.name + " " + pose);
    }

    @Test
    void tRig10Breath() {
        assertBreath(PetRig.of(PetKind.CAT, 1), Pose.SIT, 1.3, 1.022);
        assertBreath(PetRig.of(PetKind.DOG, 3), Pose.SIT, 1.3, 1.022);
    }

    /** T-RIG-11의 머리: 3.4초 주기로 -2.5도에서 2.5도 기운다. */
    @Test
    void tRig11Head() {
        assertEquals(2.5, PetMoves.look(PetRig.of(PetKind.CAT, 3), Pose.SIT, 0.85, true).moves().get("head_base").rot(), 1e-9);
        assertEquals(-2.5, PetMoves.look(PetRig.of(PetKind.CAT, 3), Pose.SIT, 2.55, true).moves().get("head_base").rot(), 1e-9);
    }

    /** T-RIG-11: 4.3초에 오른 귀가 바깥으로, 꼬리 마디는 8분의 1 주기 늦고, 3.9초에 눈을 감는다. */
    @Test
    void tRig11EarsTailEyes() {
        PetRig rig = PetRig.of(PetKind.CAT, 3);
        assertTrue(PetMoves.look(rig, Pose.SIT, 4.3, true).moves().get("ear_r").rot() > 6);
        assertTrue(PetMoves.look(PetRig.of(PetKind.DOG, 1), Pose.SIT, 4.3, true).moves().get("ear_r").rot() < -6);
        for (double t : new double[] {0.3, 1.1}) {
            assertEquals(PetMoves.look(rig, Pose.SIT, t - 0.25, true).moves().get("tail_1").rot(),
                    PetMoves.look(rig, Pose.SIT, t, true).moves().get("tail_2").rot(), 1e-9);
        }
        assertEquals("closed", PetMoves.look(rig, Pose.SIT, 3.9, true).variants().get("eye_l"));
        PetRigPaint.Look rest = PetMoves.look(rig, Pose.SIT, 0, true);
        assertEquals(List.of(0.0, 0.0, "smile"), List.of(rest.moves().get("ear_r").rot(),
                rest.moves().get("ear_l").rot(), rest.variants().get("eye_r")));
    }
}
