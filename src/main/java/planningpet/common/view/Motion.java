package planningpet.common.view;

/**
 * 움직임의 값(design-system.md 11절, D-122). 길이는 밀리초, 거리는 논리 픽셀이다. `Theme`이 색과 글꼴을 갖듯이 모든 부품이 이 값을 쓴다.
 */
public final class Motion {
    /** 눌림, 눌린 모습을 보이는 가장 짧은 시간, 놓임(스위치 손잡이 옮김도). */
    public static final int PRESS_IN = 80, PRESS_HOLD = 80, RELEASE = 160;
    /** 사이드바: 선택 표시 옮김, 새 메뉴가 굵어지는 때, 새 메뉴가 뜨는 길이, 떠난 메뉴가 내려앉는 길이. */
    public static final int NAV_SLIDE = 240, NAV_SETTLE_AT = 90, NAV_LIFT = 150, NAV_DROP = 160;
    /** 자동 배치 고민: 결과 창까지, 펫이 기우는 길이, 첫 점이 나오는 때, 점 사이, 점 하나가 커지는 길이. */
    public static final int THINK = 480, THINK_TILT = 140, THINK_DOT_START = 60, THINK_DOT_GAP = 100, THINK_DOT_GROW = 120;
    /** 고르기 창과 데려오기 창의 튀기(`PetArt.drawAt`의 since). */
    public static final int POP = 350;
    /** 틱: 지나가는 움직임이 있을 때, 되풀이 움직임(숨쉬기)만 있을 때. */
    public static final int FRAME = 16, AMBIENT = 40;
    /** 고른 메뉴가 뜬 거리, 고민할 때 펫이 기우는 각도(도), 스위치 손잡이가 누르는 동안 늘어나는 폭. */
    public static final double NAV_LIFT_PX = 2, THINK_TILT_DEG = 6, SWITCH_KNOB_STRETCH = 4;

    /** 생각 점 i(0, 1, 2)의 반지름 1.6, 2.2, 2.8. */
    public static double thinkDotR(int i) {
        return 1.6 + 0.6 * i;
    }

    /** 곡선 `STANDARD` cubic-bezier(0.2, 0, 0, 1). 빨리 출발해 천천히 닿는다. x는 0과 1 사이로 자른다. */
    public static double standard(double x) {
        if (x <= 0) {
            return 0;
        }
        if (x >= 1) {
            return 1;
        }
        double lo = 0;
        double hi = 1;
        for (int i = 0; i < 30; i++) {
            double t = (lo + hi) / 2;
            if (bezier(t, 0.2, 0) < x) {
                lo = t;
            } else {
                hi = t;
            }
        }
        return bezier((lo + hi) / 2, 0, 1);
    }

    /** 끝점이 0과 1이고 조절점이 a, b인 3차 베지어의 t 값. */
    private static double bezier(double t, double a, double b) {
        double u = 1 - t;
        return 3 * u * u * t * a + 3 * u * t * t * b + t * t * t;
    }

    /** 눌렸을 때의 배율. 긴 변이 4px 줄고 0.92와 0.985 사이로 자른다. */
    public static double pressScale(int w, int h) {
        return Math.max(0.92, Math.min(0.985, 1 - 4.0 / Math.max(w, h)));
    }
}
