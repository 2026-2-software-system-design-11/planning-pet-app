package planningpet.pet.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import planningpet.common.view.Motion;
import planningpet.pet.model.Pose;

/**
 * 자세(D-50)와 움직임 시각 t(초)로 리그 장면을 만든다(D-124, design-system.md 11절 "펫 파츠 움직임"). 파츠마다 따로 움직인다:
 * 숨쉬기, 고개 기울이기, 귀 까딱, 꼬리 물결, 눈 깜빡임.
 */
final class PetMoves {
    private PetMoves() {
    }

    /**
     * 자세 pose의 장면(S195 (나)): 모두 앉은 그림이다. 자기는 sleep 표정으로 느리게 숨쉬고 Z 셋이 오른다. 기지개는 몸을 위로 늘이고
     * 눈을 감은 채 입을 크게 벌린다(하품). 밥 먹기는 고개를 숙여 밥그릇에 대고 오물거린다. 노래는 오른 앞발을 들고 음표를 띄운다.
     * collar가 거짓이면 그려진 기본 목걸이를 숨긴다.
     */
    static PetRigPaint.Look look(PetRig rig, Pose pose, double t, boolean collar) {
        return look(rig, pose, null, false, t, collar);
    }

    /**
     * 상황 표정 face(06 35번, D-127)를 얹은 장면. null이면 자세의 얼굴이다. 상황 표정이 있으면 자세가 바꾸던 눈과 입, 눈 깜빡임은
     * 쉬고 자세의 움직임은 그대로다. talk이면 입만 talk_o다.
     */
    static PetRigPaint.Look look(PetRig rig, Pose pose, String face, boolean talk, double t, boolean collar) {
        return look(rig, pose, face, talk, 0, 0, t, collar);
    }

    /** 따라보기(D-127 (8))를 더한 장면. (lookX, lookY)는 마우스 쪽 방향(길이 1까지)이고 눈과 눈동자, 머리가 그쪽으로 조금 간다. */
    static PetRigPaint.Look look(PetRig rig, Pose pose, String face, boolean talk, double lookX, double lookY, double t,
            boolean collar) {
        PetRigPaint.Look look = look0(rig, pose, face, talk, t, collar);
        if (lookX != 0 || lookY != 0) {
            Map<String, PetRig.Move> moves = look.moves();
            add(moves, "head_base", new PetRig.Move(Motion.GAZE_HEAD_DEG * lookX, 1, 1, Motion.GAZE_HEAD_X * lookX,
                    Motion.GAZE_HEAD_Y * lookY));
            rig.parts.stream().filter(p -> p.group() != null && p.group().matches("eye_[lr]|pupil_[lr]")).forEach(p -> add(moves,
                    p.id(), new PetRig.Move(0, 1, 1, Motion.GAZE_EYE_X * lookX, Motion.GAZE_EYE_Y * lookY)));
        }
        return look;
    }

    private static PetRigPaint.Look look0(PetRig rig, Pose pose, String face, boolean talk, double t, boolean collar) {
        boolean own = face == null;
        PetRig.Face f = rig.faces.get(own ? pose == Pose.SLEEP || pose == Pose.STRETCH ? "sleep" : "happy_default" : face);
        Map<String, PetRig.Move> moves = new HashMap<>(f.moves());
        Map<String, String> variants = new HashMap<>(f.variants());
        Map<String, String> posed = own ? variants : new HashMap<>(); // 상황 표정이면 자세의 눈과 입은 버린다
        if (talk) {
            variants.put("mouth", "talk_o");
        }
        List<PetRigPaint.Layer> layers = new ArrayList<>();
        if (pose == Pose.SLEEP) {
            breathe(rig, moves, 1 + 0.035 * swing(t, 3.6));
            layers.add(new PetRigPaint.Layer(100, "head_base", g -> zzz(g, rig.byId.get("head_base"), t)));
            return new PetRigPaint.Look(moves, variants, collar, layers);
        }
        boolean cat = rig.name.startsWith("cat");
        double stretch = swing(t, 3);
        breathe(rig, moves, pose == Pose.STRETCH ? 1 + 0.06 * stretch : 1 + 0.022 * swing(t, 2.6));
        double tilt = pose == Pose.SING ? -1 + 5 * Math.sin(2 * Math.PI * t / 1.6) : 2.5 * Math.sin(2 * Math.PI * t / 3.4);
        add(moves, "head_base", new PetRig.Move(tilt, 1, 1, 0, 0));
        add(moves, "ear_r", new PetRig.Move((cat ? 8 : -8) * flick(t), 1, 1, 0, 0));
        add(moves, "ear_l", new PetRig.Move((cat ? -8 : 8) * flick(t - 2.2), 1, 1, 0, 0));
        for (int i = 0; i < 3; i++) {
            double s = Math.sin(2 * Math.PI * t / (cat ? 2.0 : 0.6) - i * Math.PI / 4);
            // 강아지 첫 마디는 내릴 때(시계 방향) 3도, 올릴 때 10도다. 더 내리면 몸 뒤에 숨은 꼬리 윤곽선이 나온다(11절).
            double a = cat ? 6 * s : i == 0 && s < 0 ? 10 * s : 3 * s;
            add(moves, "tail_" + (i + 1), new PetRig.Move(a, 1, 1, 0, 0));
        }
        if (pose == Pose.STRETCH) {
            add(moves, "head_base", new PetRig.Move(0, 1, 1, 0, -6 * stretch));
            posed.put("mouth", "talk_o");
            add(moves, "mouth_talk_o", new PetRig.Move(0, 1 + 0.6 * stretch, 1 + 0.6 * stretch, 0, 0));
        } else if (mod(t, 4) >= 3.85) {
            posed.put("eye_l", "closed");
            posed.put("eye_r", "closed");
        }
        if (pose == Pose.EAT) {
            add(moves, "head_base", new PetRig.Move(0, 1, 1, 0, 18 + 4 * swing(t, 0.7)));
            posed.put("mouth", talk ? "talk_o" : mod(t, 0.7) < 0.35 ? "smile_closed" : "talk_o");
            layers.add(new PetRigPaint.Layer(35, null, g -> bowl(g, bowlBox(rig))));
        } else if (pose == Pose.SING) {
            double lift = swing(t, 0.8);
            add(moves, "paw_r", new PetRig.Move(-8 * lift, 1, 1, 0, -5 * lift));
            posed.put("mouth", talk ? "talk_o" : mod(t, 0.5) < 0.25 ? "happy_open" : "talk_o");
            layers.add(new PetRigPaint.Layer(100, "head_base", g -> notes(g, rig.byId.get("head_base"), t)));
        }
        return new PetRigPaint.Look(moves, variants, collar, layers);
    }

