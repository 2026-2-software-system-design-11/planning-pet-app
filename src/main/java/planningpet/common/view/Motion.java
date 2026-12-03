package planningpet.common.view;

import java.awt.Frame;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * 움직임의 값과 시계(design-system.md 11절, D-122). 길이는 밀리초, 거리는 논리 픽셀이다. `Theme`이 색과 글꼴을 갖듯이 모든 부품이 이 값을 쓴다.
 * 진행값은 틱 수가 아니라 시각으로 센다(Timer는 늦은 틱을 합친다). 타이머는 앱에 하나이고 움직임이 없으면 선다.
 */
public final class Motion {
    /** 눌림, 눌린 모습을 보이는 가장 짧은 시간, 놓임(스위치 손잡이 옮김도). */
    public static final int PRESS_IN = 80, PRESS_HOLD = 80, RELEASE = 160;
    /** 사이드바: 선택 표시 옮김, 새 메뉴가 굵어지는 때, 새 메뉴가 뜨는 길이, 떠난 메뉴가 내려앉는 길이. */
    public static final int NAV_SLIDE = 240, NAV_SETTLE_AT = 90, NAV_LIFT = 150, NAV_DROP = 160;
    /** 자동 배치 고민: 결과 창까지, 펫이 기우는 길이, 첫 점이 나오는 때, 점 사이, 점 하나가 커지는 길이. */
    public static final int THINK = 480, THINK_TILT = 140, THINK_DOT_START = 60, THINK_DOT_GAP = 100, THINK_DOT_GROW = 120;
    /** 고르기 창과 데려오기 창의 튀기(`PetRigArt.drawAt`의 since). */
    public static final int POP = 350;
    /** 펫 단계 반짝임의 길이, 그 뒤 새 단계 그림이 제 크기로 돌아오는 길이, 가장 큰 배율(D-127). */
    public static final int STAGE_FLASH = 1000, STAGE_SETTLE = 200;
    public static final double STAGE_FLASH_GROW = 1.12;
    /** 펫 따라보기(D-127): 나간 뒤 돌아오는 길이, 눈과 눈동자의 가로 세로 거리, 머리 각도(도)와 가로 세로 거리(캔버스 512 기준). */
    public static final int GAZE_BACK = 300;
    public static final double GAZE_EYE_X = 6, GAZE_EYE_Y = 4, GAZE_HEAD_DEG = 4, GAZE_HEAD_X = 4, GAZE_HEAD_Y = 3;
    /** 틱: 지나가는 움직임이 있을 때, 되풀이 움직임(숨쉬기)만 있을 때. */
    public static final int FRAME = 16, AMBIENT = 40;
    /** 고른 메뉴가 뜬 거리, 고민할 때 펫이 기우는 각도(도), 스위치 손잡이가 누르는 동안 늘어나는 폭. */
    public static final double NAV_LIFT_PX = 2, THINK_TILT_DEG = 6, SWITCH_KNOB_STRETCH = 4;
    /** 끝 값을 그리게 하는 시각. 지나가는 움직임의 step에 넘기면 진행값이 1이 된다. */
    public static final long END = Long.MAX_VALUE / 4;

    /** 지나가는 움직임 하나. step은 시각 now(나노초)의 모습을 그리고, 끝났으면 false를 돌려준다. */
    public interface Anim {
        boolean step(long now);
    }

    private final LongSupplier nanos;
    private final long born;
    private final IntConsumer beat; // 타이머를 켜고 끄는 일. 받은 값은 틱 간격이고 0이면 멈춤이다.
    private final List<Anim> anims = new ArrayList<>();
    private boolean reduced;
    private int delay;
    private final Map<JComponent, Loop> loops = new LinkedHashMap<>();
    /** 최소화를 듣는 창. 같은 창에 두 번 달지 않는다. */
    private final Set<Window> watched = Collections.newSetFromMap(new WeakHashMap<>());

    /** 되풀이 움직임 하나. last는 마지막으로 다시 그린 시각이다. */
    private record Loop(JComponent c, Supplier<Rectangle> dirty, BooleanSupplier visible, long[] last) { }

    /** 타이머 없이 tick을 손으로 부르는 Motion. 테스트가 가짜 시계로 쓴다. reduced는 설정 "움직임 줄이기"다. */
    public Motion(LongSupplier nanos, boolean reduced) {
        this(nanos, reduced, d -> { });
    }

    private Motion(LongSupplier nanos, boolean reduced, IntConsumer beat) {
        this.nanos = nanos;
        this.reduced = reduced;
        this.beat = beat;
        born = nanos.getAsLong();
    }

    /** 앱에 하나 두는 Motion. 시스템 시계와 이벤트 스레드에서 도는 javax.swing.Timer 하나로 tick을 부른다. */
    public static Motion swing(boolean reduced) {
        Timer timer = new Timer(FRAME, null);
        Motion m = new Motion(System::nanoTime, reduced, d -> {
            if (d == 0) {
                timer.stop();
            } else {
                timer.setDelay(d);
                if (!timer.isRunning()) {
                    timer.start();
                }
            }
        });
        timer.addActionListener(e -> m.tick());
        return m;
    }

