package planningpet.pet.view;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 리그 한 벌을 한 장면으로 겹쳐 그린다(design-system.md 6절 "펫 그림"). 파츠는 z 차례이고, 파츠의 변환은 부모의 변환 뒤에 자기
 * 움직임을 더한 것이라 머리를 기울이면 귀와 얼굴이 함께 기운다.
 */
final class PetRigPaint {
    /**
     * 한 장면. moves에 없는 파츠는 움직이지 않는다. variants에 없는 갈래(group)는 처음 보임을 따른다. collar가 거짓이면 그려진 기본
     * 목걸이(neck 자리 파츠)를 숨긴다(D-124). layers는 파츠 사이에 끼워 그리는 것(밥그릇, Z, 음표, 장신구)이다.
     */
    record Look(Map<String, PetRig.Move> moves, Map<String, String> variants, boolean collar, List<Layer> layers) { }

    /** 파츠 사이에 끼워 그리는 것. z가 같은 파츠 바로 뒤에 그리고, parent가 있으면 그 파츠의 변환을 따르는 캔버스 좌표로 그린다. */
    record Layer(int z, String parent, Consumer<Graphics2D> paint) { }

    private PetRigPaint() {
    }

    /** 표정 face의 갈래와 움직임으로 만든 장면. */
    static Look look(PetRig rig, String face, boolean collar) {
        PetRig.Face f = rig.faces.get(face);
        return new Look(f.moves(), f.variants(), collar, List.of());
    }

    /** 파츠마다 캔버스 좌표의 변환. */
    static Map<String, AffineTransform> transforms(PetRig rig, Map<String, PetRig.Move> moves) {
        Map<String, AffineTransform> out = new HashMap<>();
        rig.parts.forEach(p -> world(rig, p, moves, out));
        return out;
    }

    private static AffineTransform world(PetRig rig, PetRig.Part p, Map<String, PetRig.Move> moves, Map<String, AffineTransform> out) {
        AffineTransform t = out.get(p.id());
        if (t == null) {
            t = p.parent() == null ? new AffineTransform() : new AffineTransform(world(rig, rig.byId.get(p.parent()), moves, out));
            PetRig.Move m = moves.getOrDefault(p.id(), PetRig.Move.NONE);
            t.translate(p.px() + m.dx(), p.py() + m.dy());
            t.rotate(Math.toRadians(m.rot()));
            t.scale(m.sx(), m.sy());
            t.translate(-p.px(), -p.py());
            out.put(p.id(), t);
        }
        return t;
    }

    /** 이 장면에서 보이는 파츠(z 차례). 갈래는 고른 variant 하나만, 기본 목걸이 그림은 collar일 때만 보인다. */
    static List<PetRig.Part> shown(PetRig rig, Look look) {
        return rig.parts.stream().filter(p -> p.group() != null && look.variants().containsKey(p.group())
                ? p.variant().equals(look.variants().get(p.group())) : p.shown() && (look.collar() || !p.neck())).toList();
    }

    /**
     * 캔버스의 발 가운데 (footX, groundY)를 (x, ground)에 놓고 캔버스 512를 size로 그린다. 부르는 쪽의 그래픽 상태(변환, 잘라 내기,
     * 색, 힌트)는 바꾸지 않는다.
     */
    static void paint(Graphics2D g0, PetRig rig, Look look, double x, double ground, double size) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.translate(x, ground);
        g.scale(size / 512, size / 512);
        g.translate(-rig.footX, -rig.groundY);
        Map<String, AffineTransform> world = transforms(rig, look.moves());
        List<Layer> layers = look.layers().stream().sorted(Comparator.comparingInt(Layer::z)).toList();
        int next = 0;
        for (PetRig.Part p : shown(rig, look)) {
            for (; next < layers.size() && layers.get(next).z() < p.z(); next++) {
                layer(g, layers.get(next), world);
            }
            Graphics2D pg = (Graphics2D) g.create();
            pg.transform(world.get(p.id()));
            draw(pg, rig, p);
            pg.dispose();
        }
        layers.subList(next, layers.size()).forEach(l -> layer(g, l, world));
        g.dispose();
    }

    /** 그림 p를 캔버스 좌표의 자리에 그린다. g의 변환으로 캔버스 한 칸이 차지하는 화면 픽셀에 맞는 사본을 쓴다(6절 "메모리"). */
    static void draw(Graphics2D g, PetRig rig, PetRig.Part p) {
        AffineTransform at = g.getTransform();
        BufferedImage art = rig.art(p, Math.sqrt(Math.abs(at.getDeterminant())));
        g.translate(p.x(), p.y());
        g.scale(p.w() / art.getWidth(), p.h() / art.getHeight());
        g.drawImage(art, 0, 0, null);
        g.setTransform(at);
    }

    private static void layer(Graphics2D g, Layer l, Map<String, AffineTransform> world) {
        Graphics2D lg = (Graphics2D) g.create();
        if (l.parent() != null) {
            lg.transform(world.get(l.parent()));
        }
        l.paint().accept(lg);
        lg.dispose();
    }
}
