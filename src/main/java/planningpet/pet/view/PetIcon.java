package planningpet.pet.view;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.Arrays;
import planningpet.common.view.Theme;

/**
 * 설치 아이콘과 앱을 연 동안의 macOS Dock 아이콘(D-115): 민트 판 위에 사이드바 로고와 같은 고양이 얼굴(drawLogo)을 그린다.
 * design/tools/AppIcon.java가 이 그림을 .icns와 .ico로 묶는다(docs/porting/release.md R-a 2절).
 */
public final class PetIcon {
    private PetIcon() {
    }

    /** 판 아래로 퍼지는 그림자: INK 알파 77(0.30)의 판을 n의 12/1024만큼 내리고 반지름 14/1024 상자 흐림을 건다. */
    public static BufferedImage shadow(RoundRectangle2D plate, int n) {
        BufferedImage s = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = s.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(Theme.INK.getRed(), Theme.INK.getGreen(), Theme.INK.getBlue(), 77));
        g.translate(0, n * 12 / 1024.0);
        g.fill(plate);
        g.dispose();
        int w = 2 * Math.max(1, (int) Math.round(n * 14 / 1024.0)) + 1;
        float[] k = new float[w * w];
        Arrays.fill(k, 1f / k.length);
        return new ConvolveOp(new Kernel(w, w, k), ConvolveOp.EDGE_NO_OP, null).filter(s, null);
    }
}
