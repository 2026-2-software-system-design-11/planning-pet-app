package planningpet.schedule.view;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.Ellipse2D;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.PerfEvents.Op;
import planningpet.common.model.Rules;
import planningpet.common.view.Breath;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetState;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.pet.view.PetFlash;
import planningpet.pet.view.PetRigArt;
import planningpet.reward.controller.RewardController;
import planningpet.reward.model.Level;
import planningpet.schedule.model.AutoPlaceEvents.Cause;
import planningpet.schedule.model.AutoPlaceEvents;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.DefaultDates;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.ListEvents;
import planningpet.schedule.model.Screen;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TimetableLayout;

/**
 * 일정관리(05 일정관리, UC-10, UC-11). 위 줄, 가운데 시간표, 오른쪽 "시각 없는 할 일" 카드다. 옮기는 몫은
 * docs/porting/schedule.md S5c, S5c2(시간표 누르기, 처음 보이는 자리), S5d(말풍선, 펫 자리, 놓인 블록 보이기).
 */
public final class ScheduleScreen extends JPanel {
    private static final String WEEK = "월화수목금토일";
    private final AppData data;
    private final AppController app;
    private final Clock clock;
    /** 펫 말(AppController.getBubble()). 보이는 중에 새 말이 생겼는지 본다. */
    private final Bubble talk;
    private final PetTalk words;
    final TimetablePanel table;
    final JPanel header = new JPanel(new GridLayout(1, 7));
    final JLabel range = new JLabel("", SwingConstants.CENTER);
    final JButton prev = new JButton("<");
    final JButton next = new JButton(">");
    /** D-60: 이번 주를 보고 있으면 흐리다. */
    final JButton today = new JButton("오늘");
    final JButton autoPlace = new JButton("자동 배치");
    final JButton add = new JButton("일정 추가");
    private final JLabel untimedHead = new JLabel("시각 없는 할 일");
    final TaskRows untimed;
    final JScrollPane scroll;
    /** 오른쪽 카드 아래 펫 말풍선(D-39, 06 16번 SCHEDULE_HINT). */
    final JLabel bubble = Ui.bubble();
    final PetSpot pet;
    /** 마지막 refresh에서 본 새 말 수. */
    private int lastTalk;
    /** 주를 옮겨 다음 말을 SCHEDULE_HINT로 해야 한다. */
    private boolean showHint = true;
    /** 보이는 주의 첫날(06 데이터 절의 한 주, D-91). */
    private LocalDate start;
    private boolean wasShown;
    /** 마지막으로 그린 앱 날짜와, 그 뒤 창을 닫고 아직 열지 않았는지(D-132). */
    private LocalDate day;
    private boolean closed;
    /** 주를 옮겨 처음 보이는 자리로 내려야 한다(D-89). */
    private boolean scrollPending;
    /** 지난번에 그릴 때 되돌릴 놓기가 있었는가(D-138). */
    private boolean undoable;
    /** 목록 줄의 연필, 휴지통, 시계 단추와 시간표 블록의 두 번 누르기, 메뉴. 창은 S4와 S5f가 넣는다. */
    public BiConsumer<Task, By> onEdit = (t, by) -> { };
    public BiConsumer<Task, By> onDelete = (t, by) -> { };
    public TaskRows.TimeOpener onTime = (t, day, at, by) -> { };
    /**
     * D-99: 목록 줄을 시간표에 놓으면 할 일, 놓은 날, 손을 놓은 자리의 분을 받아 놓은 자리 옆 글을 돌려주고(취소면 null), 그 글 상자의
     * "되돌리기"를 불러 남은 날의 글을 받는다. 처음은 아무것도 하지 않는다. TaskController.placeAt과 undoPlace는 C2b가 넣는다(docs/porting/drag.md C2f).
     */
    public TaskRows.Placer onPlace = (t, day, minute) -> null;
    public Supplier<String> onUndo = () -> null;
    /** "일정 추가"를 누르면 06 14번의 날을 받는다. 일정 입력 창은 S5g(#692)가 넣는다. */
    public BiConsumer<LocalDate, From> openAdd = (day, from) -> { };
    /** "자동 배치"를 누르면 보이는 주의 첫날을 받는다. 결과 창은 S6이 넣는다. */
    public Consumer<LocalDate> openAutoPlace = start -> { };
    /** 주를 옮긴 뒤 다시 그린다. Main이 앱 창의 redraw를 넣는다(Theme.clear까지 돈다). */
    public Runnable redraw = this::refresh;
    /** 앱 창이 이 화면을 고른 채인지(settings.md S10c와 같은 꼴). Main이 넣는다. */
    public BooleanSupplier shown = () -> true;
    private Motion motion; // 앱의 움직임 시계. 숨쉬기와 자동 배치 전 고민이 쓴다.
    /** 지금 하는 자동 배치 전 고민(design-system.md 11절, D-122). null이면 고민 중이 아니다. */
    private Think think;
    /** 고민 끝에 창 띄우기를 넘기는 곳. 고민은 Motion 틱 안에서 끝나 앱은 모달 창을 다음 이벤트 차례에 연다. 창 없는 테스트는 바로 부른다. */
    public Consumer<Runnable> later = SwingUtilities::invokeLater;
    /** 이 화면이 창에 붙어 보이고 창이 최소화되지 않았는지. 창 없는 테스트가 바꿔 끼운다. */
    public BooleanSupplier showing = this::showingNow;
    /** 앱 창이 활성 창인지. 앱의 다른 창이나 다른 앱이 앞에 오면 거짓이다(#718 QA S-1). 창 없는 테스트가 바꿔 끼운다. */
    public BooleanSupplier active = () -> SwingUtilities.getWindowAncestor(this) instanceof Window w && w.isActive();

