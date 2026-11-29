package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.RepaintManager;
import org.junit.jupiter.api.Test;

/**
 * 창 바탕. 번호는 docs/porting/icons.md 2절. 기준 그림은 프로토타입 App의 root에서 사이드바와 본문 판의 자식을 비워
 * 글 없이 그렸다. 여기서도 같은 배치(여백 10, 폭 140의 사이드바, 사이 GAP, 본문 판)에 빈 판 둘을 둔다.
 */
class BackdropTest {
    private static Backdrop window(boolean images) {
        Card side = new Card(new BorderLayout(), 22).filled(Theme.SIDE);
        side.setPreferredSize(new Dimension(140, 0));
        BorderLayout layout = new BorderLayout(Theme.GAP, 0);
        Backdrop b = images ? new Backdrop(layout, side) : new Backdrop(layout, side, null, null);
        b.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        b.add(side, BorderLayout.WEST);
        b.add(new Card(new BorderLayout(0, 10), 24).filled(Theme.PANEL), BorderLayout.CENTER);
        return b;
    }

    @Test
    void eBack1UsualWindow() throws IOException {
        assertEquals("113x51", Images.CLOUD.getWidth() + "x" + Images.CLOUD.getHeight());
        assertEquals("182x171", Images.MEADOW.getWidth() + "x" + Images.MEADOW.getHeight());
        Backdrop b = window(true);
        Snap.assertLaidOutLooksLikePrototype("back-1000x680", b, 1000, 680);
        assertEquals(150, b.getComponent(0).getX() + b.getComponent(0).getWidth());
    }

    @Test
    void eBack2LowerAndLargerWindow() throws IOException {
        Snap.assertLaidOutLooksLikePrototype("back-1000x600", window(true), 1000, 600);
        Snap.assertLaidOutLooksLikePrototype("back-2560x1440", window(true), 2560, 1440);
    }

    @Test
    void eBack3VeryLowWindow() throws IOException {
        Snap.assertLaidOutLooksLikePrototype("back-1000x150", window(true), 1000, 150);
    }

    @Test
    void eBack4ZeroSize() throws IOException {
        Snap.assertLaidOutLooksLikePrototype("back-0x0", window(true), 0, 0);
    }

    @Test
    void eBack5SidebarNotLaidOut() throws IOException {
        Snap.assertLooksLikePrototype("back-not-laid-out", window(true), 1000, 680);
    }

    @Test
    void eBack6NoImageFiles() throws IOException {
        assertNull(Images.load("없는 그림.png"));
        Snap.assertLaidOutLooksLikePrototype("back-no-images-1000x680", window(false), 1000, 680);
    }

    /** 빨강으로 칠한 300x200 덧그림. */
    private static BufferedImage red() {
        BufferedImage im = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 300, 200);
        g.dispose();
        return im;
    }

    /** 창 바탕을 배치하고 art를 덧그림으로 두어 그린 그림. */
    private static BufferedImage painted(boolean images, BufferedImage art) {
        Backdrop b = window(images);
        Snap.layOut(b, 1000, 680);
        b.art(art);
        return Snap.paint(b, 1000, 680);
    }

    /**
     * 덧그림은 (4, 584)에 135x90이고 구름과 덤불을 그린 위에 더해 그려, 그 밖은 덧그림 없는 창 바탕과 같고 그림 파일 없는 창 바탕과는
     * 다르다. 프로토타입과 일부러 다름(stats-screen.md S9k E-BACK-7).
     */
    @Test
    void eBack7ArtOverClouds() {
        BufferedImage got = painted(true, red());
        BufferedImage plain = painted(true, null);
        BufferedImage bare = painted(false, null);
        int red = 0;
        int clouds = 0;
        for (int y = 0; y < 680; y++) {
            for (int x = 0; x < 1000; x++) {
                boolean in = x >= 4 && x < 139 && y >= 584 && y < 674;
                red += got.getRGB(x, y) == Color.RED.getRGB() ? 1 : 0;
                if (!in) {
                    assertEquals(plain.getRGB(x, y), got.getRGB(x, y), "(" + x + ", " + y + ")");
                    clouds += got.getRGB(x, y) != bare.getRGB(x, y) ? 1 : 0;
                }
            }
        }
        assertEquals(135 * 90, red);
        assertNotEquals(0, clouds);
    }

    /** 덧그림을 두었다가 null로 되돌리면 처음 창 바탕(E-BACK-1)과 같고, 그림 파일 없이 만든 창 바탕에도 덧그림은 그린다(stats-screen.md S9k). */
    @Test
    void eBack8NoArt() {
        Backdrop b = window(true);
        Snap.layOut(b, 1000, 680);
        b.art(red());
        b.art(null);
        assertArrayEquals(Snap.pixels(painted(true, null)), Snap.pixels(Snap.paint(b, 1000, 680)));
        assertEquals(Color.RED.getRGB(), painted(false, red()).getRGB(70, 630));
    }

    /**
     * 덧그림이 바뀌면 사이드바 쪽 띠(오른쪽 끝 + 4까지, 창 높이)를 다시 그리라고 하고, 같은 덧그림이면 하지 않는다. 프로토타입과 일부러
     * 다름(stats-screen.md S9k E-BACK-10).
     */
    @Test
    void eBack10RepaintsWhenArtChanges() {
        Backdrop b = window(true);
        Snap.layOut(b, 1000, 680);
        List<String> asked = new ArrayList<>();
        RepaintManager.setCurrentManager(new RepaintManager() {
            @Override
            public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
                asked.add(x + "," + y + " " + w + "x" + h);
            }
        });
        try {
            BufferedImage art = red();
            b.art(art);
            b.art(art);
            b.art(null);
        } finally {
            RepaintManager.setCurrentManager(null);
        }
        assertEquals(List.of("0,0 154x680", "0,0 154x680"), asked);
    }
}
