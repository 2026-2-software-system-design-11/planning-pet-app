package planningpet.pet.view;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import planningpet.app.model.AppData;
import planningpet.common.view.Images;
import planningpet.common.view.Theme;

/**
 * 나의 방의 방(D-13, D-52). 방 그림이 칸을 덮고 놓인 아이템을 아이템마다 정한 자리에 그린다. 미리보기 아이템(D-53)은 놓지 않았어도 그린다.
 * 펫, 하트, 말풍선, 펫 누르기는 docs/porting/room.md S7d 몫이다.
 */
public final class RoomView extends JComponent {
    private final AppData data;

    public RoomView(AppData data) {
        this.data = data;
        setLayout(null);
    }

    /** 방 그림이 칸을 덮을 때의 그림 상자. 넘치는 높이는 캐릭터 창 무대처럼 위에서 더 많이 자른다(바닥 쪽에 펫과 아이템이 있다). */
    Rectangle frame() {
        if (Images.ROOM == null) {
            return new Rectangle(0, 0, getWidth(), getHeight());
        }
        return Images.coverBox(Images.ROOM, 0, 0, getWidth(), getHeight(), CharacterScreen.ROOM_TOP);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.clip(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), Theme.IMAGE_RADIUS, Theme.IMAGE_RADIUS));
        Rectangle f = frame();
        if (Images.ROOM != null) {
            g.drawImage(Images.ROOM, f.x, f.y, f.width, f.height, null);
        }
        g.dispose();
    }
}
