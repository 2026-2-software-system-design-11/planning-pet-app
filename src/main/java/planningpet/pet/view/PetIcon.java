package planningpet.pet.view;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.Arrays;
import planningpet.common.view.Theme;

/**
 * #705의 설치 아이콘이자 앱을 연 동안의 아이콘(D-115): 민트 판 위에 사이드바 로고와 같은 고양이 얼굴(drawLogo)을 그린다. #755부터
 * 설치 아이콘과 앱을 연 동안의 아이콘은 수채화풍 그림 파일이고(D-126), 이 그림은 앱이 그 파일을 읽지 못할 때만 그린다(AppIcon.face).
 * 48 이상은 macOS 격자(1024 칸에 824 판, 둘레 100, 판 아래 그림자), 32 이하는 판을 넓히고 그림자를 빼고 얼굴을 키운다.
 */
public final class PetIcon {
    private PetIcon() {
    }

    /** 한 변 n 칸의 아이콘. 판은 세로 MINT_TOP에서 MINT_DEEP, 모서리 반지름은 판 폭의 22.5%다. */
    public static BufferedImage draw(int n) {
        boolean small = n <= 32;
        double margin = small ? Math.floor(n / 32.0) : n * 100 / 1024.0;
        double side = n - 2 * margin;
        RoundRectangle2D plate = new RoundRectangle2D.Double(margin, margin, side, side, side * 0.45, side * 0.45);
        BufferedImage im = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (!small) {
            g.drawImage(shadow(plate, n), 0, 0, null);
        }
        g.setPaint(new GradientPaint(0, (float) margin, Theme.MINT_TOP, 0, (float) (margin + side), Theme.MINT_DEEP));
        g.fill(plate);
        double face = side * (small ? 0.90 : 0.76);
        PetArt.drawLogo(g, n / 2.0 - face / 2, n / 2.0 - face / 2, face, face);
        g.dispose();
        return im;
    }

    /** 판 아래로 퍼지는 그림자: INK 알파 77(0.30)의 판을 n의 12/1024만큼 내리고 반지름 14/1024 상자 흐림을 건다. */
    static BufferedImage shadow(RoundRectangle2D plate, int n) {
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
