package planningpet.common.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 앱 창 맨 아래의 짧은 글들(06 36번, D-147). 이벤트 스레드에서만 쓴다. */
public final class ShortNotes {
    static final int GAP = 12;
    static final int BEAT_MILLIS = 50;
    static final long BRIEF = 3_000_000_000L;
    static final long PLAIN = 5_000_000_000L;
    static final long BUTTON = 10_000_000_000L;
    /** 보이는 글들. 아래부터다. */
    final List<Note> notes = new ArrayList<>();
    final Timer timer = new Timer(BEAT_MILLIS, e -> tick());
    final LongSupplier nanos;
    private JLayeredPane pane = new JLayeredPane();
    /** 시간을 마지막으로 센 때. */
    private long last;
    private int holds;
    private Supplier<Rectangle> card = () -> null;

    public ShortNotes() {
        this(System::nanoTime);
    }

    /** 검사가 손으로 옮기는 나노초 시계로 센다. */
    ShortNotes(LongSupplier nanos) {
        this.nanos = nanos;
    }

    /** 창 내용 위에 글을 둔다. */
    public void on(JRootPane root) {
        pane = root.getLayeredPane();
        pane.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                place();
            }
        });
    }

    /** 여러 줄 글을 둘 홈의 달력 카드. 자리는 창 내용에서의 자리이고 홈이 아니면 null이다. 자리가 바뀌면 place를 부른다. */
    public void beside(Supplier<Rectangle> card) {
        this.card = card;
    }

    /** 단추 없는 글을 5초 보인다. */
    public void show(String text) {
        show(text, PLAIN);
    }

    /** 되돌리지 않은 까닭처럼 단추 없는 글을 3초 보인다(D-148). */
    public void brief(String text) {
        show(text, BRIEF);
    }

    private void show(String text, long full) {
        tick();
        for (Note n : notes) {
            if (n.full != BUTTON && n.lines.equals(List.of(text))) {
                n.left = n.full; // 같은 글은 하나다(S440).
                return;
            }
        }
        add(new Note(List.of(text), full));
    }

    /** 글 오른쪽에 단추를 두고 10초 보인다. 누르면 글이 없어진 뒤 act를 한 번 부른다. 누르기 전에 그 글만 없애는 손잡이를 돌려준다(S417). */
    public Runnable show(String text, String button, Runnable act) {
        return show(List.of(text), button, act);
    }

    /** 위와 같고 글이 여러 줄이다. 줄마다 라벨 하나다. */
    public Runnable show(List<String> lines, String button, Runnable act) {
        Note note = new Note(lines, BUTTON);
        note.button.putClientProperty("html.disable", Boolean.TRUE);
        note.button.setText(button);
        note.button.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
        if (lines.size() == 1) {
            // 위아래 여백을 상자와 단추로 나눠 단추 없는 한 줄과 같은 높이다(S492).
            note.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 6));
        }
        note.button.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        note.button.setFont(Theme.bold(12));
        note.button.setForeground(Theme.TASK_TEXT);
        note.button.addActionListener(e -> {
            if (notes.contains(note)) {
                remove(note);
                act.run();
            }
        });
        note.add(note.button, BorderLayout.EAST);
        add(note);
        return () -> remove(note);
    }

    private void add(Note note) {
        tick();
        notes.add(note);
        pane.add(note, JLayeredPane.PALETTE_LAYER);
        place();
        timer.start();
    }

    /** 지난 시간을 세고 다 된 글을 없앤다. */
    void tick() {
        long now = nanos.getAsLong();
        notes.forEach(n -> n.spend(held() ? 0 : now - last));
        last = now;
        List.copyOf(notes).stream().filter(n -> n.left <= 0).forEach(this::remove);
    }

    private void remove(Note note) {
        notes.remove(note);
        pane.remove(note);
        place();
        if (notes.isEmpty()) {
            timer.stop();
        }
    }

    /** 앱 창을 버릴 때 남은 글을 없애고 시간을 그만 센다(D-153). */
    public void clear() {
        List.copyOf(notes).forEach(this::remove);
    }

    /** 창을 띄우는 dialog가 끝날 때까지 모든 글의 시간을 멈춘다. */
    public void hold(Runnable dialog) {
        hold(() -> {
            dialog.run();
            return null;
        });
    }

    /** 창을 띄우고 답을 돌려주는 dialog가 끝날 때까지 모든 글의 시간을 멈춘다. */
    public <T> T hold(Supplier<T> dialog) {
        tick();
        holds++;
        try {
            return dialog.get();
        } finally {
            tick();
            holds--;
        }
    }

    /** 시간이 멈춰 있는지. */
    public boolean held() {
        return holds > 0;
    }

    /** 첫 글을 창 맨 아래에서 GAP 위에, 다음 글을 바로 위에 놓는다. 가운데이고, 홈의 여러 줄 글과 그 위의 글은 달력 카드의 왼쪽 끝이다. */
    public void place() {
        Rectangle home = card.get();
        boolean left = false;
        int bottom = pane.getHeight() - GAP;
        for (Note n : notes) {
            left |= home != null && n.lines.size() > 1;
            Dimension size = n.getPreferredSize();
            bottom -= size.height;
            n.setBounds(left ? home.x : (pane.getWidth() - size.width) / 2, bottom, size.width, size.height);
            n.revalidate();
        }
        pane.repaint();
    }

    /** 글 하나. */
    final class Note extends Card {
        final List<String> lines;
        final List<JLabel> labels;
        /** 첫 줄. */
        final JLabel text;
        final JButton button = new JButton();
        private final JPanel rows = new JPanel(new GridBagLayout());
        private final long full;
        private long left;
        private boolean hover;

        Note(List<String> lines, long full) {
            super(new BorderLayout(8, 0), Theme.BUBBLE_RADIUS);
            this.full = full;
            left = full;
            this.lines = List.copyOf(lines);
            labels = lines.stream().map(Note::label).toList();
            text = labels.get(0);
            rows.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.weightx = 1;
            c.anchor = GridBagConstraints.WEST;
            labels.forEach(l -> rows.add(l, c));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 6));
            add(rows, BorderLayout.CENTER);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    tick();
                    hover = true;
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    // 단추 위로 간 것이면 아직 글 위다. 창이 없으면 마우스의 자리를 묻지 않는다.
                    if (!isShowing() || getMousePosition(true) == null) {
                        leave();
                    }
                }
            };
            addMouseListener(mouse);
            button.addMouseListener(mouse);
        }

        private static JLabel label(String line) {
            JLabel l = new JLabel();
            // 제목이 <html>로 시작해도 적힌 글자를 그린다. 글보다 먼저 넣어야 듣는다.
            l.putClientProperty("html.disable", Boolean.TRUE);
            l.setText(line);
            l.setFont(Theme.font(12));
            return l;
        }

        private void leave() {
            tick();
            hover = false;
            left = full;
        }

        private void spend(long gone) {
            if (hover && away()) {
                hover = false;
                left = full;
            }
            left -= hover ? 0 : gone;
        }

        /** 나간 사건 없이 마우스가 떠났는지: 창을 숨기거나 최소화했거나 글이 마우스 밑에서 옮겨졌다. */
        private boolean away() {
            Window w = SwingUtilities.getWindowAncestor(this);
            return w != null && (!w.isShowing() || w instanceof Frame f && (f.getExtendedState() & Frame.ICONIFIED) != 0
                    || getMousePosition(true) == null);
        }
    }
}
