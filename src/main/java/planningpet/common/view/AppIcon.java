package planningpet.common.view;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Stream;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.UIManager;

/**
 * 앱이 띄우는 창의 아이콘을 한 곳에서 정한다(D-47, D-115, D-121, #714). 창을 만드는 문장은 모두 이 클래스를 거친다(AppIconTest가
 * 소스를 본다). 운영체제는 목록에서 화면 배율에 맞는 크기를 골라 Windows 제목 줄에 작은 크기, 작업 표시줄과 Alt+Tab에 큰 크기를 쓴다.
 */
public final class AppIcon {
    /** 발자국을 그리는 작은 크기(Windows 제목 줄, 배율 100~150%). */
    static final int[] PAW = {16, 20, 24};
    /** 펫 얼굴을 그리는 큰 크기(Windows 작업 표시줄과 Alt+Tab, D-121). */
    static final int[] FACE = {32, 40, 48, 64};
    /** 앱을 연 동안의 macOS Dock 그림 크기. */
    static final int DOCK = 512;
    private static List<Image> images = images(AppIcon::image);

    private AppIcon() {
    }

    /** 한 변 size 칸에 `ICON` 색 발자국을 가득 그린 그림(D-47). 트레이 아이콘은 64다. */
    public static BufferedImage image(int size) {
        BufferedImage im = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        Icons.draw(g, Icons.Kind.PAW, 0, 0, size, Theme.ICON);
        g.dispose();
        return im;
    }

    /** 작은 크기는 발자국, 큰 크기는 face가 그린 그림인 목록(D-121). */
    static List<Image> images(IntFunction<? extends Image> face) {
        return Stream.concat(Arrays.stream(PAW).mapToObj(AppIcon::image), Arrays.stream(FACE).mapToObj(face)).map(Image.class::cast)
                .toList();
    }

    /** 창에 다는 목록. install로 펫 얼굴을 넘기기 전에는 모든 크기가 발자국이다. */
    public static List<Image> images() {
        return images;
    }

    /** 창에 아이콘 목록을 달고 그 창을 돌려준다. */
    public static <W extends Window> W on(W window) {
        window.setIconImages(images);
        return window;
    }

    /** pane을 담은 대화 창(JOptionPane.createDialog)에 아이콘을 달아 돌려준다. */
    public static JDialog dialog(JOptionPane pane, Component parent, String title) {
        return on(pane.createDialog(parent, title));
    }

    /**
     * Main이 창을 띄우기 전에 한 번 부른다. face는 펫 얼굴을 그린다(PetIcon.draw). 목록의 큰 크기를 펫 얼굴로 바꾸고(D-121), 주인 없이 뜨는
     * 창의 주인(Swing 공유 프레임)에 달고, macOS Dock에 펫 얼굴을 단다(D-115, D-108의 java -jar 실행). macOS 알림은
     * OptionPane.informationIcon을 붙이므로 이 값을 펫 얼굴로 둔다(D-121, docs/porting/tray.md). 창이 떠야 해서 검사하지 않는다.
     */
    public static void install(IntFunction<? extends Image> face) {
        images = images(face);
        on(JOptionPane.getRootFrame());
        UIManager.put("OptionPane.informationIcon", new ImageIcon(face.apply(FACE[FACE.length - 1])));
        if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(face.apply(DOCK));
        }
    }
}
