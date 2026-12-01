package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;
import planningpet.pet.model.WearId;

/** 06 34번 펫 그림 입구. */
class PetRigArtTest {
    /** T-RIG-31: 앉은 높이 비율은 6절 값과 0.01 안이고, 다른 자세도 반 넘게 칠한 위 끝으로 잰다. */
    @Test
    void tRig31HeightRatio() {
        double[][] sit = {{0.57, 0.74, 0.81}, {0.51, 0.65, 0.80}};
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                assertEquals(sit[kind.ordinal()][stage - 1], PetRigArt.heightRatio(kind, stage, Pose.SIT), 0.01, kind + " " + stage);
                for (Pose pose : Pose.values()) {
                    assertTrue(PetRigArt.heightRatio(kind, stage, pose) > 0.45, kind + " " + stage + " " + pose);
                }
            }
        }
        assertTrue(PetRigArt.heightRatio(PetKind.CAT, 2, Pose.EAT) < PetRigArt.heightRatio(PetKind.CAT, 2, Pose.SIT));
    }

    /** T-RIG-32: 홈 카드의 앉은 높이는 상자의 고양이 0.83, 0.85, 0.88배, 강아지 0.72, 0.75, 0.77배다(D-93, D-124). */
    @Test
    void tRig32CardHeights() {
        double[][] want = {{0.94 * 0.88, 0.97 * 0.88, 0.88}, {0.94 * 0.77, 0.97 * 0.77, 0.77}};
        for (PetKind kind : PetKind.values()) {
            for (int stage = 1; stage <= 3; stage++) {
                double h = PetRigArt.cardScale(kind, stage) * PetRigArt.heightRatio(kind, stage, Pose.SIT);
                assertEquals(want[kind.ordinal()][stage - 1], h, 1e-9, kind + " " + stage);
            }
        }
    }

    /** 빨강이 짙은(반다나) 픽셀 수. */
    private static int red(BufferedImage im) {
        int n = 0;
        for (int i = 0; i < im.getWidth() * im.getHeight(); i++) {
            int c = im.getRGB(i % im.getWidth(), i / im.getWidth());
            n += (c >>> 24) > 200 && (c >> 16 & 255) > 190 && (c >> 8 & 255) < 130 && (c & 255) < 120 ? 1 : 0;
        }
        return n;
    }

    /** T-RIG-33: 얼굴은 96x96이고 목 둘레까지 보여 기본 목걸이의 반다나가 보이며, 안 입으면 없다(D-120, D-124). */
    @Test
    void tRig33Face() {
        BufferedImage dressed = PetRigArt.face(PetKind.DOG, 3, Set.of(WearId.BASIC_NECKLACE));
        assertEquals(List.of(96, 96), List.of(dressed.getWidth(), dressed.getHeight()));
        int bare = red(PetRigArt.face(PetKind.DOG, 3, null));
        assertTrue(red(dressed) > bare + 50, "반다나 " + red(dressed) + " 안 입음 " + bare);
    }

    /** T-RIG-30: 옛 도형 그림(PetArt)을 부르는 main 코드는 앱 로고와 아이콘(사이드바, 고르기 창 머리, PetIcon)뿐이다(D-124). */
    @Test
    void tRig30LegacyOnlyLogoAndIcon() throws IOException {
        Path root = Path.of("src/main/java/planningpet");
        List<String> callers;
        try (Stream<Path> walk = Files.walk(root)) {
            callers = walk.filter(p -> p.toString().endsWith(".java")).filter(p -> {
                try {
                    return Files.readAllLines(p).stream().anyMatch(l -> !l.trim().startsWith("*") && l.matches(".*(?<!Rig)PetArt\\.\\w+\\(.*"));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).map(p -> p.getFileName().toString()).sorted().toList();
        }
        assertEquals(List.of("AppWindow.java", "PetIcon.java", "PickDialog.java"), callers);
    }
}
