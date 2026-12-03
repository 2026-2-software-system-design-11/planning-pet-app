package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;
import planningpet.pet.model.WearId;

/** 06 34번 장신구 그림을 리그에 붙이기(D-125). */
class PetRigWearTest {
    private static final List<PetRig> RIGS = List.of(PetRig.of(PetKind.CAT, 1), PetRig.of(PetKind.CAT, 2), PetRig.of(PetKind.CAT, 3),
            PetRig.of(PetKind.DOG, 1), PetRig.of(PetKind.DOG, 2), PetRig.of(PetKind.DOG, 3));

    /** 캔버스 그대로(512) 그린 그림. */
    static BufferedImage paint(PetRig rig, PetRigPaint.Look look) {
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        PetRigPaint.paint(im.createGraphics(), rig, look, rig.footX, rig.groundY, 512);
        return im;
    }

    /** 장신구 wear를 입힌 그림과 안 입힌 그림에서 다른 픽셀의 {수, 가운데 x, 가운데 y}. */
    static double[] worn(PetRig rig, Map<String, PetRig.Move> moves, WearId wear) {
        PetRigPaint.Look bare = new PetRigPaint.Look(moves, Map.of(), true, List.of());
        BufferedImage a = paint(rig, PetRigWear.dress(bare, rig, Set.of(WearId.BASIC_NECKLACE)));
        BufferedImage b = paint(rig, PetRigWear.dress(bare, rig, Set.of(WearId.BASIC_NECKLACE, wear)));
        double[] out = new double[3];
        for (int i = 0; i < 512 * 512; i++) {
            if (a.getRGB(i % 512, i / 512) != b.getRGB(i % 512, i / 512)) {
                out[0]++;
                out[1] += i % 512;
                out[2] += i / 512;
            }
        }
        return new double[] {out[0], out[1] / out[0], out[2] / out[0]};
    }

    /** T-RIG-20: 머리를 10도 기울이면 밀짚모자가, 몸이 1.035배 숨쉬면 스카프가 부모 파츠의 변환대로 옮겨진 곳에서 12 안이다. */
    @Test
    void tRig20FollowsParent() {
        for (PetRig rig : RIGS) {
            Map<String, PetRig.Move> tilt = Map.of("head_base", new PetRig.Move(10, 1, 1, 0, 0));
            Map<String, PetRig.Move> breath = new HashMap<>();
            PetMoves.breathe(rig, breath, 1.035);
            for (var c : List.of(Map.entry(WearId.STRAW_HAT, tilt), Map.entry(WearId.SCARF, breath))) {
                String parent = PetRigWear.pieces(rig, c.getKey()).get(0).parent();
                double[] still = worn(rig, Map.of(), c.getKey());
                double[] moved = worn(rig, c.getValue(), c.getKey());
                Point2D want = PetRigPaint.transforms(rig, c.getValue()).get(parent).transform(new Point2D.Double(still[1], still[2]), null);
                assertTrue(moved[0] > 500, rig.name + " " + c.getKey());
                assertEquals(0, want.distance(moved[1], moved[2]), 12, rig.name + " " + c.getKey());
            }
        }
    }

    /** T-RIG-21: 리본 목걸이를 입으면 몸에 붙은 그 그림 층만 더하고 그림의 반다나는 숨는다. 안 입으면 아무 목걸이도 없다. */
    @Test
    void tRig21OtherNecklaceOnly() {
        PetRig rig = PetRig.of(PetKind.DOG, 3);
        PetRigPaint.Look base = new PetRigPaint.Look(Map.of(), Map.of(), true, List.of());
        PetRigPaint.Look ribbon = PetRigWear.dress(base, rig, Set.of(WearId.RIBBON_NECKLACE));
        assertEquals(List.of("body_core"), ribbon.layers().stream().map(PetRigPaint.Layer::parent).toList());
        for (PetRigPaint.Look look : List.of(ribbon, PetRigWear.dress(base, rig, null))) {
            assertFalse(look.collar());
            assertTrue(PetRigPaint.shown(rig, look).stream().noneMatch(p -> p.neck()));
        }
        assertEquals(0, PetRigWear.dress(base, rig, null).layers().size());
    }

    /**
     * T-RIG-21, T-RIG-22의 wear.json: 다른 목걸이마다 숨기라는 파츠는 벌마다 그림의 neck 파츠와 같고, 기본 목걸이는 그림 층이 없다. 층의
     * 부모는 머리나 몸이고 망토 뒤판은 몸보다 먼저 그린다.
     */
    @Test
    void tRig21WearJson() {
        for (PetRig rig : RIGS) {
            assertEquals(List.of(), PetRigWear.pieces(rig, WearId.BASIC_NECKLACE));
            Set<String> neck = rig.parts.stream().filter(PetRig.Part::neck).map(PetRig.Part::id).collect(Collectors.toSet());
            for (WearId w : List.of(WearId.RIBBON_NECKLACE, WearId.STAR_NECKLACE, WearId.CROWN_NECKLACE)) {
                assertEquals(neck, Set.copyOf((List<?>) PetRigWear.item(rig, w).get("hideParts")), rig.name + " " + w);
            }
            for (WearId w : WearId.values()) {
                assertTrue(PetRigWear.pieces(rig, w).stream().allMatch(p -> Set.of("head_base", "body_core").contains(p.parent())));
            }
            assertTrue(PetRigWear.pieces(rig, WearId.CAPE).get(0).z() < rig.byId.get("body_core").z());
        }
    }

    /**
     * T-RIG-22: 여섯 벌, 장신구 열둘(기본 목걸이 빼고), 자세 다섯(t=0.4)에서 장신구가 상자 200에서 100픽셀 넘게 보이고(밥 먹기는 숙인 머리가
     * 목을 가려 30), 망토는 500픽셀 넘게 보인다.
     */
    @Test
    void tRig22SeenInEveryPose() {
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                PetRig rig = PetRig.of(kind, stage);
                for (WearId w : WearId.values()) {
                    for (Pose pose : w == WearId.BASIC_NECKLACE ? new Pose[0] : Pose.values()) {
                        Set<WearId> base = w.name().endsWith("_NECKLACE") ? Set.of() : Set.of(WearId.BASIC_NECKLACE);
                        int[] a = box200(kind, stage, pose, base);
                        int[] b = box200(kind, stage, pose, w.name().endsWith("_NECKLACE") ? Set.of(w) : Set.of(WearId.BASIC_NECKLACE, w));
                        int seen = 0;
                        for (int i = 0; i < a.length; i++) {
                            seen += a[i] == b[i] ? 0 : 1;
                        }
                        int least = w == WearId.CAPE ? 500 : pose == Pose.EAT ? 30 : 100;
                        assertTrue(seen > least, rig.name + " " + w + " " + pose + " " + seen);
                    }
                }
            }
        }
    }

    private static int[] box200(PetKind kind, int stage, Pose pose, Set<WearId> wear) {
        BufferedImage im = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        PetRigArt.drawAt(im.createGraphics(), kind, stage, pose, wear, 0.4, 99, 100, 190, 200);
        return im.getRGB(0, 0, 200, 200, null, 0, 200);
    }
}
