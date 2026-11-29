package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.Dimension;
import java.awt.Point;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;

/** 시간표 밖에 놓을 때 돌아가는 상자. 번호는 docs/porting/drag.md C2e 2절. */
class DragReturnTest {
    /** 뿌리 판에 들지 않은 줄에는 끄는 층이 없어 하지 않는다. */
    @Test
    void eRet1NoRootPane() {
        assertNull(DragReturn.start(new JPanel(), new Point(10, 10), new Dimension(60, 22)));
    }
}
