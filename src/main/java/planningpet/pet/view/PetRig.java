package planningpet.pet.view;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.imageio.ImageIO;
import planningpet.pet.model.PetKind;

/**
 * 펫 그림 리그 한 벌(D-124, design-system.md 6절 "펫 그림"): 종류와 모습 단계(D-20)마다 parts.json과 잘라 둔 파츠 그림이다. 좌표는
 * 한 변 512 캔버스이고 그림은 그 2배다. 한 벌은 처음 부를 때 한 번 읽어 앱이 끝날 때까지 둔다.
 */
final class PetRig {
    /** 파츠 하나. 자리와 회전 중심은 캔버스 좌표다. group이 있으면 같은 group에서 variant 하나만 보인다. neck은 기본 목걸이 그림이다. */
    record Part(String id, BufferedImage art, double x, double y, double w, double h, double px, double py, int z, String parent,
            boolean shown, String group, String variant, boolean neck) { }

    /** 파츠 하나의 움직임: 회전 중심을 기준으로 rot도 돌리고 sx, sy배 늘인 뒤 dx, dy 옮긴다. */
    record Move(double rot, double sx, double sy, double dx, double dy) {
        static final Move NONE = new Move(0, 1, 1, 0, 0);
    }

    /** 표정(emotions) 하나: 갈래마다 보일 variant와 파츠 움직임. */
    record Face(Map<String, String> variants, Map<String, Move> moves) { }

    /** 장신구 자리(anchors) 하나: 부모 파츠, 가운데 (x, y), 폭과 높이, 기울기(도), 그리는 차례 z. */
    record Anchor(String parent, double x, double y, double w, double h, double rot, int z) { }

    private static final Map<String, PetRig> CACHE = new HashMap<>();
    /** z 차례(같으면 파일 차례)의 파츠. */
    final List<Part> parts = new ArrayList<>();
    final Map<String, Part> byId = new HashMap<>();
    final Map<String, Face> faces = new HashMap<>();
    final Map<String, Anchor> anchors = new HashMap<>();
    final String name;
    /**
     * 바닥 y와 발 가운데 x. 발 가운데는 두 앞발(paw_l, paw_r) 자리의 가운데다. parts.json의 centerX는 앞발 가운데와 17~50 달라
     * 쓰지 않는다(단계가 바뀌면 같은 자리의 발이 옆으로 옮겨 보인다).
     */
    final double groundY;
    final double footX;
    /** 파츠 그림의 크기별 사본(캔버스 한 칸에 2, 1, 0.5, 0.25픽셀). 0번은 원본이고 나머지는 처음 필요할 때 반씩 줄여 만든다. */
    private final Map<Part, BufferedImage[]> copies = new IdentityHashMap<>();

    private PetRig(String name, Map<String, Object> json) {
        this.name = name;
        groundY = num(map(json.get("canvas")), "groundY", 0);
        for (Object o : (List<?>) json.get("parts")) {
            parts.add(part((String) map(o).get("id"), "pets/" + name + "/" + map(o).get("file"), map(o)));
        }
        parts.sort(Comparator.comparingInt(Part::z));
        parts.forEach(p -> byId.put(p.id(), p));
        footX = (byId.get("paw_l").x() + byId.get("paw_l").w() / 2 + byId.get("paw_r").x() + byId.get("paw_r").w() / 2) / 2;
        map(json.get("emotions")).forEach((k, v) -> {
            Map<String, String> variants = new HashMap<>();
            map(map(v).get("variants")).forEach((group, variant) -> variants.put(group, (String) variant));
            Map<String, Move> moves = new HashMap<>();
            map(map(v).get("pose")).forEach((id, o) -> moves.put(id, new Move(num(map(o), "rot", 0), num(map(o), "sx", 1),
                    num(map(o), "sy", 1), num(map(o), "dx", 0), num(map(o), "dy", 0))));
            faces.put(k, new Face(variants, moves));
        });
        map(json.get("anchors")).forEach((k, v) -> anchors.put(k, new Anchor((String) map(v).get("parent"), num(map(v), "x"),
                num(map(v), "y"), num(map(v), "width"), num(map(v), "height"), num(map(v), "rotationDeg"), (int) num(map(v), "z"))));
    }

    /** parts.json의 파츠나 wear.json의 그림 층 p 하나. file은 images 안 경로다. */
    static Part part(String id, String file, Map<String, Object> p) {
        List<?> pivot = (List<?>) p.get("pivot");
        return new Part(id, read(file, ImageIO::read), num(p, "x"), num(p, "y"), num(p, "w"), num(p, "h"), (Double) pivot.get(0),
                (Double) pivot.get(1), (int) num(p, "z"), (String) p.get("parent"), Boolean.TRUE.equals(p.get("defaultVisible")),
                (String) p.get("group"), (String) p.get("variant"), "neck".equals(p.get("replaceableSlot")));
    }

    /** 종류와 모습 단계의 한 벌. 단계 1 이하는 레벨 1~3, 2는 4~6, 3 이상은 7~10의 그림이다. */
    static PetRig of(PetKind kind, int stage) {
        String name = (kind == PetKind.CAT ? "cat" : "dog") + (stage <= 1 ? "_lv1_3" : stage == 2 ? "_lv4_6" : "_lv7_10");
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(name, n -> new PetRig(n,
                    map(RigJson.parse(read("pets/" + n + "/parts.json", in -> new String(in.readAllBytes(), StandardCharsets.UTF_8))))));
        }
    }

    /** 캔버스 한 칸이 화면 perUnit픽셀일 때 쓸 사본: perUnit보다 크거나 같은 가장 작은 사본(2를 넘으면 원본)이다. */
    BufferedImage art(Part p, double perUnit) {
        int level = 0;
        while (level < 3 && 1 / Math.pow(2, level) >= perUnit) {
            level++;
        }
        synchronized (copies) {
            BufferedImage[] c = copies.computeIfAbsent(p, k -> new BufferedImage[] {k.art(), null, null, null});
            for (int i = 1; i <= level; i++) {
                c[i] = c[i] != null ? c[i] : half(c[i - 1]);
            }
            return c[level];
        }
    }

    private static BufferedImage half(BufferedImage im) {
        BufferedImage out = new BufferedImage((im.getWidth() + 1) / 2, (im.getHeight() + 1) / 2, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(im, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }

    static double num(Map<String, Object> m, String key) {
        return num(m, key, 0);
    }

    static double num(Map<String, Object> m, String key, double absent) {
        return m.get(key) instanceof Double d ? d : absent;
    }

    /** images 안의 리그나 장신구 파일 하나. 없거나 읽지 못하면 앱 묶음이 깨진 것이라 IllegalStateException이다. */
    static <T> T read(String file, Reader<T> reader) {
        try (InputStream in = PetRig.class.getResourceAsStream("/planningpet/images/" + file)) {
            return reader.read(Objects.requireNonNull(in));
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("펫 그림을 읽지 못함: " + file, e);
        }
    }

    interface Reader<T> {
        T read(InputStream in) throws IOException;
    }
}
