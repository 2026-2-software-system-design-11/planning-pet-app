package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetFace;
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
        assertEquals(0, map(a.get("body_core"), rig.footX, rig.groundY).distance(rig.footX, rig.groundY), 1e-9);
        assertEquals(1, Math.abs(a.get("head_base").getDeterminant()), 1e-9);
        Point2D pivot = map(a.get("head_base"), head.px(), head.py());
        assertEquals(head.py() - (rig.groundY - head.py()) * (k - 1), pivot.getY(), 0.5, rig.name + " " + pose);
    }

    @Test
    void tRig10Breath() {
        assertBreath(PetRig.of(PetKind.CAT, 1), Pose.SIT, 1.3, 1.022);
        assertBreath(PetRig.of(PetKind.DOG, 3), Pose.SIT, 1.3, 1.022);
        assertBreath(PetRig.of(PetKind.CAT, 2), Pose.SLEEP, 1.8, 1.035);
    }

    /** T-RIG-11의 머리: 3.4초 주기로 -2.5도에서 2.5도 기운다. */
    @Test
    void tRig11Head() {
        assertEquals(2.5, PetMoves.look(PetRig.of(PetKind.CAT, 3), Pose.SIT, 0.85, true).moves().get("head_base").rot(), 1e-9);
        assertEquals(-2.5, PetMoves.look(PetRig.of(PetKind.CAT, 3), Pose.SIT, 2.55, true).moves().get("head_base").rot(), 1e-9);
    }

    /** T-RIG-11: 4.3초에 오른 귀가 바깥으로, 꼬리 마디는 8분의 1 주기 늦고(강아지 첫 마디만 3도와 -10도), 3.9초에 눈을 감는다. */
    @Test
    void tRig11EarsTailEyes() {
        PetRig rig = PetRig.of(PetKind.CAT, 3);
        assertTrue(PetMoves.look(rig, Pose.SIT, 4.3, true).moves().get("ear_r").rot() > 6);
        assertTrue(PetMoves.look(PetRig.of(PetKind.DOG, 1), Pose.SIT, 4.3, true).moves().get("ear_r").rot() < -6);
        for (double t : new double[] {0.3, 1.1}) {
            assertEquals(PetMoves.look(rig, Pose.SIT, t - 0.25, true).moves().get("tail_1").rot(),
                    PetMoves.look(rig, Pose.SIT, t, true).moves().get("tail_2").rot(), 1e-9);
        }
        PetRig dog = PetRig.of(PetKind.DOG, 2);
        double tail = PetMoves.look(dog, Pose.SIT, 0, true).moves().get("tail_1").rot();
        assertEquals(List.of(3.0, -10.0), List.of(PetMoves.look(dog, Pose.SIT, 0.15, true).moves().get("tail_1").rot() - tail,
                PetMoves.look(dog, Pose.SIT, 0.45, true).moves().get("tail_1").rot() - tail));
        assertEquals(3, PetMoves.look(dog, Pose.SIT, 0.225, true).moves().get("tail_2").rot(), 1e-9);
        assertEquals(-3, PetMoves.look(dog, Pose.SIT, 0.525, true).moves().get("tail_2").rot(), 1e-9);
        assertEquals("closed", PetMoves.look(rig, Pose.SIT, 3.9, true).variants().get("eye_l"));
        PetRigPaint.Look rest = PetMoves.look(rig, Pose.SIT, 0, true);
        assertEquals(List.of(0.0, 0.0, "smile"), List.of(rest.moves().get("ear_r").rot(),
                rest.moves().get("ear_l").rot(), rest.variants().get("eye_r")));
    }

    /** T-RIG-12: 자기는 sleep 표정에 깜빡임이 없고, 머리 오른쪽 위 캔버스 안에 Z 셋을 그린다. */
    @Test
    void tRig12Sleep() {
        PetRig rig = PetRig.of(PetKind.DOG, 1);
        PetRig.Part head = rig.byId.get("head_base");
        for (double t : new double[] {0, 1.3, 3.9}) {
            PetRigPaint.Look look = PetMoves.look(rig, Pose.SLEEP, t, true);
            assertEquals(List.of("closed", "closed", "smile_closed", 5.0), List.of(look.variants().get("eye_l"),
                    look.variants().get("eye_r"), look.variants().get("mouth"), look.moves().get("head_base").rot()));
            assertEquals(1, look.layers().size());
        }
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        PetMoves.zzz(im.createGraphics(), head, 1.3);
        Rectangle drawn = new Rectangle(-1, -1);
        for (int i = 0; i < 512 * 512; i++) {
            drawn.add((im.getRGB(i % 512, i / 512) >>> 24) > 0 ? new Rectangle(i % 512, i / 512, 1, 1) : drawn);
        }
        assertTrue(drawn.x > head.x() + head.w() / 2 && drawn.y >= 0 && drawn.getMaxY() < head.y() + head.h() / 2, drawn.toString());
    }

    /** T-RIG-13: 기지개 1.5초에 몸이 위로 1.06배, 머리가 위로 6, 눈은 감고 입(talk_o)을 1.6배로 벌린다. */
    @Test
    void tRig13Stretch() {
        PetRigPaint.Look look = PetMoves.look(PetRig.of(PetKind.CAT, 2), Pose.STRETCH, 1.5, true);
        assertEquals(1.06, look.moves().get("body_core").sy(), 1e-9);
        assertEquals(-6, look.moves().get("head_base").dy(), 1e-9);
        assertEquals(1.6, look.moves().get("mouth_talk_o").sx(), 1e-9);
        assertEquals(List.of("closed", "talk_o"), List.of(look.variants().get("eye_l"), look.variants().get("mouth")));
    }

    /** T-RIG-14: 밥 먹기는 머리가 18 내려가고 0.35초에는 22, 입이 오물거리며 밥그릇 아래 끝은 바닥보다 6 아래다. */
    @Test
    void tRig14Eat() {
        PetRig rig = PetRig.of(PetKind.DOG, 3);
        PetRigPaint.Look a = PetMoves.look(rig, Pose.EAT, 0, true);
        PetRigPaint.Look b = PetMoves.look(rig, Pose.EAT, 0.35, true);
        assertEquals(List.of(18.0, 22.0), List.of(a.moves().get("head_base").dy(), b.moves().get("head_base").dy()));
        assertEquals(List.of("smile_closed", "talk_o"), List.of(a.variants().get("mouth"), b.variants().get("mouth")));
        assertEquals(rig.groundY + 6, PetMoves.bowlBox(rig).getMaxY(), 1e-9);
        assertEquals(35, a.layers().get(0).z());
    }

    /**
     * T-RIG-15: 노래의 오른 앞발은 바깥으로 0도에서 8도 돌고 0에서 5 오르며, 앞발 바깥 아래 끝은 t=0.4에 상자 300에서 4픽셀 넘게 오르고,
     * 머리 오른쪽 위에 음표가 있다.
     */
    @Test
    void tRig15Sing() {
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                PetRig one = PetRig.of(kind, stage);
                for (double t = 0; t <= 0.8; t += 0.05) {
                    PetRig.Move paw = PetMoves.look(one, Pose.SING, t, true).moves().get("paw_r");
                    assertTrue(paw.rot() <= 0 && paw.rot() >= -8 && paw.dy() <= 0 && paw.dy() >= -5, t + " " + paw);
                }
                PetRig.Part p = one.byId.get("paw_r");
                double lift = map(at(one, Pose.SING, 0).get("paw_r"), p.x() + p.w(), p.y() + p.h()).getY()
                        - map(at(one, Pose.SING, 0.4).get("paw_r"), p.x() + p.w(), p.y() + p.h()).getY();
                assertTrue(lift * 300 / 512 > 4, one.name + " " + lift);
            }
        }
        PetRig rig = PetRig.of(PetKind.DOG, 2);
        assertEquals(List.of(-8.0, -5.0), List.of(PetMoves.look(rig, Pose.SING, 0.4, true).moves().get("paw_r").rot(),
                PetMoves.look(rig, Pose.SING, 0.4, true).moves().get("paw_r").dy()));
        assertEquals("head_base", PetMoves.look(rig, Pose.SING, 0, true).layers().get(0).parent());
    }

    /** T-FACE-8: 상황 표정은 얼굴만 바꾸고 자세의 움직임은 그대로다. 입 움직임은 입만 talk_o다. */
    @Test
    void tFace8PoseKeepsMoves() {
        PetRig rig = PetRig.of(PetKind.DOG, 3);
        PetRigPaint.Look worry = PetMoves.look(rig, Pose.EAT, PetFace.WORRY, true, 0.35, true);
        assertEquals(22, worry.moves().get("head_base").dy(), 1e-9);
        assertEquals("sad", worry.variants().get("eye_l"));
        assertEquals("talk_o", worry.variants().get("mouth"));
        assertEquals("smile_closed", PetMoves.look(rig, Pose.EAT, null, false, 0, true).variants().get("mouth"));
        assertEquals("talk_o", PetMoves.look(rig, Pose.EAT, null, false, 0.35, true).variants().get("mouth"));
    }

    /** T-FACE-10: 따라보기는 지금 얼굴 그대로 눈과 눈동자, 머리만 마우스 쪽으로 조금 옮긴다. */
    @Test
    void tFace10Gaze() {
        PetRig rig = PetRig.of(PetKind.CAT, 1);
        PetRigPaint.Look look = PetMoves.look(rig, Pose.SIT, PetFace.WORRY, false, 1, -1, 0, true);
        assertEquals(new PetRig.Move(4, 1, 1, 4, -3), look.moves().get("head_base"));
        assertEquals(new PetRig.Move(0, 1, 1, 6, -4), look.moves().get("eye_l_sad"));
        assertEquals(new PetRig.Move(0, 1, 1, 6, -4), look.moves().get("pupil_r"));
        assertEquals("sad", look.variants().get("eye_l"));
        assertEquals(PetMoves.look(rig, Pose.SIT, 0, true).moves().get("tail_1"), look.moves().get("tail_1"));
    }
}
