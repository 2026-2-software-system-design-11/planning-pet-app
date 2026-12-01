package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.WearId;

/** 펫 칩과 펫 탭 얼굴의 목 둘레(D-120). 번호는 docs/porting/pet-art.md 8.2절. 기준 그림과 맞추지 않고 장신구 색 픽셀을 센다. */
class PetArtBustTest {
    static long count(BufferedImage img, Color c) {
        return Arrays.stream(Snap.pixels(img)).filter(p -> p == c.getRGB()).count();
    }

    /** 칠한 픽셀이 있는 맨 아래 줄. */
    static int bottom(BufferedImage img) {
        return IntStream.range(0, img.getHeight()).filter(y -> IntStream.range(0, img.getWidth())
                .anyMatch(x -> img.getRGB(x, y) >>> 24 > 0)).max().orElse(-1);
    }

    @Test
    void eEvery3FaceShowsNeckWear() {
        for (PetKind kind : PetKind.values()) {
            BufferedImage bare = PetArt.face(kind, Set.of());
            BufferedImage collar = PetArt.face(kind, Set.of(WearId.BASIC_NECKLACE));
            BufferedImage scarf = PetArt.face(kind, Set.of(WearId.SCARF));
            assertEquals(0, count(bare, PetPaintBase.TEAL) + count(bare, PetPaintBase.RED), kind + " 장신구 없음");
            assertTrue(count(collar, PetPaintBase.TEAL) > 0, kind + " 기본 목걸이 띠");
            assertTrue(count(scarf, PetPaintBase.RED) > 0, kind + " 스카프");
            assertTrue(bottom(scarf) < 95, kind + " 스카프 끝이 그림 아래에서 잘림: " + bottom(scarf));
            assertTrue(bottom(bare) < bottom(collar), kind + " 목걸이는 턱 아래에 보인다");
        }
    }

    @Test
    void eEvery3FaceAloneHasNoNeck() {
        BufferedImage face = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        PetArt.drawFace(face.createGraphics(), PetKind.CAT, Set.of(WearId.BASIC_NECKLACE, WearId.SCARF), 100, 100, 112);
        assertEquals(0, count(face, PetPaintBase.TEAL) + count(face, PetPaintBase.RED), "로고와 같은 얼굴은 목 둘레가 없다");
    }
}
