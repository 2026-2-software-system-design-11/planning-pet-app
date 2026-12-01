package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;

/** 06 34번 리그 한 벌 읽기. */
class PetRigTest {
    /** T-RIG-1: 단계 0과 1은 lv1_3, 2는 lv4_6, 3과 4는 lv7_10이고 두 번째 읽기는 같은 것이다. 파츠 그림은 캔버스 자리의 2배 폭이다. */
    @Test
    void tRig1OneSetPerStage() {
        for (PetKind kind : PetKind.values()) {
            String k = kind == PetKind.CAT ? "cat" : "dog";
            assertEquals(List.of(k + "_lv1_3", k + "_lv1_3", k + "_lv4_6", k + "_lv7_10", k + "_lv7_10"),
                    List.of(0, 1, 2, 3, 4).stream().map(s -> PetRig.of(kind, s).name).toList());
            for (int stage = 1; stage <= 3; stage++) {
                assertSame(PetRig.of(kind, stage), PetRig.of(kind, stage));
                for (PetRig.Part p : PetRig.of(kind, stage).parts) {
                    assertEquals(Math.round(p.w() * 2), p.art().getWidth(), 1, p.id());
                }
            }
        }
    }

    /** T-RIG-7: 캔버스 한 칸이 0.3, 0.9, 1.5, 3 화면 픽셀이면 0.5, 1, 2(원본), 2(원본) 픽셀 사본이고 다시 만들지 않는다. */
    @Test
    void tRig7CopiesBySize() {
        PetRig rig = PetRig.of(PetKind.CAT, 1);
        PetRig.Part head = rig.parts.stream().filter(p -> p.id().equals("head_base")).findFirst().orElseThrow();
        assertEquals((head.art().getWidth() + 3) / 4, rig.art(head, 0.3).getWidth());
        assertEquals((head.art().getWidth() + 1) / 2, rig.art(head, 0.9).getWidth());
        assertSame(head.art(), rig.art(head, 1.5));
        assertSame(head.art(), rig.art(head, 3));
        assertSame(rig.art(head, 0.3), rig.art(head, 0.4));
    }

    /** 장신구 자리 여섯(hat, neck, back, held_l, held_r, bubble)을 읽는다. hat은 머리, neck과 back은 몸을 따른다. */
    @Test
    void anchors() {
        PetRig rig = PetRig.of(PetKind.CAT, 1);
        assertEquals(Set.of("hat", "neck", "back", "held_l", "held_r", "bubble"), rig.anchors.keySet());
        assertEquals(new PetRig.Anchor("head_base", 261, 230, 94, 72, -10.7, 55), rig.anchors.get("hat"));
        assertEquals(List.of("body_core", "body_core"), List.of(rig.anchors.get("neck").parent(), rig.anchors.get("back").parent()));
    }
}
