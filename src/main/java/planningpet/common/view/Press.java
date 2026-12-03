package planningpet.common.view;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * 누를 수 있는 부품 하나의 눌림 진행값 p(0은 쉼, 1은 다 눌림, design-system.md 11절, D-122). 눌림이 시작되면 지금 값에서 1로 PRESS_IN,
 * 끝나면 PRESS_HOLD가 지난 뒤 지금 값에서 0으로 RELEASE 동안 간다. 그림만 따라가고 동작(ActionListener)은 늦추지 않는다.
 */
public final class Press implements Motion.Anim {
    /** Press.use를 부르기 전의 Motion. 움직임 줄이기 꼴이라 눌린 색만 바로 바뀐다(지금까지의 모습). */
    private static final Motion STILL = new Motion(System::nanoTime, true);
    private static Motion motion = STILL;
    private static Predicate<Component> shown = Component::isShowing;

    private final JComponent c;
    /** 지금 값, 지금 구간의 출발 값과 도착 값. */
    private double p, from, to;
    /** 지금 구간의 출발 시각, 눌림이 시작된 시각. */
    private long start, downAt;
    private int length;
    /** 돌아오기 시작할 시각. 기다리는 놓임이 없으면 -1이다. */
    private long releaseAt = -1;
    private boolean down, playing, watched;
    /** 모델(또는 마우스)의 눌림과 코드가 붙잡은 눌림. 둘 중 하나라도 참이면 눌림이다. */
    private boolean input, held;

    private Press(JComponent c) {
        this.c = c;
    }

    /** 앱의 Motion을 쓴다(Main). 창에 붙어 보이는 부품만 움직인다. */
    public static void use(Motion m) {
        use(m, Component::isShowing);
    }

    /** 앱의 Motion과 보임 판단을 쓴다. null이면 처음 Motion이다. 안 보이는 부품의 움직임은 끝 값으로 건너뛴다. */
    public static void use(Motion m, Predicate<Component> visible) {
        motion = m == null ? STILL : m;
        shown = visible;
    }

    public static Motion motion() {
        return motion;
    }

    /** 움직임을 그려도 되는지(창에 붙어 보이는지). */
    public static boolean shown(Component c) {
        return shown.test(c);
    }

    /** 부품 c의 Press. 처음 부르면 만들어 c에 둔다. */
    public static Press of(JComponent c) {
        Press p = (Press) c.getClientProperty(Press.class);
        if (p == null) {
            p = new Press(c);
            c.putClientProperty(Press.class, p);
        }
        return p;
    }

    /** 단추 모델이 눌림이면서 누른 채 안에 있고 켜진 동안을 눌림으로 듣는다. 여러 번 불러도 한 번 단다. */
    public static Press watch(AbstractButton b) {
        Press p = of(b);
        if (!p.watched) {
            p.watched = true;
            b.addChangeListener(e -> p.set(b.getModel().isPressed() && b.getModel().isArmed() && b.isEnabled()));
            // 단추 모델은 액션을 먼저 부르고 눌림 끝을 나중에 알린다. 액션이 모달 창을 열면 그동안 눌린 채 남으므로 액션 전에 놓는다.
            // 모델의 듣는이는 나중에 단 것이 먼저 불려 단추의 액션 듣는이보다 앞선다(QA D1).
            b.getModel().addActionListener(e -> p.set(false));
            // 비활성 부품은 반응하지 않는다. 액션이 단추를 끄면(출석) 흐린 단추가 작은 채 돌아오지 않게 그 순간 쉼 모습이다(QA D4).
            b.addPropertyChangeListener("enabled", e -> {
                if (!b.isEnabled()) {
                    p.cut();
                }
            });
        }
        return p;
    }