    /** 밥그릇 자리: 폭은 몸 그림의 0.6배, 높이는 폭의 0.32배, 가운데는 두 앞발 사이, 아래 끝은 바닥보다 6 아래. */
    static Rectangle2D bowlBox(PetRig rig) {
        double w = rig.byId.get("body_core").w() * 0.6;
        double cx = (rig.byId.get("paw_l").px() + rig.byId.get("paw_r").px()) / 2;
        return new Rectangle2D.Double(cx - w / 2, rig.groundY + 6 - w * 0.32, w, w * 0.32);
    }

    /** 밥그릇: 위의 사료, 민트 그릇, 흰 빛, 리그 외곽선 색의 테두리. */
    static void bowl(Graphics2D g, Rectangle2D b) {
        double x = b.getX();
        double y = b.getY();
        double w = b.getWidth();
        double h = b.getHeight();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xC97F3E));
        g.fill(new Ellipse2D.Double(x + w * 0.08, y, w * 0.84, h * 0.4));
        Path2D cup = new Path2D.Double();
        cup.moveTo(x, y + h * 0.2);
        cup.lineTo(x + w, y + h * 0.2);
        cup.quadTo(x + w * 0.96, y + h, x + w * 0.78, y + h);
        cup.lineTo(x + w * 0.22, y + h);
        cup.quadTo(x + w * 0.04, y + h, x, y + h * 0.2);
        cup.closePath();
        g.setColor(new Color(0x9ED9C0));
        g.fill(cup);
        g.setColor(new Color(255, 255, 255, 150));
        g.fill(new Ellipse2D.Double(x + w * 0.14, y + h * 0.36, w * 0.2, h * 0.14));
        g.setColor(new Color(0x5A3424));
        g.setStroke(new BasicStroke((float) (w * 0.025), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(cup);
    }

    /** 노래하는 펫 머리 오른쪽 위의 음표 둘(머리 좌표). 2초 주기로 흔들리며 오르고 반 주기 어긋나 나타났다 사라진다. */
    static void notes(Graphics2D g, PetRig.Part head, double t) {
        double u = head.w() / 220;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke((float) (4 * u), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 2; i++) {
            double p = mod(t / 2 + i * 0.5, 1);
            double x = head.x() + head.w() * 0.95 + (24 * i + 6 * Math.sin(p * 2 * Math.PI)) * u;
            double y = head.y() + head.h() * 0.3 - 56 * p * u;
            g.setColor(new Color(0x2B, 0xA3, 0x9A, (int) (255 * Math.min(1, Math.min(p * 4, (1 - p) * 3)))));
            g.fill(new Ellipse2D.Double(x - 9 * u, y - 7 * u, 18 * u, 14 * u));
            g.draw(new Line2D.Double(x + 8 * u, y, x + 8 * u, y - 30 * u));
            g.draw(new QuadCurve2D.Double(x + 8 * u, y - 30 * u, x + 22 * u, y - 24 * u, x + 18 * u, y - 12 * u));
        }
    }

    /**
     * 자는 펫 머리 오른쪽 위의 Z 셋(머리 좌표). 2.6초 주기로 커지며 오른쪽 위로 오르고, 3분의 1 주기씩 어긋나 나타났다 사라진다. 크기는
     * 머리 폭 220을 1로 본다.
     */
    static void zzz(Graphics2D g, PetRig.Part head, double t) {
        double u = head.w() / 220;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke((float) (4.5 * u), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++) {
            double p = mod(t / 2.6 + i / 3.0, 1);
            double s = (9 + 8 * p) * u;
            double x = head.x() + head.w() * 0.9 + 46 * p * u;
            double y = head.y() + head.h() * 0.15 - 70 * p * u;
            Path2D z = new Path2D.Double();
            z.moveTo(x - s, y - s);
            z.lineTo(x + s, y - s);
            z.lineTo(x - s, y + s);
            z.lineTo(x + s, y + s);
            g.setColor(new Color(0x6C, 0x8E, 0xE0, (int) (255 * Math.min(1, Math.min(p * 4, (1 - p) * 3)))));
            g.draw(z);
        }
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
        double m = t % period;
        return m < 0 ? m + period : m;
    }
}
