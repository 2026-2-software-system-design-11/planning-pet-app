package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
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
}
