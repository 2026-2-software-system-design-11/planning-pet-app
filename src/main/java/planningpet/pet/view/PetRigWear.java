package planningpet.pet.view;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import planningpet.common.view.Images;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;

/**
 * 장신구 그림(D-125, design-system.md 6절 "장신구 그림")을 리그에 붙인다. 그림과 자리는 `wear/wear.json`이다. 장신구마다 펫 벌마다
 * 그림 층(파일, 부모 파츠, 캔버스 자리, z)이 있고, 층은 부모 파츠(머리나 몸)의 변환을 따라 고개를 기울이거나 숨쉬면 함께 움직인다.
 */
final class PetRigWear {
    private static final Set<WearId> TOP = Set.of(WearId.FLOWER_PIN, WearId.RIBBON_PIN, WearId.STRAW_HAT, WearId.BERET, WearId.CROWN);
    private static final Set<WearId> NECK = Set.of(WearId.RIBBON_NECKLACE, WearId.STAR_NECKLACE, WearId.CROWN_NECKLACE, WearId.SCARF,
            WearId.CAPE);
    /** 몸 그림마다 만들어 둔 조끼. */
    private static final Map<PetRig.Part, BufferedImage> VESTS = Collections.synchronizedMap(new IdentityHashMap<>());
    /** 벌과 장신구마다 그림 층. 처음 그릴 때 읽어 앱이 끝날 때까지 둔다. */
    private static final Map<String, List<PetRig.Part>> PIECES = new HashMap<>();
    private static Map<String, Object> json;

    private PetRigWear() {
    }

    /** look에 입은 장신구를 더한다. 그림의 목걸이는 다른 목걸이 없이 기본 목걸이를 입었을 때만 보인다(D-124). null은 안 입음이다. */
    static PetRigPaint.Look dress(PetRigPaint.Look look, PetRig rig, PetKind kind, Collection<WearId> wear) {
        Collection<WearId> on = wear == null ? Set.of() : wear;
        boolean basic = on.contains(WearId.BASIC_NECKLACE) && on.stream().noneMatch(w -> w != WearId.BASIC_NECKLACE
                && w.name().endsWith("_NECKLACE"));
        List<PetRigPaint.Layer> layers = new ArrayList<>(look.layers());
        for (WearId w : on) {
            for (PetRig.Part p : pieces(rig, w)) {
                layers.add(new PetRigPaint.Layer(p.z(), p.parent(), g -> PetRigPaint.draw(g, rig, p)));
            }
        }
        return new PetRigPaint.Look(look.moves(), look.variants(), basic, layers);
    }

    /** 벌 rig에 입힌 장신구 w의 그림 층(wear.json의 layers 차례). 기본 목걸이는 그림에 그려진 목걸이라 층이 없다. */
    static List<PetRig.Part> pieces(PetRig rig, WearId w) {
        synchronized (PIECES) {
            return PIECES.computeIfAbsent(rig.name + " " + w, k -> {
                List<PetRig.Part> out = new ArrayList<>();
                for (Object o : (List<?>) item(rig, w).get("layers")) {
                    out.add(PetRig.part(w + " " + PetRig.map(o).get("file"), "wear/" + PetRig.map(o).get("file"), PetRig.map(o)));
                }
                return out;
            });
        }
    }

    /** wear.json에서 벌 rig에 입힐 장신구 w(열쇠는 `Images.wearName`). 처음 부를 때 한 번 읽는다. */
    static Map<String, Object> item(PetRig rig, WearId w) {
        synchronized (PIECES) {
            json = json != null ? json
                    : PetRig.map(RigJson.parse(PetRig.read("wear/wear.json", in -> new String(in.readAllBytes(), StandardCharsets.UTF_8))));
        }
        Map<String, Object> items = PetRig.map(json.get("items"));
        return PetRig.map(PetRig.map(PetRig.map(items.get(Images.wearName(w))).get("pets")).get(rig.name));
    }

    /**
     * 조끼: neck 자리 아래부터 바닥까지의 0.6을 민트로 칠하되 몸 그림의 칠한 곳 안에만 두고, 짙은 아랫단과 금색 단추 둘을 단다.
     * 몸 그림마다 한 번 만들어 둔다.
     */
    static void vest(Graphics2D g, PetRig.Part body, PetRig.Anchor neck, double groundY) {
        double top = neck.y() + neck.h() * 0.2;
        double bottom = neck.y() + (groundY - neck.y()) * 0.6;
        BufferedImage art = body.art();
        BufferedImage m = VESTS.computeIfAbsent(body, b -> {
            BufferedImage im = new BufferedImage(art.getWidth(), art.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D mg = im.createGraphics();
            mg.scale(art.getWidth() / b.w(), art.getHeight() / b.h());
            mg.translate(-b.x(), -b.y());
            mg.setColor(PetPaintBase.MINT);
            mg.fill(new Rectangle2D.Double(b.x(), top, b.w(), bottom - top));
            mg.setColor(PetPaintBase.MINT_SHADE);
            mg.fill(new Rectangle2D.Double(b.x(), bottom - 6, b.w(), 6));
            mg.setTransform(new AffineTransform());
            mg.setComposite(AlphaComposite.DstIn);
            mg.drawImage(art, 0, 0, null);
            mg.dispose();
            return im;
        });
        g.drawImage(m, new AffineTransform(body.w() / art.getWidth(), 0, 0, body.h() / art.getHeight(), body.x(), body.y()), null);
        PetPaintBase.hints(g);
        for (double y : new double[] {top + (bottom - top) * 0.35, top + (bottom - top) * 0.7}) {
            g.setColor(PetPaintBase.GOLD);
            g.fill(new Ellipse2D.Double(neck.x() - 4, y - 4, 8, 8));
        }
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
