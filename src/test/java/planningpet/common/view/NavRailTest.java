package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JToggleButton;
import org.junit.jupiter.api.Test;

/** 사이드바 메뉴 판. 번호 NAV는 docs/porting/frame.md "사이드바 움직임(#719)". 창 없이 판을 156x216으로 배치한다. */
class NavRailTest {
    private final long[] now = {0};
    private final Motion m = new Motion(() -> now[0], false);
    private final NavRail rail = new NavRail(m);
    private final List<JToggleButton> b = new ArrayList<>();

    NavRailTest() {
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            JToggleButton t = new JToggleButton(name);
            t.setUI(new RoundButtonUI());
            t.putClientProperty(RoundButtonUI.NAV, true);
            t.setFont(Theme.font(15));
            rail.add(t);
            b.add(t);
        }
        Snap.layOut(rail, 156, 216);
        rail.shown = () -> true;
        rail.select(b.get(0));
    }

    private boolean bold(int i) {
        return b.get(i).getFont().equals(Theme.bold(15));
    }

    private double lift(int i) {
        return NavRail.lift(b.get(i));
    }

    @Test
    void nav9FirstChoiceIsBoldAndLifted() {
        assertEquals(List.of(true, false, false, false, false), List.of(bold(0), bold(1), bold(2), bold(3), bold(4)));
        assertEquals(List.of(2.0, 0.0, 0.0, 0.0, 0.0), List.of(lift(0), lift(1), lift(2), lift(3), lift(4)));
        assertEquals(List.of(0.0, 44.0, 0), List.of(rail.pillY(), (double) b.get(1).getY(), m.delay()));
    }

    private void at(int ms) {
        now[0] = ms * 1_000_000L;
        m.tick();
    }

    private double y(int i) {
        return b.get(i).getY();
    }

    @Test
    void nav2PillSlides() {
        rail.select(b.get(3));
        int[] ms = {0, 40, 90, 120, 240};
        double[] curve = {0, 0.406, 0.778, 0.878, 1};
        for (int i = 0; i < ms.length; i++) {
            at(ms[i]);
            assertEquals(y(0) + (y(3) - y(0)) * curve[i], rail.pillY(), 0.1, ms[i] + "ms");
        }
        assertEquals(0, m.delay());
    }

    /** NAV-10의 판 쪽: 판 안의 단추는 바탕을 그리지 않고 판이 고른 알약과 마우스 올림 알약을 그린다. 판 밖 NAV 단추는 RoundButtonUITest. */
    @Test
    void nav10RailPaintsPills() {
        b.get(2).getModel().setRollover(true);
        assertEquals(0, Snap.paint(b.get(2), 156, 40).getRGB(150, 20) >>> 24);
        BufferedImage all = Snap.paint(rail, 156, 216);
        assertEquals(List.of(Theme.NAV_PILL.getRGB(), Theme.NAV_HOVER.getRGB(), Theme.MINT_DEEP.getRGB()),
                List.of(all.getRGB(150, 20), all.getRGB(150, 108), all.getRGB(2, 20)));
    }
}
