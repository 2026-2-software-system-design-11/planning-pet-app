package planningpet.pet.view;

import java.awt.geom.AffineTransform;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 리그 한 벌을 한 장면으로 겹쳐 그린다(design-system.md 6절 "펫 그림"). 파츠는 z 차례이고, 파츠의 변환은 부모의 변환 뒤에 자기
 * 움직임을 더한 것이라 머리를 기울이면 귀와 얼굴이 함께 기운다.
 */
final class PetRigPaint {
    /** 한 장면. moves에 없는 파츠는 움직이지 않는다. */
    record Look(Map<String, PetRig.Move> moves) { }

    private PetRigPaint() {
    }

    /** 파츠마다 캔버스 좌표의 변환. */
    static Map<String, AffineTransform> transforms(PetRig rig, Map<String, PetRig.Move> moves) {
        Map<String, AffineTransform> out = new HashMap<>();
        rig.parts.forEach(p -> world(rig, p, moves, out));
        return out;
    }

    private static AffineTransform world(PetRig rig, PetRig.Part p, Map<String, PetRig.Move> moves, Map<String, AffineTransform> out) {
        AffineTransform t = out.get(p.id());
        if (t == null) {
            t = p.parent() == null ? new AffineTransform() : new AffineTransform(world(rig, rig.byId.get(p.parent()), moves, out));
            PetRig.Move m = moves.getOrDefault(p.id(), PetRig.Move.NONE);
            t.translate(p.px() + m.dx(), p.py() + m.dy());
            t.rotate(Math.toRadians(m.rot()));
            t.scale(m.sx(), m.sy());
            t.translate(-p.px(), -p.py());
            out.put(p.id(), t);
        }
        return t;
    }

    /** 이 장면에서 보이는 파츠(z 차례). */
    static List<PetRig.Part> shown(PetRig rig, Look look) {
        return rig.parts.stream().filter(PetRig.Part::shown).toList();
    }
}
