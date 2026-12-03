package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 창 아이콘(docs/porting/frame.md E-WIN-18~E-WIN-21, D-47, D-121, D-126). 창은 headless에서 만들 수 없어 목록과 소스를 본다. */
class AppIconTest {
    private static final List<Integer> SIZES = List.of(16, 20, 24, 32, 40, 48, 64);
    /** 창을 만드는 부름. 이 부름이 든 문장은 AppIcon을 거쳐야 한다. */
    private static final Pattern WINDOW = Pattern.compile(
            "new (JFrame|JDialog|JFileChooser|FileDialog|JWindow|Window|Frame|Dialog|TrayIcon)\\(|\\.createDialog\\(|\\bshow\\w*Dialog\\("
                    + "|extends J(Dialog|Frame)\\b");
    private static final Pattern COMMENT = Pattern.compile("//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);

    /** source에서 창을 만드는 문장들. through면 AppIcon을 거치는 문장(AppIcon.dialog 포함)까지, 아니면 거치지 않는 문장만이다. */
    static List<String> windows(String source, boolean through) {
        return Arrays.stream(COMMENT.matcher(source).replaceAll("").split(";")).map(String::strip).filter(s -> through
                ? WINDOW.matcher(s).find() || s.contains("AppIcon.dialog(") : WINDOW.matcher(s).find() && !s.contains("AppIcon.")).toList();
    }

    @Test
    void eWin18SmallPawLargeFace() {
        List<Image> list = AppIcon.images(s -> new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB));
        assertEquals(List.of(SIZES, SIZES, List.of(true, true, true, false, false, false, false)), List.of(
                list.stream().map(im -> im.getWidth(null)).toList(), list.stream().map(im -> im.getHeight(null)).toList(),
                list.stream().map(im -> drawn((BufferedImage) im)).toList()));
        assertTrue(AppIcon.images().stream().allMatch(im -> drawn((BufferedImage) im)), "펫 얼굴을 넘기기 전에는 모두 발자국");
        assertEquals(SIZES, AppIcon.images().stream().map(im -> im.getWidth(null)).toList());
    }

    @Test
    void eWin20FaceIsImageFile() {
        IntFunction<Image> unused = s -> {
            throw new AssertionError("그림 파일이 있으면 그리지 않는다: " + s);
        };
        List<Integer> sizes = List.of(32, 40, 48, 64, 512);
        List<BufferedImage> faces = sizes.stream().map(s -> (BufferedImage) AppIcon.face(AppIcon.FILE, s, unused)).toList();
        assertEquals(List.of(sizes, sizes, List.of(255, 255, 255, 255, 255), List.of(0, 0, 0, 0, 0)), List.of(
                faces.stream().map(BufferedImage::getWidth).toList(), faces.stream().map(BufferedImage::getHeight).toList(),
                faces.stream().map(im -> im.getRGB(im.getWidth() / 2, im.getHeight() / 2) >>> 24).toList(),
                faces.stream().map(im -> im.getRGB(0, 0) >>> 24).toList()));
    }

    @Test
    void eWin21MissingFileDrawsPassedFace() {
        List<Integer> asked = new ArrayList<>();
        BufferedImage drawn = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        assertSame(drawn, AppIcon.face("ui/missing-", 40, s -> {
            asked.add(s);
            return drawn;
        }));
        assertEquals(List.of(40), asked);
    }

    @Test
    void eWin19EveryWindowGoesThroughAppIcon() throws IOException {
        Path root = Path.of("src/main/java/planningpet");
        List<String> bare = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".java") && !p.endsWith("AppIcon.java")).toList()) {
                String source = Files.readString(file);
                checked += windows(source, true).size();
                windows(source, false).forEach(s -> bare.add(root.relativize(file) + ": " + s));
            }
        }
        assertTrue(checked >= 14, "창을 만드는 문장 " + checked + "개");
        assertEquals(List.of(), bare);
    }

    @Test
    void windowsSkipsAppIconAndComments() {
        assertEquals(List.of("JDialog d = new JDialog(owner)", "pane.createDialog(this, t).setVisible(true)", "JOptionPane.showMessageDialog(null, m)",
                "showOptionDialog(null, m, t, 0, 0, null, o, o[0])", "Window w = new Window(owner)", "class D extends JDialog {\n}"),
                windows("JDialog d = new JDialog(owner);\npane.createDialog(this, t).setVisible(true);\nJOptionPane.showMessageDialog(null, m);\n"
                        + "showOptionDialog(null, m, t, 0, 0, null, o, o[0]);\nWindow w = new Window(owner);\nclass D extends JDialog {\n};\n"
                        + "JDialog e = AppIcon.on(new JDialog(owner));\n// new JFrame(\"x\");\nAppIcon.dialog(pane, this, t).setVisible(true);", false));
    }

    private static boolean drawn(BufferedImage im) {
        return Arrays.stream(Snap.pixels(im)).anyMatch(p -> p >>> 24 != 0);
    }
}
