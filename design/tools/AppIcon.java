import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import planningpet.common.view.Theme;
import planningpet.pet.view.PetArt;
import planningpet.pet.view.PetIcon;

/**
 * 설치 아이콘(#705): 민트 판 위에 사이드바 로고와 같은 고양이 얼굴(PetArt.drawLogo)을 창 없이 그린다. 쓰는 법은 app-icon.sh.
 * 인자는 출력 폴더 하나이고 그 안에 PlanningPet.iconset/, PlanningPet.ico, 확인용 check-{크기}.png를 쓴다.
 * 48 이상은 macOS 격자(1024 칸에 824 판, 둘레 100, 판 아래 그림자), 32 이하는 판을 넓히고 그림자를 빼고 얼굴을 키운다.
 */
public final class AppIcon {
    public static void main(String[] args) throws Exception {
        File out = new File(args[0]);
        File set = new File(out, "PlanningPet.iconset");
        set.mkdirs();
        for (int s : new int[] {16, 32, 128, 256, 512}) {
            ImageIO.write(draw(s), "png", new File(set, "icon_" + s + "x" + s + ".png"));
            ImageIO.write(draw(s * 2), "png", new File(set, "icon_" + s + "x" + s + "@2x.png"));
        }
        for (int s : new int[] {1024, 256, 48, 32, 24, 16}) {
            ImageIO.write(draw(s), "png", new File(out, "check-" + s + ".png"));
        }
        // PNG를 담은 ICO: 머리 6바이트, 그림마다 16바이트 목록, 그 뒤에 PNG를 잇는다(256은 너비와 높이 칸에 0).
        int[] win = {16, 24, 32, 48, 64, 256};
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        ByteBuffer head = ByteBuffer.allocate(6 + 16 * win.length).order(ByteOrder.LITTLE_ENDIAN);
        head.putShort((short) 0).putShort((short) 1).putShort((short) win.length);
        for (int s : win) {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(draw(s), "png", png);
            head.put((byte) (s % 256)).put((byte) (s % 256)).putShort((short) 0).putShort((short) 1).putShort((short) 32);
            head.putInt(png.size()).putInt(head.capacity() + data.size());
            png.writeTo(data);
        }
        ByteArrayOutputStream ico = new ByteArrayOutputStream();
        ico.write(head.array());
        data.writeTo(ico);
        Files.write(new File(out, "PlanningPet.ico").toPath(), ico.toByteArray());
    }

    /** 한 변 n 칸의 아이콘. 판은 세로 MINT_TOP에서 MINT_DEEP, 모서리 반지름은 판 폭의 22.5%다. */
    static BufferedImage draw(int n) {
        boolean small = n <= 32;
        double margin = small ? Math.floor(n / 32.0) : n * 100 / 1024.0;
        double side = n - 2 * margin;
        RoundRectangle2D plate = new RoundRectangle2D.Double(margin, margin, side, side, side * 0.45, side * 0.45);
        BufferedImage im = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (!small) {
            g.drawImage(PetIcon.shadow(plate, n), 0, 0, null);
        }
        g.setPaint(new GradientPaint(0, (float) margin, Theme.MINT_TOP, 0, (float) (margin + side), Theme.MINT_DEEP));
        g.fill(plate);
        double face = side * (small ? 0.90 : 0.76);
        PetArt.drawLogo(g, n / 2.0 - face / 2, n / 2.0 - face / 2, face, face);
        g.dispose();
        return im;
    }
}
