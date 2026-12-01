package planningpet.pet.view;

import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;

/**
 * 장신구 이슈(#741) 전까지 지금 장신구 그림(`PetPaintWear`)을 리그의 장신구 자리(anchors)에 붙인다(D-124, design-system.md 6절
 * "펫 그림"). 머리 장신구의 크기는 두 눈 사이를 옛 머리의 80으로 본 배율이다. 모자와 핀은 hat 자리, 안경은 두 눈 가운데(눈 위 z 62)에 두고 머리를 따른다.
 */
final class PetRigWear {
    private static final Set<WearId> TOP = Set.of(WearId.FLOWER_PIN, WearId.RIBBON_PIN, WearId.STRAW_HAT, WearId.BERET, WearId.CROWN);

    private PetRigWear() {
    }

    /** look에 입은 머리 장신구를 더한다. null은 안 입음이다. */
    static PetRigPaint.Look dress(PetRigPaint.Look look, PetRig rig, PetKind kind, Collection<WearId> wear) {
        Collection<WearId> on = wear == null ? Set.of() : wear;
        List<PetRigPaint.Layer> layers = new ArrayList<>(look.layers());
        PetRig.Part el = rig.byId.get("eye_l_smile");
        PetRig.Part er = rig.byId.get("eye_r_smile");
        double k = Math.hypot(er.px() - el.px(), er.py() - el.py()) / 80;
        if (on.contains(WearId.GLASSES)) {
            layers.add(new PetRigPaint.Layer(62, "head_base", g -> {
                g.translate((el.px() + er.px()) / 2, (el.py() + er.py()) / 2);
                g.rotate(Math.atan2(er.py() - el.py(), er.px() - el.px()));
                g.scale(k, k);
                g.translate(0, 3);
                painter(g, kind, Set.of(WearId.GLASSES)).headWear();
            }));
        }
        Set<WearId> top = on.stream().filter(TOP::contains).collect(Collectors.toSet());
        PetRig.Anchor hat = rig.anchors.get("hat");
        if (!top.isEmpty()) {
            layers.add(new PetRigPaint.Layer(hat.z(), hat.parent(), g -> {
                put(g, hat, k);
                g.translate(0, 62);
                painter(g, kind, top).headWear();
            }));
        }
        return new PetRigPaint.Look(look.moves(), look.variants(), look.collar(), layers);
    }

    /** 자리 a의 가운데로 옮겨 그 기울기로 돌리고 k배로 키운다. */
    static void put(Graphics2D g, PetRig.Anchor a, double k) {
        g.translate(a.x(), a.y());
        g.rotate(Math.toRadians(a.rot()));
        g.scale(k, k);
    }

    private static PetPaintHead painter(Graphics2D g, PetKind kind, Set<WearId> wear) {
        PetPaintBase.hints(g);
        return new PetPaintHead(g, kind, wear, 0);
    }
}