    /**
     * app은 말풍선이 읽는 펫 말, clock은 처음 보이는 자리와 자동 배치의 지금이다. 데이터 변경 알림에 refresh를 거는 일은 화면을 넣는
     * 쪽(Main)이 한다.
     */
    public ScheduleScreen(AppData data, AppController app, RewardController reward, Clock clock) {
        super(new BorderLayout(8, 8));
        this.data = data;
        this.clock = clock;
        this.app = app;
        this.talk = app.getBubble();
        this.words = new PetTalk(data);
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 12));
        day = data.today();
        start = thisWeekStart();
        table = new TimetablePanel(data, reward, (t, by) -> onEdit.accept(t, by), (t, by) -> onDelete.accept(t, by));
        untimed = new TaskRows(data, reward, (t, by) -> onEdit.accept(t, by), (t, by) -> onDelete.accept(t, by),
                (t, day, at, by) -> onTime.open(t, day, at, by));
        untimed.dropOn = table;
        untimed.place = (t, day, minute) -> onPlace.place(t, day, minute);
        untimed.undo = () -> onUndo.get();
        untimed.deleted = app::deleted;
        untimed.catchUp = app::peek;
        prev.addActionListener(e -> press(ListEvents.WeekVia.PREV, start.minusWeeks(1)));
        next.addActionListener(e -> press(ListEvents.WeekVia.NEXT, start.plusWeeks(1)));
        today.addActionListener(e -> press(ListEvents.WeekVia.TODAY, thisWeekStart()));
        // D-122: 고민 중에 다시 누르면 무시하고, 데이터가 바뀌면 멈춘다.
        autoPlace.addActionListener(e -> {
            if (think == null) {
                openAutoPlace.accept(start);
            }
        });
        data.onChange(() -> stopThink(Cause.DATA));
        add.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        add.setIcon(Icons.icon(Icons.Kind.PLUS, 14, Theme.ON_PRIMARY));
        add.setIconTextGap(6);
        add.addActionListener(e -> openAdd.accept(DefaultDates.forAdd(Screen.SCHEDULE, null, start, data.today()), From.SCHEDULE_BUTTON));
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(Ui.flow(prev, range, next, today), BorderLayout.WEST);
        bar.add(Ui.flow(autoPlace, add), BorderLayout.EAST);
        // D-44: 시간표 블록 색의 뜻.
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(bar, BorderLayout.NORTH);
        top.add(Ui.flow(swatch(Theme.TRACK, "고정 일정"), swatch(Theme.MINT_SOFT, "할 일"), swatch(Theme.DAY, "끝냄")),
                BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        scroll = new JScrollPane(table, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_EDGE, 1));
        scroll.setColumnHeaderView(header);
        scroll.getViewport().setViewPosition(new Point(0, 8 * TimetablePanel.HOUR));
        Card tableCard = new Card(new BorderLayout());
        tableCard.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        tableCard.add(scroll);
        add(tableCard, BorderLayout.CENTER);
        Card side = new Card(new BorderLayout(0, 8));
        side.setPreferredSize(new Dimension(252, 0));
        untimedHead.setFont(Theme.heavy(15));
        untimedHead.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(0, 0, 8, 0)));
        side.add(untimedHead, BorderLayout.NORTH);
        JScrollPane sideScroll = new JScrollPane(untimed, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sideScroll.setBorder(BorderFactory.createEmptyBorder());
        side.add(sideScroll, BorderLayout.CENTER);
        JPanel petCorner = new JPanel(new BorderLayout());
        petCorner.add(bubble, BorderLayout.NORTH);
        pet = new PetSpot(data);
        petCorner.add(pet, BorderLayout.CENTER);
        side.add(petCorner, BorderLayout.SOUTH);
        add(side, BorderLayout.EAST);
    }

    /** 오른쪽 아래 펫이 앱의 Motion 시계로 숨쉰다(design-system.md 11절). */
    public void motion(Motion m) {
        motion = m;
        pet.breath.use(m);
    }

    /**
     * 자동 배치 결과 창을 펫의 고민(design-system.md 11절, D-122) 뒤에 띄운다. 창은 부르는 쪽이 누른 때 만들어 show에 담는다. 움직임
     * 줄이기, Motion 없음, 일정관리가 안 보임(창 없는 테스트, 코드의 doClick)이면 고민 없이 바로 띄운다.
     */
    public void think(Runnable show) {
        if (!thinks()) {
            show.run();
            return;
        }
        think = new Think(show);
        motion.play(think);
    }

    /** think가 지금 고민 동작을 시작하는가. */
    public boolean thinks() {
        return motion != null && !motion.reduced() && seen();
    }

    /** 고민을 끝낸다. 창을 띄우기 전이면 띄우지 않는다(D-122 C1). 펫은 쉼 모습으로 돌아간다. */
    private void stopThink(Cause cause) {
        if (think != null) {
            think.stopped(cause);
            think = null;
            pet.thinkMs = -1;
            pet.repaint();
            Press.of(autoPlace).hold(false); // 단추가 160ms 동안 돌아온다.
        }
    }

    /** 고민을 이어 가도 되는지: 일정관리를 고른 채 보이고 앱 창이 활성 창이다(D-122 C1, #718 QA S-1). */
    private boolean seen() {
        return shown.getAsBoolean() && showing.getAsBoolean() && active.getAsBoolean();
    }

    private boolean showingNow() {
        return isShowing() && !(SwingUtilities.getWindowAncestor(this) instanceof Frame f && (f.getExtendedState() & Frame.ICONIFIED) != 0);
    }

    /** 고민 하나. 일정관리가 안 보이면 멈추고, THINK가 지나면 쉼 모습으로 돌아가며 창을 띄운다. 멈춘 고민은 다음 틱에 빠진다. */
    private final class Think implements Motion.Anim {
        private final Runnable show;
        private final long from = motion.now();

        Think(Runnable show) {
            this.show = show;
            Press.of(autoPlace).hold(true); // 고민 동안 단추가 눌린 모습이다(D-122).
        }

        @Override
        public boolean step(long now) {
            if (think != this) {
                return false;
            }
            if (!seen()) {
                stopped(shown.getAsBoolean() ? Cause.WINDOW : Cause.SCREEN);
                end(() -> { });
                return false;
            }
            double ms = (now - from) / 1e6;
            if (ms < Motion.THINK) {
                pet.thinkMs = ms;
                pet.repaint();
                return true;
            }
            end(show);
            return false;
        }

        void stopped(Cause cause) {
            long ms = Math.max(0, (motion.now() - from) / 1_000_000);
            data.usage().record(() -> AutoPlaceEvents.stopped(cause, ms));
        }

        /** 고민을 끝낸다. 틱 안에서는 play와 모달 창을 부를 수 없어 단추 놓기와 then을 later로 넘긴다. */
        private void end(Runnable then) {
            think = null;
            pet.thinkMs = -1;
            pet.repaint();
            later.accept(() -> {
                Press.of(autoPlace).hold(false);
                then.run();
            });
        }
    }

    /** 보이는 주의 첫날. */
    public LocalDate weekStart() {
        return start;
    }

    /** 시간표 맨 위가 앱 하루의 분 minute이 되게 내린다. 끝을 넘지 않는다. */
    public void scrollTo(int minute) {
        int view = scroll.getViewport().getExtentSize().height;
        int max = Math.max(0, table.getPreferredSize().height - view);
        int y = Math.min(Math.max(0, minute * TimetablePanel.HOUR / 60), max);
        scroll.getViewport().setViewPosition(new Point(0, y));
    }

    /** 시간표 맨 위의 앱 하루의 분. */
    public int topMinute() {
        return (int) Math.round(scroll.getViewport().getViewPosition().y * 60.0 / TimetablePanel.HOUR);
    }

    /**
     * 자동 배치로 놓인 블록을 보인다(D-89): 가장 이른 블록의 60분 앞으로 내리고 2초 동안 진하게 그린다. 놓인 일이 없으면 그대로다.
     * 자동 배치 결과 창(S6)이 적용한 뒤 부른다.
     */
    public void showPlaced(List<Task> placed) {
        if (placed.isEmpty()) {
            return;
        }
        scrollTo(placed.stream().mapToInt(Task::startMinute).min().getAsInt() - 60);
        table.flash(placed);
    }

    /** 오늘이 든 주의 첫날(설정의 한 주 시작, D-91). */
    private LocalDate thisWeekStart() {
        return Rules.weekStart(data.today(), data.getWeekStart());
    }

    /** 색 뜻 하나: 12x12 색 칸과 12 크기 글. */
    private static JLabel swatch(Color color, String text) {
        JLabel l = new JLabel(text, new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(color);
                g.fillRect(x, y, 12, 12);
                g.setColor(Theme.CARD_LINE);
                g.drawRect(x, y, 11, 11);
            }

            @Override
            public int getIconWidth() {
                return 12;
            }

            @Override
            public int getIconHeight() {
                return 12;
            }
        }, JLabel.LEFT);
        l.setFont(Theme.font(12));
        return l;
    }

    /** 단추로 주를 옮긴다. 다시 그리기가 옮긴 주까지 본 뒤에 기록한다. */
    private void press(ListEvents.WeekVia via, LocalDate week) {
        move(week);
        data.usage().record(() -> ListEvents.weekMoved(via, start, thisWeekStart()));
    }

    /** 보이는 주를 newStart로 옮기고 다시 그린다. 다음 refresh가 처음 보이는 자리로 내린다(D-89). */
    public void move(LocalDate newStart) {
        stopThink(Cause.WEEK); // D-122: 고민 중에 보이는 주가 바뀌면 멈춘다.
        start = newStart;
        showHint = true;
        table.note.close();
        scrollPending = true;
        redraw.run();
    }

    /** 기간 글, 요일 머리, "오늘"과 "자동 배치" 단추, 오른쪽 목록, 시간표를 보이는 주로 다시 그린다. */
    public void refresh() {
        boolean can = data.getBook().canUndoPlace();
        if (undoable && !can && table.note.undo.isVisible()) {
            table.note.close(); // 이 앱의 변경으로 되돌릴 날이 없어졌다(D-138).
        }
        undoable = can;
        // D-91: 한 주 시작을 바꾸면 보던 주의 첫날이 든 새 주로 바꾼다.
        start = Rules.weekStart(start, data.getWeekStart());
        followDay();
        table.monday = start;
        boolean thisWeek = start.equals(thisWeekStart());
        today.setEnabled(!thisWeek);
        today.setToolTipText(thisWeek ? "이번 주를 보고 있어요" : null);
        LocalDate last = start.plusDays(6);
        range.setText("<html><b>" + start.getMonthValue() + "월 " + start.getDayOfMonth() + "일 ~ "
                + last.getMonthValue() + "월 " + last.getDayOfMonth() + "일</b></html>");
        header.removeAll();
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(6, TimetablePanel.GUTTER, 6, 0)));
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            int dow = d.getDayOfWeek().getValue();
            boolean isToday = d.equals(data.today());
            JLabel label = new JLabel(WEEK.charAt(dow - 1) + " " + d.getDayOfMonth(), SwingConstants.CENTER) {
                @Override
                protected void paintComponent(Graphics graphics) {
                    if (isToday) {
                        Graphics2D g2 = (Graphics2D) graphics.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(Theme.DAY_SELECTED);
                        g2.fillRoundRect(4, 0, getWidth() - 8, getHeight(), 10, 10);
                        g2.dispose();
                    }
                    super.paintComponent(graphics);
                }
            };
            label.setOpaque(false);
            label.setFont(isToday ? Theme.heavy(13) : Theme.bold(13));
            label.setForeground(isToday ? Theme.ICON : dow == 7 ? Theme.SUNDAY : dow == 6 ? Theme.SATURDAY : Theme.INK);
            header.add(label);
        }
        var rowsList = data.getBook().untimedOfWeek(start);
        untimedHead.setText("시각 없는 할 일 (" + rowsList.size() + ")");
        untimed.show(rowsList);
        LocalDateTime now = LocalDateTime.now(clock);
        table.nowMinute = dayMinute(now);
        int targets = app.perf().time(Op.AUTO_PLACE, () -> AutoPlacer.place(data.getBook(), start, now)).count();
        autoPlace.setEnabled(targets > 0);
        boolean visible = shown.getAsBoolean();
        // D-39: 화면을 열거나 주를 옮기면 SCHEDULE_HINT, 보이는 중에 바뀌면 새 펫 말이 있을 때 그 말, 없으면 SCHEDULE_HINT다. 다시 쓴
        // 말은 새 말이 아니다(D-106). 숨은 동안은 글을 두되 본 말 수는 따라간다. 새 말은 일정 밖의 말(출석, 브리핑)도 보인다(열린 선택
        // O3, 05, 06이 정하지 않음, 페르소나 투표 전 잠정, README.md 일정관리 절).
        boolean newTalk = talk.getNewLines() != lastTalk;
        lastTalk = talk.getNewLines();
        if (visible) {
            boolean newHint = !wasShown || showHint;
            String text = newHint || !newTalk ? words.say(Situation.SCHEDULE_HINT, targets) : talk.getLine();
            if (newHint) {
                data.usage().record(() -> PetEvents.spoke(PetEvents.Spoken.SCHEDULE_HINT, PetEvents.Balloon.SCHEDULE, PetEvents.Trigger.SCREEN));
            }
            bubble.setText("<html><div style='width:150px'>" + Ui.esc(text) + "</div></html>");
            showHint = false;
        }
        // D-89: 화면을 열거나 주를 옮기면 처음 보이는 자리로 내린다. 데이터만 바뀌면 그대로다.
        if (visible && (!wasShown || scrollPending)) {
            scrollTo(TimetableLayout.top(start, now));
            scrollPending = false;
        }
        // 다른 화면으로 가면 놓은 자리 옆 글 상자를 닫는다(05 일정관리 "끌어 놓기").
        if (!visible) {
            table.note.close();
            untimed.lost.close();
        }
        wasShown = visible;
        table.repaint();
        pet.repaint();
        header.revalidate();
    }

    /** 창을 닫았다(D-132). Main이 닫기 버튼에 잇는다. */
    public void windowClosed() {
        closed = true;
    }

    /**
     * 앱 날짜가 바뀌었고 보던 주가 옛 이번 주였거나 창을 닫아 두었으면 새 이번 주로 옮긴다(06 23번, D-132). 사람이 옮긴 것이 아니라
     * 말풍선은 주를 옮긴 것으로 보지 않는다.
     */
    private void followDay() {
        LocalDate now = data.today();
        LocalDate week = thisWeekStart();
        if (!now.equals(day) && !start.equals(week) && (closed || start.equals(Rules.weekStart(day, data.getWeekStart())))) {
            start = week;
            table.note.close();
            scrollPending = true;
        }
        day = now;
        if (app.isWindowVisible()) {
            closed = false;
        }
    }

    /** 지금 시각선을 now로 옮긴다. 30초 확인(Tray)이 부르고, 분이 그대로면 다시 그리지 않는다(06 19번). */
    public void tickNow(LocalDateTime now) {
        int minute = dayMinute(now);
        if (minute != table.nowMinute) {
            table.nowMinute = minute;
            table.repaint();
        }
    }

    /** now의 앱 하루의 분(D-77). */
    private static int dayMinute(LocalDateTime now) {
        int minute = now.getHour() * 60 + now.getMinute();
        return now.getHour() < 4 ? minute + 24 * 60 : minute;
    }

    /** 말풍선 아래 펫(프로토타입 PetView): 고른 펫을 저장된 자세와 장신구, 모습 단계 크기(D-50)로 80x60 칸 가운데에 앉힌다. */
    static final class PetSpot extends JComponent {
        private final AppData data;
        /** 숨쉬기(design-system.md 11절). 칸이 80x60으로 작아 칸 전체를 다시 그린다. */
        final Breath breath = new Breath(this, () -> new Rectangle(0, 0, getWidth(), getHeight()));
        /** 자동 배치 전 고민을 시작한 지 몇 ms인지. 고민 중이 아니면 음수다. */
        double thinkMs = -1;

        PetSpot(AppData data) {
            this.data = data;
            setPreferredSize(new Dimension(80, 60));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            PetState p = data.activePet();
            int stage = Level.of(p.getExp()).getStage();
            double box = Math.min(getWidth(), getHeight()) - 8;
            int cx = getWidth() / 2;
            int ground = getHeight() - 4;
            Graphics2D body = (Graphics2D) g.create();
            if (tilt() != 0) {
                body.rotate(Math.toRadians(tilt()), cx, ground); // 발 가운데를 기준으로 점 쪽(오른쪽)으로 기운다.
            }
            PetFlash.draw(body, p, breath.t(), cx, ground, box, s -> 1, null); // 상황 표정, 입, 단계 반짝임(D-127)
            body.dispose();
            // 생각 점 셋: 머리 끝 top의 오른쪽 위에 칸 좌표로(기울기와 상관없이) 커지며 2 떠오른다.
            double top = ground - box * PetRigArt.heightRatio(p.getKind(), stage, p.getPose());
            g.setColor(Theme.ICON);
            for (int i = 0; i < 3; i++) {
                double q = dot(i);
                double r = Motion.thinkDotR(i) * q;
                if (q > 0) {
                    g.setComposite(AlphaComposite.SrcOver.derive((float) q));
                    g.fill(new Ellipse2D.Double(cx + 0.5 * box + 6 * i - r, top + 0.16 * box - 5 * i - 2 * q - r, 2 * r, 2 * r));
                }
            }
            g.dispose();
        }

        /** 고민할 때 발 가운데를 기준으로 오른쪽으로 기운 각도(도). 140ms 동안 0에서 6으로 간다. */
        double tilt() {
            return thinkMs < 0 ? 0 : Motion.THINK_TILT_DEG * Motion.standard(thinkMs / Motion.THINK_TILT);
        }

        /** 생각 점 i(0, 1, 2)의 진행값. 60 + 100i ms부터 120ms 동안 0에서 1로 간다. */
        double dot(int i) {
            return thinkMs < 0 ? 0 : Motion.standard((thinkMs - Motion.THINK_DOT_START - Motion.THINK_DOT_GAP * i) / Motion.THINK_DOT_GROW);
        }
    }
}
