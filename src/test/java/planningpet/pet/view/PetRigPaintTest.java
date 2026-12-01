package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;

/** 06 34번 리그 겹쳐 그리기. */
class PetRigPaintTest {
    private static List<String> ids(PetRig rig, PetRigPaint.Look look) {
        return PetRigPaint.shown(rig, look).stream().map(PetRig.Part::id).toList();
    }

    @Test
    void tRig3ZOrder() {
        assertEquals(List.of("shadow", "tail_1", "tail_2", "tail_3", "body_core", "chest_fluff", "paw_l", "paw_r", "collar", "ear_l",
                "ear_r", "head_base", "blush_l", "blush_r", "whisker_l_bot", "whisker_l_top", "whisker_r_bot", "whisker_r_top", "brow_l",
                "brow_r", "eye_l_smile", "eye_r_smile", "mouth_happy_open", "nose"),
                ids(PetRig.of(PetKind.CAT, 1), new PetRigPaint.Look(Map.of())));
    }

    @Test
    void tRig4ChildrenFollowParent() {
        PetRig rig = PetRig.of(PetKind.CAT, 1);
        Map<String, AffineTransform> t = PetRigPaint.transforms(rig, Map.of("head_base", new PetRig.Move(10, 1, 1, 0, 0)));
        PetRig.Part head = rig.byId.get("head_base");
        AffineTransform turn = AffineTransform.getRotateInstance(Math.toRadians(10), head.px(), head.py());
        for (String id : List.of("ear_l", "eye_r_smile", "mouth_happy_open", "body_core", "paw_l")) {
            PetRig.Part p = rig.byId.get(id);
            Point2D want = id.startsWith("body") || id.startsWith("paw") ? new Point2D.Double(p.px(), p.py())
                    : turn.transform(new Point2D.Double(p.px(), p.py()), null);
            assertEquals(0, want.distance(t.get(id).transform(new Point2D.Double(p.px(), p.py()), null)), 1e-9, id);
        }
    }
}
