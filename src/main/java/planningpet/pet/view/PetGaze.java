package planningpet.pet.view;

import java.awt.geom.Point2D;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;

/**
 * 펫 하나의 따라보기(D-127 (8), design-system.md 11절 "펫 표정"). 마우스가 펫 그림 위에 있는 동안 머리에서 마우스 쪽 방향(길이 1까지)을
 * 갖고, 나가면 앱의 움직임 시계로 300ms 동안 제자리에 온다. 움직임 줄이기이면 따라보지 않는다.
 */
public final class PetGaze {
    private double x;
    private double y;
    private boolean on;
    /** 돌아오기 중이면 그 움직임의 차례 번호. 새로 따라보면 늘어 앞의 돌아오기를 멈춘다. */
    private int turn;

    /** 머리 회전 중심 head에서 마우스 mouse 쪽을 본다. 상자 box의 0.5배를 길이 1로 보고 1로 자른다. */
    public void at(Point2D head, Point2D mouse, double box) {
        if (Press.motion().reduced()) {
            return;
        }
        double dx = (mouse.getX() - head.getX()) / (box * 0.5);
        double dy = (mouse.getY() - head.getY()) / (box * 0.5);
        double k = Math.max(1, Math.hypot(dx, dy));
        x = dx / k;
        y = dy / k;
        on = true;
        turn++;
    }

    /** 마우스가 펫 그림을 나갔다. 300ms 동안 `STANDARD`로 돌아오며 그때마다 repaint를 부르고, 다 오면 궁금한 얼굴도 끝난다. */
    public void leave(Runnable repaint) {
        if (!on) {
            return;
        }
        double fromX = x;
        double fromY = y;
        int mine = ++turn;
        long start = Press.motion().now();
        Press.motion().play(now -> {
            if (turn != mine) {
                return false;
            }
            double p = Math.min(1, (now - start) / (Motion.GAZE_BACK * 1e6));
            x = fromX * (1 - Motion.standard(p));
            y = fromY * (1 - Motion.standard(p));
            on = p < 1;
            repaint.run();
            return on;
        });
    }

    /** 따라보는 중이거나 돌아오는 중인가. 궁금한 얼굴(다른 상황 표정이 없을 때)을 쓴다. */
    public boolean on() { return on; }
    public double x() { return x; }
    public double y() { return y; }
}
