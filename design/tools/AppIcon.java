import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import planningpet.pet.view.PetIcon;

/**
 * 설치 아이콘(#705): 앱의 PetIcon.draw(#714, 앱을 연 동안의 Dock과 같은 그림)를 창 없이 그려 파일로 묶는다. 쓰는 법은
 * app-icon.sh. 인자는 출력 폴더 하나이고 그 안에 PlanningPet.iconset/, PlanningPet.ico, 확인용 check-{크기}.png를 쓴다.
 */
public final class AppIcon {
    public static void main(String[] args) throws Exception {
        File out = new File(args[0]);
        File set = new File(out, "PlanningPet.iconset");
        set.mkdirs();
        for (int s : new int[] {16, 32, 128, 256, 512}) {
            ImageIO.write(PetIcon.draw(s), "png", new File(set, "icon_" + s + "x" + s + ".png"));
            ImageIO.write(PetIcon.draw(s * 2), "png", new File(set, "icon_" + s + "x" + s + "@2x.png"));
        }
        for (int s : new int[] {1024, 256, 48, 32, 24, 16}) {
            ImageIO.write(PetIcon.draw(s), "png", new File(out, "check-" + s + ".png"));
        }
        // PNG를 담은 ICO: 머리 6바이트, 그림마다 16바이트 목록, 그 뒤에 PNG를 잇는다(256은 너비와 높이 칸에 0).
        int[] win = {16, 24, 32, 48, 64, 256};
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        ByteBuffer head = ByteBuffer.allocate(6 + 16 * win.length).order(ByteOrder.LITTLE_ENDIAN);
        head.putShort((short) 0).putShort((short) 1).putShort((short) win.length);
        for (int s : win) {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(PetIcon.draw(s), "png", png);
            head.put((byte) (s % 256)).put((byte) (s % 256)).putShort((short) 0).putShort((short) 1).putShort((short) 32);
            head.putInt(png.size()).putInt(head.capacity() + data.size());
            png.writeTo(data);
        }
        ByteArrayOutputStream ico = new ByteArrayOutputStream();
        ico.write(head.array());
        data.writeTo(ico);
        Files.write(new File(out, "PlanningPet.ico").toPath(), ico.toByteArray());
    }
}
