package planningpet.pet.view;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import planningpet.pet.model.Pose;

/**
 * 자세(D-50)와 움직임 시각 t(초)로 리그 장면을 만든다(D-124, design-system.md 11절 "펫 파츠 움직임"). 파츠마다 따로 움직인다:
 * 숨쉬기, 고개 기울이기, 귀 까딱, 꼬리 물결, 눈 깜빡임.
 */
final class PetMoves {
    private PetMoves() {
    }

    /** 자세 pose의 장면. collar가 거짓이면 그려진 기본 목걸이를 숨긴다. */
    static PetRigPaint.Look look(PetRig rig, Pose pose, double t, boolean collar) {
        PetRig.Face face = rig.faces.get("happy_default");
        Map<String, PetRig.Move> moves = new HashMap<>(face.moves());
        Map<String, String> variants = new HashMap<>(face.variants());
        boolean cat = rig.name.startsWith("cat");
        breathe(rig, moves, 1 + 0.022 * swing(t, 2.6));
        add(moves, "head_base", new PetRig.Move(2.5 * Math.sin(2 * Math.PI * t / 3.4), 1, 1, 0, 0));
        add(moves, "ear_r", new PetRig.Move((cat ? 8 : -8) * flick(t), 1, 1, 0, 0));
        add(moves, "ear_l", new PetRig.Move((cat ? -8 : 8) * flick(t - 2.2), 1, 1, 0, 0));
        for (int i = 0; i < 3; i++) {
            double a = (cat ? 6 : 9) * Math.sin(2 * Math.PI * t / (cat ? 2.0 : 0.6) - i * Math.PI / 4);
            add(moves, "tail_" + (i + 1), new PetRig.Move(a, 1, 1, 0, 0));
        }
        if (mod(t, 4) >= 3.85) {
            variants.put("eye_l", "closed");
            variants.put("eye_r", "closed");
        }
        return new PetRigPaint.Look(moves, variants, collar, List.of());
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

    /** 귀 까딱: 4.4초 주기의 끝 0.3초 동안 0에서 1로 갔다 돌아온다. */
    private static double flick(double t) {
        double p = mod(t, 4.4);
        return p >= 4.1 ? Math.sin(Math.PI * (p - 4.1) / 0.3) : 0;
    }

    /** 음수 시각도 주기로 본다. */
    static double mod(double t, double period) {
        return ((t % period) + period) % period;
    }
}
