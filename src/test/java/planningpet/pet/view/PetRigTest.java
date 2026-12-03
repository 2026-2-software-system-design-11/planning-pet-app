package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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

    /**
     * T-RIG-16: 파츠마다 칠한(알파 128 이상) 화소 수가 기준표 `rig-paint.txt`(지금 넣은 그림의 값, 한 벌 한 줄)의 80% 아래로 줄지
     * 않고 파츠 목록이 같다. 실패하면 벌, 파츠, 지금 값, 기준 값, 비율을 보인다. 그림을 바꿔 넣을 때 파츠 일부가 지워지는 일
     * (#748 QA D1)을 잡는다.
     */
    @Test
    void tRig16PaintKept() throws IOException {
        List<String> table = new String(PetRigTest.class.getResourceAsStream("rig-paint.txt").readAllBytes(),
                StandardCharsets.UTF_8).lines().toList();
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                PetRig rig = PetRig.of(kind, stage);
                Map<String, Integer> want = Arrays.stream(table.stream().filter(l -> l.startsWith(rig.name + " ")).findFirst()
                        .orElseThrow().split(" ")).skip(1).map(e -> e.split("="))
                        .collect(Collectors.toMap(e -> e[0], e -> Integer.parseInt(e[1])));
                assertEquals(want.keySet(), rig.byId.keySet(), rig.name);
                rig.parts.forEach(p -> assertTrue(painted(p.art()) >= want.get(p.id()) * 0.8,
                        String.format("%s %s 지금 %d / 기준 %d = %.3f", rig.name, p.id(), painted(p.art()), want.get(p.id()),
                                painted(p.art()) / (double) want.get(p.id()))));
            }
        }
    }

    private static long painted(BufferedImage im) {
        return Arrays.stream(im.getRGB(0, 0, im.getWidth(), im.getHeight(), null, 0, im.getWidth())).filter(c -> c >>> 24 >= 128).count();
    }
}
