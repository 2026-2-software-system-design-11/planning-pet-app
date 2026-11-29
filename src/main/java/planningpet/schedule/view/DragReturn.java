package planningpet.schedule.view;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.common.view.Theme;

/**
 * D-99: 시간표 밖에 놓으면 상자가 손을 놓은 자리에서 목록의 그 줄 자리로 짧게 돌아가며 사라진다(05 일정관리 "끌어 놓기"). 창의 끄는 층에
 * 그린다. 옮기는 몫은 docs/porting/drag.md C2e.
 */
final class DragReturn extends JComponent {
    static final int MILLIS = 200;
    /** 창의 끄는 층 좌표에서 처음 자리(손을 놓은 자리)와 끝 자리(목록의 그 줄). */
    final Rectangle from;
    final Rectangle to;
    final Timer timer = new Timer(15, e -> step());
    private float done;

    private DragReturn(Rectangle from, Rectangle to) {
        this.from = from;
        this.to = to;
    }

    /** row 좌표 at에서 box 크기의 상자를 row 자리로 돌려보낸다. 창이 없으면(끄는 층이 없으면) 하지 않고 null. */
    static DragReturn start(JComponent row, Point at, Dimension box) {
        JRootPane root = SwingUtilities.getRootPane(row);
        if (root == null) {
            return null;
        }
        JLayeredPane layer = root.getLayeredPane();
        Point p = SwingUtilities.convertPoint(row, at, layer);
        DragReturn r = new DragReturn(new Rectangle(p.x - box.width / 2, p.y - box.height / 2, box.width, box.height),
                SwingUtilities.convertRectangle(row.getParent(), row.getBounds(), layer));
        r.setBounds(0, 0, layer.getWidth(), layer.getHeight());
        layer.add(r, JLayeredPane.DRAG_LAYER);
        r.timer.start();
        return r;
    }

    /** 15ms마다 나아가고 다 가면 층에서 빠진다. */
    private void step() {
        done = Math.min(1f, done + 15f / MILLIS);
        if (done >= 1f) {
            timer.stop();
            Container layer = getParent();
            if (layer != null) {
                layer.remove(this);
                layer.repaint();
            }
        }
        repaint();
    }

    /** 처음 자리에서 끝 자리로 가며 흐려지는 민트 상자(끄는 동안의 상자와 같은 색). */
    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f - done * 0.7f));
        int x = Math.round(from.x + (to.x - from.x) * done);
        int y = Math.round(from.y + (to.y - from.y) * done);
        int w = Math.round(from.width + (to.width - from.width) * done);
        int h = Math.round(from.height + (to.height - from.height) * done);
        g.setColor(new Color(0xC7, 0xF0, 0xE4, 170));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setColor(Theme.MINT_DEEP);
        g.drawRoundRect(x, y, w - 1, h - 1, 10, 10);
        g.dispose();
    }
}
