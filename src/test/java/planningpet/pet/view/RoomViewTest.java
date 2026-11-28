package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.shop.model.ItemId;

/** 나의 방의 방 그림과 아이템. 번호는 docs/porting/room.md S7c 2절. 그림을 프로토타입과 견주지 않고 상자와 칠한 픽셀을 본다. */
class RoomViewTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final RoomView room = new RoomView(data);

    /** 두 그림에서 픽셀이 다른 곳을 모두 담는 가장 작은 상자. 다른 곳이 없으면 null이다. */
    private static Rectangle changed(BufferedImage a, BufferedImage b) {
        Rectangle box = null;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    box = box == null ? new Rectangle(x, y, 1, 1) : box.union(new Rectangle(x, y, 1, 1));
                }
            }
        }
        return box;
    }

    /** 768x512 그림 상자 안 아이템 자리. */
    private static Rectangle slot(ItemId id) {
        return RoomView.slot(RoomView.BEHIND.get(id), 768, 512);
    }

    /** 40x40 투명 그림의 자리 (0, 0, 30, 30)에 im을 그린 뒤 칠한 픽셀의 상자(왼쪽, 위, 오른쪽, 아래). */
    private static String drawn(ItemId id, BufferedImage im) {
        BufferedImage out = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        RoomView.item(g, id, im, new Rectangle(0, 0, 30, 30));
        g.dispose();
        Rectangle box = changed(out, new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB));
        return box.x + " " + box.y + " " + (box.x + box.width - 1) + " " + (box.y + box.height - 1);
    }

    /** 방 그림(1536x1024)이 칸을 덮는 가장 작은 배율의 상자다. 넘치는 높이는 0.65를 위에서 자르고, 넘치는 폭은 양쪽에 나눈다. */
    @Test
    void eRoom2Frame() {
        room.setSize(800, 400);
        assertEquals(new Rectangle(0, -87, 800, 534), room.frame());
        room.setSize(400, 600);
        assertEquals(new Rectangle(-250, 0, 900, 600), room.frame());
        room.setSize(768, 512);
        assertEquals(new Rectangle(0, 0, 768, 512), room.frame());
    }

    /** 자리는 그림 상자에 대한 비율을 버림한 상자다. 액자는 가운데, 걸이 화분은 위, 나머지(소파)는 아래에 붙인다. */
    @Test
    void eRoom3SlotsAndAlignment() {
        assertEquals(Set.of(ItemId.values()), RoomView.BEHIND.keySet());
        assertEquals(new Rectangle(655, 470, 170, 170), RoomView.slot(RoomView.BEHIND.get(ItemId.SOFA), 1000, 1000));
        assertEquals(new Rectangle(790, 700, 85, 100), RoomView.slot(RoomView.BEHIND.get(ItemId.CUSHION), 1000, 1000));
        assertEquals(new Rectangle(503, 240, 130, 87), slot(ItemId.SOFA));
        BufferedImage wide = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = wide.createGraphics();
        g.fillRect(0, 0, 20, 10);
        g.dispose();
        assertEquals("0 15 29 29", drawn(ItemId.SOFA, wide));
        assertEquals("0 7 29 21", drawn(ItemId.FRAME, wide));
        assertEquals("0 0 29 14", drawn(ItemId.HANGING_PLANT, wide));
    }

    /** 칸이 0x0이어도 그린다. 둥근 모서리(IMAGE_RADIUS) 밖은 칠하지 않는다. */
    @Test
    void eRoom6EmptyAndCorners() {
        Snap.paint(room, 0, 0);
        BufferedImage im = Snap.paint(room, 768, 512);
        assertEquals(0, im.getRGB(0, 0) >>> 24);
        assertEquals(0, im.getRGB(767, 511) >>> 24);
        assertEquals(255, im.getRGB(384, 256) >>> 24);
        assertEquals(255, im.getRGB(Theme.IMAGE_RADIUS / 2, 0) >>> 24);
    }

    /** 그림이 없는 아이템은 자리에 흰 반투명 상자, MINT_LINE 테두리, 가운데 위 상자 아이콘(ICON), 아래 이름(INK)이다. */
    @Test
    void eRoom7NoPicture() {
        BufferedImage out = new BufferedImage(70, 70, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        RoomView.item(g, ItemId.CUSHION, null, new Rectangle(0, 0, 60, 60));
        g.dispose();
        assertEquals(RoomView.EMPTY.getRGB(), out.getRGB(3, 30));
        assertEquals(Theme.MINT_LINE.getRGB(), out.getRGB(0, 30));
        assertTrue(count(out, 15, 9, 30, 30, Theme.ICON.getRGB()) > 0, "상자 아이콘");
        assertTrue(count(out, 0, 40, 60, 20, Theme.INK.getRGB()) > 0, "이름");
    }

    /** 상자 (x0, y0)부터 w x h 안에서 rgb 그대로인 픽셀의 수. */
    private static int count(BufferedImage im, int x0, int y0, int w, int h, int rgb) {
        int n = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                n += im.getRGB(x, y) == rgb ? 1 : 0;
            }
        }
        return n;
    }
}
