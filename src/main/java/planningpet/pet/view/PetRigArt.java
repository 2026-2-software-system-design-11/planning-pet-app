package planningpet.pet.view;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;
import planningpet.pet.model.WearId;

/**
 * 펫 그림의 입구(06 34번, D-124): 수채화 파츠 그림(리그)을 모습 단계, 자세, 입은 장신구, 움직임 시각으로 그린다. 상자 한 변 size가
 * 캔버스 512이고 (x, ground)가 두 앞발 가운데와 바닥이다. 앱 로고와 아이콘은 옛 도형 그림(`PetArt`)이다.
 */
public final class PetRigArt {
    private static final Map<String, Double> HEIGHTS = new ConcurrentHashMap<>();
    private PetRigArt() {
    }

    /**
     * 자세 pose로 그린다. t는 움직임 시각(초, 움직임 줄이기이면 0), since는 고른 뒤 지난 초로 0.35초 동안 0.9배에서 살짝 넘치며 제
     * 크기로 튄다(고르지 않았으면 큰 값). wear가 null이면 안 입음이다. 부르는 쪽의 그래픽 상태는 바꾸지 않는다.
     */
    public static void drawAt(Graphics2D g, PetKind kind, int stage, Pose pose, Collection<WearId> wear, double t, double since,
            double x, double ground, double size) {
        drawAt(g, kind, stage, pose, wear, t, since, x, ground, size, null, false);
    }

    /** 상황 표정 face(06 35번, null이면 자세의 얼굴)와 입 talk(talk_o)를 얹어 그린다(D-127). */
    public static void drawAt(Graphics2D g, PetKind kind, int stage, Pose pose, Collection<WearId> wear, double t, double since,
            double x, double ground, double size, String face, boolean talk) {
        drawAt(g, kind, stage, pose, wear, t, since, x, ground, size, face, talk, 0, 0);
    }

    /** 따라보기 방향 (lookX, lookY)(길이 1까지, D-127 (8))도 얹어 그린다. */
    public static void drawAt(Graphics2D g, PetKind kind, int stage, Pose pose, Collection<WearId> wear, double t, double since,
            double x, double ground, double size, String face, boolean talk, double lookX, double lookY) {
        PetRig rig = PetRig.of(kind, stage);
        double pop = since < 0.35 ? 0.9 + 0.1 * PetPaintBase.easeOutBack(since / 0.35) : 1.0;
        PetRigPaint.paint(g, rig, PetRigWear.dress(PetMoves.look(rig, pose, face, talk, lookX, lookY, t, true), rig, wear), x, ground, size * pop);
    }

    /** (x, ground)에 상자 size로 그린 펫의 머리 회전 중심(화면 좌표). 따라보기 방향을 잰다. */
    public static Point2D headAt(PetKind kind, int stage, double x, double ground, double size) {
        PetRig rig = PetRig.of(kind, stage);
        PetRig.Part head = rig.byId.get("head_base");
        return new Point2D.Double(x + (head.px() - rig.footX) * size / 512, ground + (head.py() - rig.groundY) * size / 512);
    }

    /**
     * t=0 파츠 그림(Z, 음표, 밥그릇, 장신구 빼고)의 반 넘게 칠한 위 끝이 바닥에서 상자 몇 배 위인지. 하트, 강조선, 생각 점 자리에 쓴다. 한 번 재 둔다.
     */
    public static double heightRatio(PetKind kind, int stage, Pose pose) {
        PetRig rig = PetRig.of(kind, stage);
        return HEIGHTS.computeIfAbsent(rig.name + " " + pose, k -> {
            PetRigPaint.Look look = PetMoves.look(rig, pose, 0, true);
            BufferedImage im = new BufferedImage(600, 600, BufferedImage.TYPE_INT_ARGB);
            PetRigPaint.paint(im.createGraphics(), rig, new PetRigPaint.Look(look.moves(), look.variants(), true, List.of()), 300, 560, 512);
            int top = IntStream.range(0, 600 * 600).filter(i -> (im.getRGB(i % 600, i / 600) >>> 24) >= 128).findFirst().orElse(560 * 600);
            return (560 - top / 600) / 512.0;
        });
    }

    /** 앉은 그림의 높이가 상자의 sit배가 되게 상자에 곱할 수. 홈 카드(D-93)와 고르기, 데려오기 창이 쓴다. */
    public static double sitScale(PetKind kind, int stage, double sit) {
        return sit / heightRatio(kind, stage, Pose.SIT);
    }

    /** 고르기 카드와 데려오기 창의 1단계 앉은 높이(상자의 배): 고양이 0.88, 강아지 0.77로 리그 전 그림과 같은 자리다. */
    public static double pickHeight(PetKind kind) {
        return kind == PetKind.CAT ? 0.88 : 0.77;
    }

    /** 홈 펫 카드의 단계별 상자 배율: 앉은 높이가 리그 전 카드와 같은 상자의 고양이 0.83, 0.85, 0.88배, 강아지 0.72, 0.75, 0.77배다. */
    public static double cardScale(PetKind kind, int stage) {
        return sitScale(kind, stage, (kind == PetKind.CAT ? 0.88 : 0.77) * (stage <= 1 ? 0.94 : stage == 2 ? 0.97 : 1.0));
    }

    /**
     * 펫 탭과 펫 칩의 얼굴 그림: 96x96 투명 그림에 앉은 펫(t=0)을 머리 위 끝부터 neck 자리 아래 끝까지 잘라 가운데에 맞춘다. 입은
     * 목걸이도 보인다(D-120).
     */
    public static BufferedImage face(PetKind kind, int stage, Collection<WearId> wear) {
        BufferedImage im = new BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        paintCrop(g, kind, stage, wear, true, new Rectangle2D.Double(4, 4, 88, 88));
        g.dispose();
        return im;
    }

    /** 머리 상자(머리와 귀)만 잘라 (cx, cy)를 가운데로 폭 size에 그린다. 통계 머리의 내다보는 고양이가 쓴다. */
    public static void drawFace(Graphics2D g, PetKind kind, int stage, Collection<WearId> wear, double cx, double cy, double size) {
        paintCrop(g, kind, stage, wear, false, new Rectangle2D.Double(cx - size / 2, cy - size / 2, size, size));
    }

    private static void paintCrop(Graphics2D g0, PetKind kind, int stage, Collection<WearId> wear, boolean neck, Rectangle2D into) {
        PetRig rig = PetRig.of(kind, stage);
        Rectangle2D crop = new Rectangle2D.Double();
        crop.setRect(box(rig.byId.get("head_base")));
        for (String id : Set.of("ear_l", "ear_r")) {
            crop.add(box(rig.byId.get(id)));
        }
        PetRig.Anchor n = rig.anchors.get("neck");
        if (neck) {
            crop.add(new Point2D.Double(n.x(), n.y() + n.h() / 2));
        }
        double k = Math.min(into.getWidth() / crop.getWidth(), into.getHeight() / crop.getHeight());
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(into);
        double size = 512 * k;
        double x = into.getCenterX() + (rig.footX - crop.getCenterX()) * k;
        double ground = into.getCenterY() + (rig.groundY - crop.getCenterY()) * k;
        drawAt(g, kind, stage, Pose.SIT, wear, 0, 99, x, ground, size);
        g.dispose();
    }

    private static Rectangle2D box(PetRig.Part p) {
        return new Rectangle2D.Double(p.x(), p.y(), p.w(), p.h());
    }
}
