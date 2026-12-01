package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;

/** 06 34번 장신구를 리그 자리에 붙이기. */
class PetRigWearTest {
    private static final List<PetRig> RIGS = List.of(PetRig.of(PetKind.CAT, 1), PetRig.of(PetKind.CAT, 2), PetRig.of(PetKind.CAT, 3),
            PetRig.of(PetKind.DOG, 1), PetRig.of(PetKind.DOG, 2), PetRig.of(PetKind.DOG, 3));

    /** 캔버스 그대로(512) 그려 색이 c인 픽셀의 {수, 가운데 x, 가운데 y}. */
    static double[] find(PetRig rig, PetRigPaint.Look look, Color c) {
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        PetRigPaint.paint(im.createGraphics(), rig, look, rig.footX, rig.groundY, 512);
        double[] out = new double[3];
        for (int i = 0; i < 512 * 512; i++) {
            if (im.getRGB(i % 512, i / 512) == c.getRGB()) {
                out[0]++;
                out[1] += i % 512;
                out[2] += i / 512;
            }
        }
        return new double[] {out[0], out[1] / out[0], out[2] / out[0]};
    }

    /** T-RIG-21: 리본 목걸이를 입으면 몸에 붙은 그 그림 층만 더하고 그림의 반다나는 숨는다. 안 입으면 아무 목걸이도 없다. */
    @Test
    void tRig21OtherNecklaceOnly() {
        PetRig rig = PetRig.of(PetKind.DOG, 3);
        PetRigPaint.Look base = new PetRigPaint.Look(Map.of(), Map.of(), true, List.of());
        PetRigPaint.Look ribbon = PetRigWear.dress(base, rig, PetKind.DOG, Set.of(WearId.RIBBON_NECKLACE));
        assertEquals(List.of("body_core"), ribbon.layers().stream().map(PetRigPaint.Layer::parent).toList());
        for (PetRigPaint.Look look : List.of(ribbon, PetRigWear.dress(base, rig, PetKind.DOG, null))) {
            assertFalse(look.collar());
            assertTrue(PetRigPaint.shown(rig, look).stream().noneMatch(p -> p.neck()));
        }
        assertEquals(0, PetRigWear.dress(base, rig, PetKind.DOG, null).layers().size());
    }

    /** 옛 조끼 칠하기: 조끼 색은 몸 그림의 칠한 곳 안에만 있다. */
    @Test
    void tRig22CapeAndVest() {
        PetRig rig = PetRig.of(PetKind.CAT, 2);
        PetRig.Part body = rig.byId.get("body_core");
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        PetRigWear.vest(im.createGraphics(), body, rig.anchors.get("neck"), rig.groundY);
        int vest = 0;
        int outside = 0;
        for (int i = 0; i < 512 * 512; i++) {
            if (im.getRGB(i % 512, i / 512) == PetPaintBase.MINT.getRGB()) {
                vest++;
                int ax = (int) ((i % 512 + 0.5 - body.x()) * 2);
                int ay = (int) ((i / 512 + 0.5 - body.y()) * 2);
                outside += ax < 0 || ay < 0 || ax >= body.art().getWidth() || ay >= body.art().getHeight()
                        || (body.art().getRGB(ax, ay) >>> 24) == 0 ? 1 : 0;
            }
        }
        assertTrue(vest > 2000 && outside == 0, vest + " " + outside);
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
}
