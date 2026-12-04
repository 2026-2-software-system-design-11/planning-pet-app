package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import planningpet.app.model.AppData;
import planningpet.common.model.AppDay;
import planningpet.common.model.Rules;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.AutoPlaceEvents.Outcome;
import planningpet.schedule.model.AutoPlaceEvents;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Placement;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskEvents;
import planningpet.usage.model.Ref;

/**
 * 자동 배치 결과 창(05, UC-11, 프로토타입 AutoPlaceDialog). 보이는 주의 자동 배치 안을 저장하기 전에 보이고 적용을 눌러야 저장한다.
 * 창 내용과 띄우기를 나눈다(docs/porting/auto-place-dialog.md).
 */
public final class AutoPlaceDialog {
    /** "놓지 못한 일" 칸 맨 아래의 흐린 안내(05 자동 배치 결과 창, 프로토타입 Planner.UNPLACED_HINT). */
    static final String UNPLACED_HINT = "다른 일을 옮기거나, 걸리는 시간을 나누거나, 시각을 정해 보세요";
    /**
     * 프로토타입과 일부러 다름(E-APD-10): 보이는 주의 마지막 날 밤(지금을 5분 단위로 올린 때가 다음 달력 날짜)의 머리 글. 프로토타입은 시작이 끝보다
     * 뒤인 글이다(계획 O5 (b), 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
     */
    static final String NO_TIME_LEFT = "이번 주에는 놓을 시간이 남지 않았어요";
    /** 표 머리 줄과 줄의 높이, 열의 폭(디자인 시스템 10절 자동 배치 결과 창). */
    static final int HEAD_ROW = 32;
    static final int ROW = 36;
    /** 새 표가 보인 뒤 적용을 듣지 않는 시간(D-143). */
    static final int HOLD_MILLIS = 1000;
    private static final int[] WIDTHS = {220, 110, 130, 100};
    final JButton cancel = new JButton("취소");
    final JButton apply = new JButton("적용");
    final JLabel head;
    /** 다른 앱이 바꾸어 다시 계산했을 때 머리 글과 표 사이에 보이는 글(S263, S289). 닫힐 때까지 남는다. */
    final JLabel changed = Ui.hint("다른 창에서 바뀌어 다시 계산했어요");
    final JTable table;
    /** "놓지 못한 일" 칸. 놓지 못한 일이 없으면 null이다. */
    JPanel missed;
    private final JPanel panel = new JPanel(new BorderLayout(0, Theme.GAP));
    private final JScrollPane scroll;
    private final DefaultTableModel model;
    /** 표와 "놓지 못한 일" 칸. */
    private final JPanel middle = new JPanel(new BorderLayout(0, 12));
    private final AppData data;
    private final LocalDate weekStart;
    private Placement placement;
    /** 표를 만든 때. 시각이 지난 것만으로는 창이 스스로 바뀌지 않게 이때로 본다. */
    private LocalDateTime made;
    /** 안과 만든 때를 받아 다른 앱이 바꾸었으면 다시 계산한 안을, 아니면 null을 돌려준다. */
    private BiFunction<Placement, LocalDateTime, Placement> latest = (p, at) -> null;
    /** 떠 있는 동안만 0.5초마다 다른 앱의 저장을 본다(D-157). */
    final Timer watch = TaskDialog.watch(this::follow);
    private Set<Placement.Gone> gone = Set.of();
    /** 사용 기록: 누름 하나의 값, 안을 계산한 시간, 닫힌 길, 같은 창에 다시 보인 수. */
    private final Ref batch = Ref.fresh(Ref.Kind.BATCH);
    private final long calcMs;
    private Outcome outcome = Outcome.APP_CLOSE;
    private int replans;
    /** 안에서 놓지 못한 일의 까닭. 안의 차례다. */
    private List<AutoPlacer.Why> whys = List.of();
    /** 표가 바뀌면 창 크기를 다시 맞춘다. 창을 만들면 그 창을 맞춘다. */
    private Runnable refit = () -> { };
    /** 새 표가 보인 때(shownAt)를 재는 시계와, HOLD_MILLIS 뒤 적용을 다시 켜는 타이머. 검사는 시계를 바꾸고 listen을 부른다. */
    LongSupplier nanos = System::nanoTime;
    final Timer hold = new Timer(20, e -> listen());
    private long shownAt;
    private boolean refocus;
    /** 창 닫기. 창을 만들면 그 창을 닫는다. */
    Runnable close = () -> { };

