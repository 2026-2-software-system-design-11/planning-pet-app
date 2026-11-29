package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionListener;
import java.util.List;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;

/** 시간표 밖에 놓을 때 돌아가는 상자. 번호는 docs/porting/drag.md C2e 2절. */
class DragReturnTest {
    /** 뿌리 판에 들지 않은 줄에는 끄는 층이 없어 하지 않는다. */
    @Test
    void eRet1NoRootPane() {
        assertNull(DragReturn.start(new JPanel(), new Point(10, 10), new Dimension(60, 22)));
    }

    /**
     * 1000 x 680 뿌리 판의 (700, 200) 240 x 56 줄에서 줄 좌표 (-300, 300)에 놓은 60 x 22 상자. 15ms 걸음 열셋은 가는 중이고 열넷째에
     * 층에서 빠진다. 돌던 타이머가 끼어들지 않게 이벤트 스레드에서 한 번에 본다.
     */
    @Test
    void eRet2FromHandToRow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            JPanel list = new JPanel(null);
            root.setContentPane(list);
            JPanel row = new JPanel();
            row.setBounds(700, 200, 240, 56);
            list.add(row);
            Snap.layOut(root, 1000, 680);
            DragReturn r = DragReturn.start(row, new Point(-300, 300), new Dimension(60, 22));
            r.timer.stop();
            JLayeredPane layer = root.getLayeredPane();
            assertEquals(List.of(new Rectangle(370, 489, 60, 22), new Rectangle(700, 200, 240, 56), new Rectangle(0, 0, 1000, 680),
                    JLayeredPane.DRAG_LAYER), List.of(r.from, r.to, r.getBounds(), layer.getLayer(r)));
            for (int i = 1; i <= 14; i++) {
                for (ActionListener l : r.timer.getActionListeners()) {
                    l.actionPerformed(null);
                }
                assertSame(i < 14 ? layer : null, r.getParent(), "걸음 " + i);
            }
            assertFalse(r.timer.isRunning());
        });
    }
}
