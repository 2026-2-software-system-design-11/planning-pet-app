package planningpet.pet.view;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import planningpet.pet.model.Pose;

/**
 * 자세(D-50)와 움직임 시각 t(초)로 리그 장면을 만든다(D-124, design-system.md 11절 "펫 파츠 움직임"). 파츠마다 따로 움직인다.
 */
final class PetMoves {
    private PetMoves() {
    }

    /** 자세 pose의 장면. collar가 거짓이면 그려진 기본 목걸이를 숨긴다. */
    static PetRigPaint.Look look(PetRig rig, Pose pose, double t, boolean collar) {
        PetRig.Face face = rig.faces.get("happy_default");
        Map<String, PetRig.Move> moves = new HashMap<>(face.moves());
        breathe(rig, moves, 1 + 0.022 * swing(t, 2.6));
        add(moves, "head_base", new PetRig.Move(2.5 * Math.sin(2 * Math.PI * t / 3.4), 1, 1, 0, 0));
        return new PetRigPaint.Look(moves, face.variants(), collar, List.of());
    }

    /** 몸을 바닥 기준으로 세로 k배 부풀린다. 몸의 자식인 머리는 늘지 않고 따라 오른다. */
    static void breathe(PetRig rig, Map<String, PetRig.Move> moves, double k) {
        PetRig.Part body = rig.byId.get("body_core");
        add(moves, "body_core", new PetRig.Move(0, 1, k, 0, (rig.groundY - body.py()) * (1 - k)));
        add(moves, "head_base", new PetRig.Move(0, 1, 1 / k, 0, 0));
    }

    /** id 파츠의 움직임에 m을 더한다(각도와 옮김은 더하고 늘임은 곱한다). */
    static void add(Map<String, PetRig.Move> moves, String id, PetRig.Move m) {
        PetRig.Move o = moves.getOrDefault(id, PetRig.Move.NONE);
        moves.put(id, new PetRig.Move(o.rot() + m.rot(), o.sx() * m.sx(), o.sy() * m.sy(), o.dx() + m.dx(), o.dy() + m.dy()));
    }

    /** period초 주기로 0에서 1로 갔다 돌아오는 값. t=0에 0이다. */
    static double swing(double t, double period) {
        return (1 - Math.cos(2 * Math.PI * t / period)) / 2;
    }
}