    public long now() { return nanos.getAsLong(); }
    public boolean reduced() { return reduced; }

    /** 펫 움직임의 시각 t(초). 앱에 하나라 두 창의 같은 펫이 같은 박자다. 움직임 줄이기이면 늘 0이다. */
    public double petSeconds() { return reduced ? 0 : (now() - born) / 1e9; }

    /** 지나가는 움직임을 걸고 지금 시각으로 한 번 그린다. 움직임 줄이기이면 끝 값으로 그리고 걸지 않는다. */
    public void play(Anim a) {
        if (reduced) {
            a.step(END);
        } else if (a.step(now())) {
            anims.add(a);
            schedule();
        }
    }

    /** ms 동안 보이는 되풀이 움직임의 칸(펫 칸)을 지나가는 움직임처럼 매 틱 다시 그린다. 펫 단계 반짝임(D-127)이 쓴다. */
    public void rush(int ms) {
        long end = now() + ms * 1_000_000L;
        play(t -> {
            loops.values().stream().filter(l -> l.visible().getAsBoolean()).forEach(l -> l.c().repaint(l.dirty().get()));
            return t < end;
        });
    }

    /** 되풀이 움직임(숨쉬기)을 건다. c가 창에 붙어 보이고 창이 최소화되지 않았을 때만 AMBIENT마다 c.repaint(dirty.get())를 부른다. */
    public void loop(JComponent c, Supplier<Rectangle> dirty) {
        if (c.getClientProperty(Motion.class) == null) {
            c.putClientProperty(Motion.class, this);
            c.addHierarchyListener(e -> {
                watch(c);
                seen();
            });
        }
        watch(c);
        loop(c, dirty, () -> shown(c));
    }

    /**
     * 되풀이 움직임(숨쉬기)을 건다. visible이 참인 동안만 AMBIENT마다 c.repaint(dirty.get())를 부르고, 보이는 것이 없으면 타이머가 선다.
     * 보임이 바뀌면 seen()을 부른다. 창을 띄우지 않는 테스트는 보임을 바꿔 끼운다.
     */
    public void loop(JComponent c, Supplier<Rectangle> dirty, BooleanSupplier visible) {
        loops.put(c, new Loop(c, dirty, visible, new long[] {now()}));
        schedule();
    }

    public void unloop(JComponent c) {
        loops.remove(c);
        schedule();
    }

    /** 보임이 바뀌었을 수 있을 때 부른다. 보이는 되풀이 움직임과 지나가는 움직임이 없으면 타이머가 선다. */
    public void seen() {
        schedule();
    }

    private void watch(JComponent c) {
        Window w = SwingUtilities.getWindowAncestor(c);
        if (w != null && watched.add(w)) {
            w.addWindowStateListener(e -> seen());
        }
    }

    /** 창에 붙어 보이고 그 창이 최소화되지 않았는지. 최소화는 isShowing을 바꾸지 않는다. */
    private static boolean shown(JComponent c) {
        return c.isShowing() && !(SwingUtilities.getWindowAncestor(c) instanceof Frame f && (f.getExtendedState() & Frame.ICONIFIED) != 0);
    }

    /** 타이머가 부르는 한 틱. 테스트는 시계를 옮긴 뒤 이것을 부른다. */
    public void tick() {
        long t = now();
        anims.removeIf(a -> !a.step(t)); // step 안에서 play를 부르지 않는다.
        for (Loop l : List.copyOf(loops.values())) {
            if (!reduced && l.visible().getAsBoolean() && t - l.last()[0] >= AMBIENT * 1_000_000L) {
                l.last()[0] = t;
                l.c().repaint(l.dirty().get());
            }
        }
        schedule();
    }

    /**
     * 설정 "움직임 줄이기"(D-122). 켜는 순간 지나가는 움직임은 끝 값으로 건너뛴다. 끄면 지나간 움직임은 다시 하지 않는다.
     * 보이는 되풀이 움직임은 바뀐 펫 시각으로 한 번 다시 그린다.
     */
    public void setReduced(boolean on) {
        if (on == reduced) {
            return;
        }
        reduced = on;
        if (on) {
            List<Anim> left = List.copyOf(anims);
            anims.clear();
            left.forEach(a -> a.step(END));
        }
        loops.values().stream().filter(l -> l.visible().getAsBoolean()).forEach(l -> l.c().repaint(l.dirty().get()));
        schedule();
    }

    /** 타이머가 도는지와 그 틱 간격. 지나가는 움직임이 있으면 FRAME, 보이는 되풀이 움직임만 있으면 AMBIENT, 멈춤이면 0. */
    public boolean running() { return delay != 0; }
    public int delay() { return delay; }

    private void schedule() {
        boolean ambient = !reduced && loops.values().stream().anyMatch(l -> l.visible().getAsBoolean());
        int d = !anims.isEmpty() ? FRAME : ambient ? AMBIENT : 0;
        if (d != delay) {
            delay = d;
            beat.accept(d);
        }
    }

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
