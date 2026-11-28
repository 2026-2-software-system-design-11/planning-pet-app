package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;

/** 나의 방의 방 그림과 아이템. 번호는 docs/porting/room.md S7c 2절. 그림을 프로토타입과 견주지 않고 상자와 칠한 픽셀을 본다. */
class RoomViewTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final RoomView room = new RoomView(data);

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
}
