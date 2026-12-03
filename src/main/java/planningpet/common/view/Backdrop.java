package planningpet.common.view;

import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * 창 바탕(디자인 시스템 1절): 2030 생산성 워크스페이스용 정돈된 뉴트럴 캔버스.
 * 구름·덤불 같은 장식을 걷어내어 일정과 집중 영역에 시선이 머무르게 한다.
 */
public class Backdrop extends JPanel {
    private final JComponent side;
    private BufferedImage art;

    /** side는 이 패널 안의 사이드바다. */
    public Backdrop(LayoutManager layout, JComponent side) {
        this(layout, side, null, null);
    }

    /** 검사용 생성자(기존 호출부 호환). */
    Backdrop(LayoutManager layout, JComponent side, BufferedImage cloud, BufferedImage meadow) {
        super(layout);
        this.side = side;
    }

    /** 지금 화면의 덧그림을 바꾼다. 2030 모던 레이아웃에서는 사이드바 장식을 그리지 않는다. */
    public void art(BufferedImage art) {
        if (art != this.art) {
            this.art = art;
            repaint(0, 0, side.getX() + side.getWidth() + 4, getHeight());
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setPaint(new GradientPaint(0, 0, Theme.BG_TOP, 0, getHeight(), Theme.BG_BOTTOM));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
    }
}
