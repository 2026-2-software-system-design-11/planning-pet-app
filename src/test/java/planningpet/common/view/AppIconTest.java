package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 창 아이콘(docs/porting/frame.md E-WIN-16, D-47, D-121). 창은 headless에서 만들 수 없어 목록을 본다. */
class AppIconTest {
    private static final List<Integer> SIZES = List.of(16, 20, 24, 32, 40, 48, 64);

    @Test
    void eWin16SmallPawLargeFace() {
        List<Image> list = AppIcon.images(s -> new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB));
        assertEquals(List.of(SIZES, SIZES, List.of(true, true, true, false, false, false, false)), List.of(
                list.stream().map(im -> im.getWidth(null)).toList(), list.stream().map(im -> im.getHeight(null)).toList(),
                list.stream().map(im -> drawn((BufferedImage) im)).toList()));
        assertTrue(AppIcon.images().stream().allMatch(im -> drawn((BufferedImage) im)), "펫 얼굴을 넘기기 전에는 모두 발자국");
        assertEquals(SIZES, AppIcon.images().stream().map(im -> im.getWidth(null)).toList());
    }

    private static boolean drawn(BufferedImage im) {
        return Arrays.stream(Snap.pixels(im)).anyMatch(p -> p >>> 24 != 0);
    }
}