    /** 손수 마우스를 받는 부품(달력 칸, 목록 줄, 홈 펫 카드). 왼쪽 단추를 누를 때 시작, 뗄 때나 밖으로 나갈 때 끝이다. more도 c로 듣는다. */
    public static Press watchMouse(JComponent c, JComponent... more) {
        Press p = of(c);
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                p.set(SwingUtilities.isLeftMouseButton(e) && c.isEnabled());
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                p.set(false);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                p.set(false);
            }
        };
        c.addMouseListener(m);
        for (JComponent o : more) {
            o.addMouseListener(m);
        }
        return p;
    }

    /** 눌림을 그 자리에서 0으로 끝낸다(목록 줄을 끌기 시작할 때, motion-spec.md 5.3절). */
    public void cut() {
        input = false;
        down = false;
        go(0, 0, motion.now(), 0);
        p = 0;
        c.repaint();
    }

    /** 모델(또는 마우스)의 눌림이 시작되거나 끝났다. */
    public void set(boolean on) {
        input = on;
        change(input || held);
    }

    /** 코드가 눌린 모습을 붙잡는다(자동 배치의 고민 동안, D-122). 놓으면 모델도 놓여 있을 때 지금 값에서 돌아온다. */
    public void hold(boolean on) {
        held = on;
        change(input || held);
    }

    /** 눌림이 시작되거나 끝났다. 시작과 끝 사이가 1ms보다 짧으면(코드의 doClick) 눌림을 보이지 않는다. */
    private void change(boolean on) {
        if (on == down) {
            return;
        }
        down = on;
        long now = motion.now();
        if (on) {
            downAt = now;
            go(at(now), 1, now, Motion.PRESS_IN);
        } else if (now - downAt < 1_000_000L) {
            go(0, 0, now, 0);
            p = 0;
        } else {
            releaseAt = Math.max(now, downAt + Motion.PRESS_HOLD * 1_000_000L);
        }
        if (!playing) {
            playing = true;
            motion.play(this);
        }
    }

    private void go(double a, double b, long t, int ms) {
        from = a;
        to = b;
        start = t;
        length = ms;
        releaseAt = -1;
    }

    /** 시각 t의 값. 기다리던 놓임의 시각이 지났으면 그때의 값에서 돌아오기 시작한다. */
    private double at(long t) {
        if (releaseAt >= 0 && t >= releaseAt) {
            long r = releaseAt;
            releaseAt = -1;
            go(at(r), 0, r, Motion.RELEASE);
        }
        double x = length == 0 ? 1 : (t - start) / (length * 1e6);
        return from + (to - from) * Motion.standard(x);
    }

    @Override
    public boolean step(long now) {
        p = at(shown.test(c) ? now : Motion.END);
        c.repaint();
        playing = releaseAt >= 0 || p != to;
        return playing;
    }

    /** 마지막으로 그린 눌림 진행값. */
    public double value() {
        return p;
    }

    /** w x h 부품의 지금 배율. 움직임 줄이기이면 1이다. */
    public double scale(int w, int h) {
        return motion.reduced() ? 1 : 1 - (1 - Motion.pressScale(w, h)) * p;
    }

    /** (x, y)부터 w x h의 가운데를 기준으로 지금 배율을 g에 건다. 그림자, 바탕, 글, 초점 고리를 모두 그 안에서 그린다. */
    public void apply(Graphics2D g, double x, double y, int w, int h) {
        double s = scale(w, h);
        if (s == 1) {
            return;
        }
        g.translate(x + w / 2.0, y + h / 2.0);
        g.scale(s, s);
        g.translate(-(x + w / 2.0), -(y + h / 2.0));
    }

    /** 부품 전체에 배율을 건다. */
    public void apply(Graphics2D g) {
        apply(g, 0, 0, c.getWidth(), c.getHeight());
    }

    /** 쉴 때 색에서 눌린 색으로 p만큼 섞은 색. */
    public Color mix(Color rest, Color pressed) {
        return mix(rest, pressed, p);
    }

    /** a에서 b로 t만큼 섞은 색. 채널마다 반올림한다. */
    public static Color mix(Color a, Color b, double t) {
        return new Color(ch(a.getRed(), b.getRed(), t), ch(a.getGreen(), b.getGreen(), t), ch(a.getBlue(), b.getBlue(), t),
                ch(a.getAlpha(), b.getAlpha(), t));
    }

    private static int ch(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }
}
