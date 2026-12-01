package planningpet.common.view;

import java.awt.Rectangle;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.JComponent;

/**
 * 펫을 그리는 부품 하나의 숨쉬기 시계(design-system.md 11절, D-122). 앱의 `Motion`에 부품과 펫 둘레(area, 부품 좌표)를 되풀이 움직임으로
 * 걸고, 그릴 때 `PetRigArt`에 넘길 움직임 시각 t를 준다. Motion을 받지 않았으면 t는 0이라 멈춘 그림이다. 보임, 최소화, 움직임 줄이기는 Motion이 맡는다.
 */
public final class Breath {
    private final JComponent c;
    private final Supplier<Rectangle> area;
    private Motion motion;

    public Breath(JComponent c, Supplier<Rectangle> area) {
        this.c = c;
        this.area = area;
    }

    /** m에 건다. 앞에 건 Motion에서는 뺀다. null이면 멈춘 그림으로 돌아간다. */
    public void use(Motion m) {
        use(m, null);
    }

    /** 창 없는 테스트가 보임 visible을 바꿔 끼운다. null이면 부품이 창에 붙어 보이고 창이 최소화되지 않았는지로 본다. */
    public void use(Motion m, BooleanSupplier visible) {
        if (motion != null) {
            motion.unloop(c);
        }
        motion = m;
        if (m != null && visible == null) {
            m.loop(c, area);
        } else if (m != null) {
            m.loop(c, area, visible);
        }
        c.repaint();
    }

    /** 지금 그릴 펫 시각(초)에 lag초를 더한 값(나의 방의 두 번째 펫). Motion이 없거나 움직임 줄이기이면 lag 없이 0이다. */
    public double t(double lag) {
        return motion == null || motion.reduced() ? 0 : motion.petSeconds() + lag;
    }

    public double t() {
        return t(0);
    }

    /** (x, ground)에 발을 붙인 한 변 box 상자의 펫이 숨쉬며 닿는 곳: 양옆 상자의 0.6배, 위 1배, 아래 0.08배(망토 아랫단). */
    public static Rectangle around(double x, double ground, double box) {
        int left = (int) Math.floor(x - box * 0.6);
        int top = (int) Math.floor(ground - box);
        return new Rectangle(left, top, (int) Math.ceil(x + box * 0.6) - left, (int) Math.ceil(ground + box * 0.08) - top);
    }
}
