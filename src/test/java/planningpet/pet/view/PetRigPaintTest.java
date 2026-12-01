package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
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
                ids(PetRig.of(PetKind.CAT, 1), new PetRigPaint.Look(Map.of(), Map.of(), true, List.of())));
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

    @Test
    void tRig5OneVariantPerGroup() {
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                PetRig rig = PetRig.of(kind, stage);
                List<String> happy = ids(rig, PetRigPaint.look(rig, "happy_default", true));
                List<String> sleep = ids(rig, PetRigPaint.look(rig, "sleep", true));
                for (String g : List.of("eye_l_", "eye_r_", "mouth_")) {
                    assertEquals(1, happy.stream().filter(id -> id.startsWith(g)).count(), rig.name + g);
                    assertEquals(1, sleep.stream().filter(id -> id.startsWith(g)).count(), rig.name + g);
                }
                assertTrue(happy.containsAll(List.of("eye_l_smile", "eye_r_smile", "mouth_happy_open")), rig.name);
                assertTrue(sleep.containsAll(List.of("eye_l_closed", "eye_r_closed", "mouth_smile_closed")), rig.name);
                assertEquals(kind == PetKind.CAT ? -6 : 5, rig.faces.get("sleep").moves().get("head_base").rot());
            }
        }
    }

    @Test
    void tRig6DrawnCollarIsBasicNecklace() {
        PetRig cat = PetRig.of(PetKind.CAT, 3);
        PetRig dog = PetRig.of(PetKind.DOG, 2);
        assertTrue(ids(cat, PetRigPaint.look(cat, "happy_default", true)).containsAll(List.of("collar", "collar_charm")));
        assertTrue(ids(dog, PetRigPaint.look(dog, "happy_default", true)).containsAll(List.of("collar", "scarf_tail")));
        for (PetRig rig : List.of(cat, dog)) {
            assertTrue(ids(rig, PetRigPaint.look(rig, "happy_default", false)).stream().noneMatch(id -> id.startsWith("collar")
                    || id.equals("scarf_tail")), rig.name);
        }
    }

    /** T-RIG-8: 상자 256, 발 (200, 300)에 그리면 반 넘게 칠한 아래 끝이 바닥에서 2 안, 두 앞발 가운데가 x 200이고 부르는 쪽 상태는 그대로다. */
    @Test
    void tRig8FeetOnGround() {
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                BufferedImage im = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = im.createGraphics();
                g.setColor(Color.RED);
                g.clipRect(0, 0, 399, 399);
                PetRig rig = PetRig.of(kind, stage);
                PetRigPaint.paint(g, rig, PetRigPaint.look(rig, "happy_default", true), 200, 300, 256);
                assertEquals(List.of(Color.RED, new AffineTransform(), new Rectangle(0, 0, 399, 399)),
                        List.of(g.getColor(), g.getTransform(), g.getClipBounds()));
                int bottom = 0;
                for (int i = 0; i < 400 * 400; i++) {
                    bottom = (im.getRGB(i % 400, i / 400) >>> 24) >= 128 ? i / 400 : bottom;
                }
                assertEquals(300, bottom, 2, rig.name);
                PetRig.Part l = rig.byId.get("paw_l");
                PetRig.Part r = rig.byId.get("paw_r");
                assertEquals(200, 200 + ((l.x() + l.w() / 2 + r.x() + r.w() / 2) / 2 - rig.footX) / 2, 1, rig.name);
            }
        }
    }

    /** 끼워 그리는 것은 z가 작은 파츠 뒤, 큰 파츠 앞에 부모 파츠의 변환으로 그린다(z 49는 귀 위, 머리 아래). */
    @Test
    void tRig3LayersBetweenParts() {
        PetRig rig = PetRig.of(PetKind.CAT, 1);
        PetRig.Part head = rig.byId.get("head_base");
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        PetRigPaint.paint(im.createGraphics(), rig, new PetRigPaint.Look(Map.of("head_base", new PetRig.Move(10, 1, 1, 0, 0)), Map.of(),
                true, List.of(new PetRigPaint.Layer(49, "head_base", g -> {
                    g.setColor(Color.GREEN);
                    g.fill(new Rectangle(0, 0, 512, (int) head.py()));
                }))), rig.footX, rig.groundY, 512);
        assertEquals(Color.GREEN.getRGB(), im.getRGB(10, (int) head.py() - 60), "머리를 따라 10도 돈 아래 변 위");
        assertEquals(0, im.getRGB(10, (int) head.py() - 5), "돈 아래 변 아래");
        assertTrue(im.getRGB(260, 320) != Color.GREEN.getRGB(), "머리(z 50)가 덮음");
    }
}
