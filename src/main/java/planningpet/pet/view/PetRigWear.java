package planningpet.pet.view;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import planningpet.common.view.Images;
import planningpet.pet.model.WearId;

/**
 * 장신구 그림(D-125, design-system.md 6절 "장신구 그림")을 리그에 붙인다. 그림과 자리는 `wear/wear.json`이다. 장신구마다 펫 벌마다
 * 그림 층(파일, 부모 파츠, 캔버스 자리, z)이 있고, 층은 부모 파츠(머리나 몸)의 변환을 따라 고개를 기울이거나 숨쉬면 함께 움직인다.
 */
final class PetRigWear {
    /** 벌과 장신구마다 그림 층. 처음 그릴 때 읽어 앱이 끝날 때까지 둔다. */
    private static final Map<String, List<PetRig.Part>> PIECES = new HashMap<>();
    private static Map<String, Object> json;

    private PetRigWear() {
    }

    /** look에 입은 장신구를 더한다. 그림의 목걸이는 다른 목걸이 없이 기본 목걸이를 입었을 때만 보인다(D-124). null은 안 입음이다. */
    static PetRigPaint.Look dress(PetRigPaint.Look look, PetRig rig, Collection<WearId> wear) {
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
}