    /**
     * 보이는 주의 첫날 weekStart와 지금 now의 자동 배치 안(06 18번)을 보인다. 이번 주인지는 지금의 앱 날짜와 설정의 한 주 시작으로 본다.
     * 취소는 닫기만 한다. 적용은 안을 onApply에 넘겨 다시 보일 안을 받으면 그 안을 보이고, 없으면 닫는다.
     */
    public AutoPlaceDialog(AppData data, LocalDate weekStart, LocalDateTime now, Function<Placement, TaskController.Applied> onApply) {
        this.data = data;
        this.weekStart = weekStart;
        head = new JLabel();
        head.setFont(Theme.bold(14));
        head.setIcon(Icons.icon(Icons.Kind.CLOCK, 20, Theme.ICON));
        head.setIconTextGap(8);
        head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(0, 0, 10, 0)));
        // D-43: 결과 표는 보기만 한다. 칸을 고치거나 열을 옮길 수 없다.
        model = new DefaultTableModel(new Object[] {"할 일", "날짜", "시각", "걸리는 시간"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        table.getTableHeader().setReorderingAllowed(false);
        look(table);
        scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getColumnHeader().setOpaque(false);
        hold.setInitialDelay(HOLD_MILLIS);
        apply.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        cancel.addActionListener(e -> {
            outcome = Outcome.CANCEL;
            close.run();
        });
        apply.addActionListener(e -> {
            TaskController.Applied done = onApply.apply(placement);
            gone = done.gone();
            if (done.next() == null) {
                outcome = done.saved() ? Outcome.APPLIED : done.made().failed() ? Outcome.SAVE_FAILED : Outcome.GONE;
                close.run();
            } else {
                renew(done.next(), !AutoPlacer.fits(placement, data.getBook(), made));
            }
        });
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        Card card = new Card(new BorderLayout(0, 10));
        card.add(head, BorderLayout.NORTH);
        middle.setOpaque(false);
        middle.add(scroll, BorderLayout.CENTER);
        JPanel below = new JPanel(new BorderLayout(0, 12));
        below.setOpaque(false);
        changed.setVisible(false);
        below.add(changed, BorderLayout.NORTH);
        below.add(middle, BorderLayout.CENTER);
        card.add(below, BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new BorderLayout());
        JPanel pair = new JPanel(new GridLayout(1, 2, 8, 0));
        pair.add(cancel);
        pair.add(apply);
        buttons.add(pair, BorderLayout.EAST);
        panel.add(buttons, BorderLayout.SOUTH);
        long from = System.nanoTime();
        Placement plan = AutoPlacer.place(data.getBook(), weekStart, now);
        calcMs = (System.nanoTime() - from) / 1_000_000;
        show(plan, now);
    }

    /** 같은 창에 다시 계산한 표를 보인다(D-139). other면 다른 앱이 바꾼 것이라 글도 보인다. */
    private void renew(Placement next, boolean other) {
        if (other) {
            changed.setVisible(true);
        }
        replans++;
        refocus = apply.isFocusOwner();
        show(next, data.now());
        refit.run();
        apply.setEnabled(false);
        shownAt = nanos.getAsLong();
        hold.restart();
    }

    private void follow() {
        Placement next = latest.apply(placement, made);
        if (next != null) {
            renew(next, true);
        }
    }

    /** 창을 띄우고 닫힐 때까지 다른 앱의 저장을 따라간다(D-157). */
    public void during(Runnable open) {
        LocalDateTime shown = data.now();
        data.usage().record(() -> AutoPlaceEvents.shown(batch, placement, since(made, ChronoUnit.MILLIS)));
        TaskDialog.watched(watch, () -> {
            open.run();
            return 0;
        });
        data.usage().record(() -> AutoPlaceEvents.closed(batch, outcome, placement, whys, gone, replans, since(shown, ChronoUnit.SECONDS)));
    }

    /** 앱 시계로 from부터 지금까지. 컴퓨터 시각을 뒤로 돌렸으면 0이다. */
    private long since(LocalDateTime from, ChronoUnit unit) {
        return Math.max(0, unit.between(from, data.now()));
    }

    /** 다른 앱의 저장을 보고 있는지. 앱에서 여는 검사가 본다. */
    public boolean watching() {
        return watch.isRunning();
    }

    /** 새 표가 보인 지 1초가 지났으면 적용을 다시 듣는다(D-143). 흐려지며 옮겨 간 초점은 적용으로 돌려준다. */
    void listen() {
        if (nanos.getAsLong() - shownAt > HOLD_MILLIS * 1_000_000L) {
            hold.stop();
            apply.setEnabled(!placement.placed().isEmpty());
            if (refocus && !cancel.isFocusOwner()) {
                apply.requestFocusInWindow();
            }
        }
    }

    /** now에 만든 안 p로 머리 글, 표, "놓지 못한 일" 칸, 적용의 흐림을 다시 놓는다. */
    private void show(Placement p, LocalDateTime now) {
        placement = p;
        made = now;
        boolean thisWeek = Rules.weekStart(AppDay.of(now), data.getWeekStart()).equals(weekStart);
        head.setText(head(weekStart, thisWeek, AutoPlacer.earliest(now)));
        model.setRowCount(0);
        for (Placement.Placed x : p.placed()) {
            int minutes = x.task().getDurationMinutes();
            LocalTime end = x.start().plusMinutes(minutes);
            model.addRow(new Object[] {x.task().getTitle(), day(x.day()),
                    x.start() + " ~ " + (end.equals(LocalTime.MIDNIGHT) ? "24:00" : end), minutes + "분"});
        }
        scroll.setPreferredSize(new Dimension(560, HEAD_ROW + ROW * model.getRowCount()));
        apply.setEnabled(!p.placed().isEmpty());
        if (missed != null) {
            middle.remove(missed);
        }
        whys = p.unplaced().stream().map(t -> AutoPlacer.why(t, data.getBook(), weekStart, now)).toList();
        missed = p.unplaced().isEmpty() ? null : unplaced();
        if (missed != null) {
            middle.add(missed, BorderLayout.SOUTH);
        }
    }

    /**
     * 앱의 결과 창(seq-uc11). 적용은 applyPlacement로 저장하고 놓은 일을 shown(일정관리의 놓인 블록 보이기, D-89)에 넘긴다. 프로토타입은
     * controller가 놓은 일을 들고 있다가 다음 refresh가 꺼내 썼다(takePlaced). thinking은 사용 기록에만 쓴다.
     */
    public static AutoPlaceDialog of(AppData data, LocalDate weekStart, LocalDateTime now, boolean thinking, TaskController tasks,
            Consumer<List<Task>> shown) {
        AutoPlaceDialog[] box = new AutoPlaceDialog[1];
        AutoPlaceDialog a = new AutoPlaceDialog(data, weekStart, now, p -> {
            // 프로토타입과 일부러 다름(E-APD-8): 저장에 실패해 되돌린 일은 시각이 없어 내리기와 진하게 보이기를 건너뛰고 닫는다(O2, 05, 06이
            // 정하지 않음, 페르소나 투표 전 잠정).
            TaskController.Applied done = tasks.applyPlacement(p, new TaskEvents.Way(TaskEvents.Via.AUTO_PLACE, box[0].batch, null));
            if (done.saved()) { // 다른 앱이 처음부터 시작했으면 앱의 데이터는 앞의 값이라 놓은 일에 시각이 없다(D-153).
                shown.accept(p.placed().stream().map(x -> data.getBook().find(x.task().getId())).filter(Task::timed).toList());
            }
            return done;
        });
        box[0] = a;
        a.latest = tasks::latest;
        data.usage().record(() -> AutoPlaceEvents.pressed(a.batch, a.placement, a.calcMs,
                ChronoUnit.WEEKS.between(Rules.weekStart(AppDay.of(now), data.getWeekStart()), weekStart), thinking));
        return a;
    }

    /**
     * 표 모양(디자인 시스템 10절): 머리 줄은 바탕 없이 굵은 12 INK_SUB와 아래 CARD_EDGE 선, 줄은 세로선 없이 CARD_EDGE 가로선, 할 일은 14 INK, 시각은 굵은
     * 13 INK, 날짜와 걸리는 시간은 13 INK_SUB, 걸리는 시간만 오른쪽 맞춤이다. 고른 줄은 MINT_SOFT이고 칸 초점 테두리는 그리지 않는다.
     */
    private static void look(JTable t) {
        t.setRowHeight(ROW);
        t.setShowVerticalLines(false);
        t.setGridColor(Theme.CARD_EDGE);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setOpaque(false);
        t.setSelectionBackground(Theme.MINT_SOFT);
        t.setSelectionForeground(Theme.INK);
        t.getTableHeader().setOpaque(false);
        Border pad = BorderFactory.createEmptyBorder(0, 10, 0, 10);
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(table, value, selected, false, row, col);
                setBorder(pad);
                setOpaque(selected);
                setFont(col == 0 ? Theme.font(14) : col == 2 ? Theme.bold(13) : Theme.font(13));
                setForeground(col == 0 || col == 2 ? Theme.INK : Theme.INK_SUB);
                setHorizontalAlignment(col == 3 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return this;
            }
        });
        t.getTableHeader().setDefaultRenderer((table, value, selected, focus, row, col) -> {
            JLabel l = new JLabel(String.valueOf(value), col == 3 ? SwingConstants.RIGHT : SwingConstants.LEFT) {
                @Override
                public Dimension getPreferredSize() {
                    return new Dimension(super.getPreferredSize().width, HEAD_ROW);
                }
            };
            l.setForeground(Theme.INK_SUB);
            l.setFont(Theme.bold(12));
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE), pad));
            return l;
        });
        for (int i = 0; i < WIDTHS.length; i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(WIDTHS[i]);
        }
    }

    /**
     * 위쪽 글(05). 이번 주면 지금을 5분 단위로 올린 때가 09:00 뒤일 때 그때부터, 아니면 그날 09:00부터다. 다른 주는 첫날 09:00부터다. 끝은
     * 주의 마지막 날이다. 시작 날이 끝 뒤면 NO_TIME_LEFT다.
     */
    static String head(LocalDate weekStart, boolean thisWeek, LocalDateTime earliest) {
        LocalDateTime start = thisWeek && earliest.toLocalTime().isAfter(LocalTime.of(9, 0)) ? earliest
                : (thisWeek ? earliest.toLocalDate() : weekStart).atTime(9, 0);
        LocalDate last = weekStart.plusDays(6);
        if (start.toLocalDate().isAfter(last)) {
            return NO_TIME_LEFT;
        }
        return day(start.toLocalDate()) + " " + start.toLocalTime() + "부터 " + day(last) + "까지, 할 일마다 그 날짜(기간 할 일은 기간) 안의 빈 시간에 놓았어요";
    }

    /** D-76: 표 아래 "놓지 못한 일" 칸. 일마다 굵은 제목과 날짜 글, 그 아래 빨간 까닭이고 맨 아래에 흐린 안내를 붙인다. */
    private JPanel unplaced() {
        JPanel box = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.SURFACE_MUTED);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.BUBBLE_RADIUS, Theme.BUBBLE_RADIUS);
                g.setColor(Theme.CARD_EDGE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.BUBBLE_RADIUS, Theme.BUBBLE_RADIUS);
                g.dispose();
            }
        };
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
        box.setName("놓지 못한 일");
        JLabel title = new JLabel("놓지 못한 일");
        title.setFont(Theme.bold(13));
        box.add(title);
        for (int i = 0; i < whys.size(); i++) {
            Task t = placement.unplaced().get(i);
            JLabel line = new JLabel("<html><div style='width:400px'><b>" + Ui.esc(t.getTitle()) + "</b> " + AutoPlacer.dateText(t)
                    + "<br><font color='" + Theme.hex(Theme.SUNDAY) + "'>" + AutoPlacer.reason(t, whys.get(i)) + "</font></div></html>");
            line.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
            box.add(line);
        }
        JLabel hint = Ui.hint(UNPLACED_HINT);
        hint.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        box.add(hint);
        return box;
    }

    /** 놓을 일이 없어 닫은 까닭(D-139). 앱 창이 짧은 글로 보인다(D-150). */
    public Set<Placement.Gone> gone() {
        return gone;
    }

    /** 창 내용. 앱에서 여는 검사가 단추를 찾는다. */
    public JComponent content() {
        return panel;
    }

    /**
     * 창(프로토타입 open): 메인 창 내용 root가 든 앱 창 위의 앱 모달 창 "자동 배치 결과"이고 root 가운데에 둔다. 기본 단추와 Esc는 걸지
     * 않는다(계획 4절 Q12). headless 검사는 창을 만들 수 없다.
     */
    public JDialog dialog(JComponent root) {
        JDialog d = AppIcon.on(new JDialog(SwingUtilities.getWindowAncestor(root), "자동 배치 결과", Dialog.ModalityType.APPLICATION_MODAL));
        d.setContentPane(panel);
        close = d::dispose;
        d.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                outcome = Outcome.WINDOW_CLOSE;
            }
        });
        refit = () -> {
            d.pack();
            GraphicsConfiguration gc = d.getGraphicsConfiguration();
            Insets screen = Toolkit.getDefaultToolkit().getScreenInsets(gc);
            Insets frame = d.getInsets();
            fit(gc.getBounds().height - screen.top - screen.bottom - frame.top - frame.bottom);
            d.pack();
        };
        refit.run();
        d.setLocationRelativeTo(root);
        return d;
    }

    /**
     * 창 내용의 바라는 높이가 room을 넘으면 넘는 만큼 표 스크롤 판을 줄인다(머리 줄은 남긴다). 넘치는 줄은 표의 스크롤로 보여 단추 줄이 화면
     * 안에 남는다(디자인 시스템 10절, auto-place-dialog.md E-APD-11). room은 창이 뜨는 화면의 쓸 수 있는 높이에서 창 틀을 뺀 값이다.
     */
    void fit(int room) {
        int over = panel.getPreferredSize().height - room;
        if (over > 0) {
            Dimension z = scroll.getPreferredSize();
            scroll.setPreferredSize(new Dimension(z.width, Math.max(HEAD_ROW, z.height - over)));
        }
    }

    private static String day(LocalDate d) {
        return d.getMonthValue() + "월 " + d.getDayOfMonth() + "일";
    }
}
