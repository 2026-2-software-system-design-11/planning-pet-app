package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import javax.swing.JToggleButton;
import org.junit.jupiter.api.Test;

/** 사이드바 메뉴 판. 번호 NAV는 docs/porting/frame.md "사이드바 움직임(#719)". 창 없이 판을 156x216으로 배치한다. */
class NavRailTest {
    private final NavRail rail = new NavRail();
    private final List<JToggleButton> b = new ArrayList<>();

    NavRailTest() {
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            JToggleButton t = new JToggleButton(name);
            t.putClientProperty(RoundButtonUI.NAV, true);
            t.setFont(Theme.font(15));
            rail.add(t);
            b.add(t);
        }
        Snap.layOut(rail, 156, 216);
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
        assertEquals(List.of(0.0, 44.0), List.of(rail.pillY(), (double) b.get(1).getY()));
    }
}
