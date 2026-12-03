package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 설치 아이콘과 Dock 아이콘의 그림(D-115, docs/porting/release.md R-a 2절). */
class PetIconTest {
    /** 큰 아이콘은 둘레 100/1024가 비고 가운데는 채워져 있다. 작은 아이콘은 판이 캔버스 끝까지 온다. 값은 알파다. */
    @Test
    void plateKeepsGridAndSmallFillsCanvas() {
        BufferedImage big = PetIcon.draw(1024);
        BufferedImage small = PetIcon.draw(16);
        assertEquals(List.of(1024, 0, 255, 16, 255), List.of(big.getWidth(), big.getRGB(50, 50) >>> 24, big.getRGB(512, 512) >>> 24,
                small.getHeight(), small.getRGB(0, 8) >>> 24));
    }
}
