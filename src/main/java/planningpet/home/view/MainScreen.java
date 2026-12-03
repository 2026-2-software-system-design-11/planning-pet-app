package planningpet.home.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Perf;
import planningpet.app.model.AppData;
import planningpet.app.model.PerfEvents.Op;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Motion;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.RoundField;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.home.controller.HomeController;
import planningpet.home.model.HomeEvents;
import planningpet.home.model.HomeEvents.By;
import planningpet.home.model.HomeEvents.Filter;
import planningpet.home.model.HomeEvents.Outcome;
import planningpet.home.model.HomeEvents.Result;
import planningpet.home.model.HomeEvents.SubmitVia;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.DayPlan;
import planningpet.schedule.model.DefaultDates;
import planningpet.schedule.model.DialogEvents;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.FieldError;
import planningpet.schedule.model.Parsed;
import planningpet.schedule.model.Screen;
import planningpet.schedule.model.ScheduleParser;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDiff;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.view.TaskRows;

/**
 * 홈(05 메인, 2030 생산성 레이아웃).
 * 왼쪽 열(35%): 컴팩트 펫 동반자 위젯 + 월간 달력.
 * 오른쪽 열(65%): 오늘 요약 바(남은 건수·예상 소요 시간·완료율) + 원클릭 필터(전체/미완료/마감 임박) + 할 일 목록 + 시간 프리셋 빠른 추가.
 */
public final class MainScreen extends JPanel {
    private static final String WEEK = "월화수목금토일";
    private final AppData data;
    private final Perf perf;
    final CalendarPanel calendar;
    private final Card calendarCard = new Card(new BorderLayout());
    final TaskRows rows;
    final PetCard pet;
    final JLabel listTitle = new JLabel();
    final RoundField quick = new RoundField(Icons.Kind.PENCIL, "할 일을 쓰고 Enter (" + Ui.shortcutPrefix() + "K)");
    final JButton quickButton = new JButton("추가");
    final JButton addButton = new JButton("일정 추가");
    final JButton sampleButton = new JButton("예시 지우기");
    final JPanel sampleBar = new JPanel(new BorderLayout(8, 0));

    /** 2030 집중 요약 바: 남은 일 수, 남은 총 소요 시간, 완료율. */
    private final JLabel summaryRemain = new JLabel();
    private final JLabel summaryTime = new JLabel();
    private final JLabel summaryRate = new JLabel();
    /** 빠른 필터 탭(전체 / 미완료 / 마감 임박). */
    private Filter filter = Filter.ALL;
    private final JToggleButton filterAll = filterPill("전체", Filter.ALL, true);
    private final JToggleButton filterOpen = filterPill("미완료", Filter.UNDONE, false);
    private final JToggleButton filterDue = filterPill("마감 임박", Filter.DUE_SOON, false);
    /** 빠른 추가 소요 시간 프리셋(기본 30분). */
    private int quickMinutes = 30;
    private final QuickCompose compose;
    private final JToggleButton preset15 = presetPill(15, false);
    private final JToggleButton preset30 = presetPill(30, true);
    private final JToggleButton preset60 = presetPill(60, false);
    /** 빠른 추가 칸 아래 줄. 안내, 읽은 값의 미리 보기, 검사에 걸린 빨간 글 가운데 하나다(D-119 Q13~Q15). */
    JLabel quickNote;
    private String quickHint;
    private boolean quickWrong;

    public BooleanSupplier samples = () -> false;
    public BiConsumer<LocalDate, From> openAdd = (day, from) -> { };
    public Runnable clearSamples = () -> { };
    public Runnable openCharacter = () -> { };
    public Function<TaskDraft, TaskSave> onQuickAdd = d -> new TaskSave(TaskSave.How.CANCELED, TaskDiff.NONE, null);
    public BiConsumer<Task, DialogEvents.By> onEdit = (t, by) -> { };
    public BiConsumer<Task, DialogEvents.By> onDelete = (t, by) -> { };
    /** 다른 앱이 지운 줄을 체크했다(S259). */
    public Runnable onGone = () -> { };
    public TaskRows.TimeOpener onTime = (t, day, at, by) -> { };

    public MainScreen(AppData data, AppController app, HomeController home, RewardController reward) {
        super(null);
        this.data = data;
        this.perf = app.perf();
        calendar = new CalendarPanel(data, home, app);
        app.setQuickTyped(() -> !quick.getText().isBlank());
        rows = new TaskRows(data, reward, (t, by) -> onEdit.accept(t, by), (t, by) -> onDelete.accept(t, by), (t, day, at, by) -> onTime.open(t, day, at, by));
        rows.filter = () -> filter;
        rows.resort = this::refresh;
        rows.gone = () -> onGone.run();
        rows.mouse = () -> rows.isShowing() ? rows.getMousePosition(true) : null;
        pet = new PetCard(data, app.getBubble(), () -> openCharacter.run());
        compose = new QuickCompose(data, quick);
        // 다른 화면으로 가면 이 화면이, 창을 숨기면 창만 안 보인다. 처음부터 시작해 버리는 창의 글은 다음 창이 잇는다(D-153).
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing() && !app.over()) {
                compose.ended(isVisible() ? Outcome.HIDDEN : Outcome.LEFT_SCREEN);
            }
        });

        Card list = new Card(new BorderLayout(0, 8));
        listTitle.setFont(Theme.heavy(19));
        listTitle.setIcon(Icons.icon(Icons.Kind.CHECKLIST, 20, Theme.ICON));
        listTitle.setIconTextGap(8);
        addButton.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        addButton.setIcon(Icons.icon(Icons.Kind.PLUS, 14, Theme.ON_PRIMARY));
        addButton.setIconTextGap(6);
        addButton.setFont(Theme.bold(13));
        addButton.setBorder(BorderFactory.createEmptyBorder(7, 13, 7, 14));
        addButton.addActionListener(e -> openAdd.accept(calendar.selected(), From.HOME_BUTTON));

        JPanel head = new JPanel(new BorderLayout());
        head.add(listTitle, BorderLayout.CENTER);
        head.add(addButton, BorderLayout.EAST);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        sampleButton.addActionListener(e -> clearSamples.run());
        sampleButton.setFont(Theme.bold(12));
        sampleButton.setBorder(BorderFactory.createEmptyBorder(4, 10, 5, 10));
        JLabel sampleNote = new JLabel("예시 일정이 들어 있어요. 다 봤으면 지워도 돼요");
        sampleNote.setFont(Theme.font(12));
        sampleNote.setForeground(Theme.INK_SUB);
        sampleBar.add(sampleNote, BorderLayout.CENTER);
        sampleBar.add(sampleButton, BorderLayout.EAST);
        sampleBar.setBorder(BorderFactory.createEmptyBorder(4, 4, 2, 0));

        JPanel metaStack = new JPanel(new BorderLayout(0, 6));
        metaStack.add(summaryStrip(), BorderLayout.NORTH);
        metaStack.add(filterBar(), BorderLayout.CENTER);
        metaStack.add(sampleBar, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(head, BorderLayout.NORTH);
        top.add(metaStack, BorderLayout.SOUTH);
        list.add(top, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(rows, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        list.add(scroll, BorderLayout.CENTER);
        list.add(quickAdd(), BorderLayout.SOUTH);

        calendarCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        calendarCard.add(calendar);
        add(pet);
        add(calendarCard);
        add(list);
    }

    /** 달력 카드의 보이는 테두리 자리, in 기준. 여러 줄 짧은 글이 맞춰 놓인다(06 36번). */
    public Rectangle calendarEdge(Component in) {
        Rectangle r = SwingUtilities.convertRectangle(this, calendarCard.getBounds(), in);
        return new Rectangle(r.x + 1, r.y + 1, r.width - 3, r.height - 5);
    }

    /** 펫 카드가 앱의 Motion 시계로 숨쉰다(design-system.md 11절). */
    public void motion(Motion m) {
        pet.motion(m);
    }

    /** 다른 실행의 값을 읽었다(D-157). */
    public void read() {
        rows.read();
    }

    /** 마우스가 목록 밖으로 나갔으면 줄을 놓는다. */
    public void follow() {
        rows.follow();
    }

    /** 빠른 추가 칸의 글. 다른 실행이 처음부터 시작해 앱 창을 새로 만들 때 이어 준다(D-153). */
    public String typed() {
        return quick.getText();
    }

    public void type(String text) {
        quick.setText(text);
    }

    /** 앱을 끝낸다. 쓰던 글을 기록한다. */
    public void quitting() {
        compose.ended(Outcome.CLOSED);
    }

    /** Cmd/Ctrl+K 단축키: 빠른 추가 칸으로 바로 포커스. */
    public void focusQuickAdd() {
        quick.requestFocusInWindow();
    }

    /** 현재 선택된 날짜. */
    public LocalDate selectedDay() {
        return calendar.selected();
    }

    private JPanel summaryStrip() {
        JPanel strip = new JPanel(new BorderLayout(8, 0)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.SURFACE_MUTED);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(Theme.CARD_EDGE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.dispose();
            }
        };
        strip.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        summaryRemain.setFont(Theme.bold(12));
        summaryRemain.setForeground(Theme.INK);
        summaryTime.setFont(Theme.font(12));
        summaryTime.setForeground(Theme.INK_SUB);
        summaryTime.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 0));
        summaryRate.setFont(Theme.bold(12));
        summaryRate.setForeground(Theme.TASK_TEXT);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.add(summaryRemain);
        left.add(summaryTime);
        strip.add(left, BorderLayout.WEST);
        strip.add(summaryRate, BorderLayout.EAST);
        return strip;
    }

    private JPanel filterBar() {
        ButtonGroup bg = new ButtonGroup();
        bg.add(filterAll);
        bg.add(filterOpen);
        bg.add(filterDue);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(2, 0, 8, 0)));
        bar.add(filterAll);
        bar.add(filterOpen);
        bar.add(filterDue);
        return bar;
    }

    private JToggleButton filterPill(String label, Filter target, boolean selected) {
        JToggleButton b = new JToggleButton(label, selected);
        b.setFont(Theme.bold(12));
        b.setBorder(BorderFactory.createEmptyBorder(4, 10, 5, 10));
        b.addActionListener(e -> {
            boolean changed = filter != target;
            filter = target;
            refresh();
            if (changed) {
                filterChanged(By.CLICK);
            }
        });
        return b;
    }

    private void filterChanged(By via) {
        data.usage().record(() -> HomeEvents.filterChanged(filter, via, rows.visible()));
    }

    private JToggleButton presetPill(int minutes, boolean selected) {
        JToggleButton b = new JToggleButton(minutes + "분", selected);
        b.setFont(Theme.bold(11));
        b.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        b.setToolTipText("빠른 추가 기본 소요 시간을 " + minutes + "분으로 정해요");
        b.addActionListener(e -> {
            if (quickMinutes != minutes) {
                quickMinutes = minutes;
                data.usage().record(() -> HomeEvents.chipPicked(minutes));
            }
        });
        return b;
    }

    /**
     * 2030 생산성 비율: 왼쪽 열은 35%(300~390px), 펫 동반자 위젯은 컴팩트 168px(156~184px),
     * 오른쪽 할 일 워크스페이스가 65%를 차지한다.
     */
    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int gap = Theme.GAP;
        int leftW = (int) Math.max(300, Math.min(390, w * 0.35));
        int petH = (int) Math.max(156, Math.min(184, h * 0.28));
        Component[] parts = getComponents();
        parts[0].setBounds(0, 0, leftW, petH);
        parts[1].setBounds(0, petH + gap, leftW, Math.max(0, h - petH - gap));
        parts[2].setBounds(leftW + gap, 0, Math.max(0, w - leftW - gap), h);
        for (Component c : parts) {
            c.doLayout();
        }
    }

    /** 빠른 추가 줄: 입력칸 + 소요 시간 프리셋(15/30/60분) + 추가 버튼. */
    private JPanel quickAdd() {
        JPanel panel = new JPanel(new BorderLayout(8, 5));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)));
        Ui.limit(quick, 100);
        Consumer<SubmitVia> put = via -> {
            ScheduleParser.Reading read = perf.time(Op.QUICK_PARSE,
                    () -> ScheduleParser.read(quick.getText(), data.now(), data.getWeekStart()));
            TaskDraft draft = quickDraft();
            HomeEvents.Typing typing = compose.typing();
            boolean warned = read.parsed().warned(quickDay(), quickMinutes, data.now());
            List<FieldError> wrong = quick.getText().isBlank() ? List.of() : draft.validate();
            BiConsumer<Result, Task> ended = (result, added) -> data.usage()
                    .record(() -> HomeEvents.submitted(result, via, read, quickMinutes, draft, warned, typing, added, wrong));
            if (!wrong.isEmpty()) {
                // D-119 Q13: 읽은 값이 검사에 걸리면 넣지 않고 칸 글을 둔 채 빨간 글로 보인다.
                quickWrong = true;
                quickNote.setText(wrong.get(0).message());
                quickNote.setForeground(Theme.SUNDAY);
                ended.accept(Result.INVALID, null);
                return;
            }
            TaskSave save = onQuickAdd.apply(draft);
            ended.accept(quick.getText().isBlank() ? Result.BLANK : result(save.how()), save.diff().added().stream().findFirst().orElse(null));
            if (save.done()) {
                compose.ended(Outcome.SUBMITTED);
                quick.setText("");
                List<Task> all = data.getBook().getTasks();
                if (!all.isEmpty()) {
                    showAdded(all.get(all.size() - 1));
                    rows.reveal(all.get(all.size() - 1));
                }
            }
        };
        quick.addActionListener(e -> put.accept(SubmitVia.ENTER));
        quickButton.addActionListener(e -> put.accept(SubmitVia.BUTTON));
        quickButton.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        quickButton.setEnabled(false);
        quick.getDocument().addDocumentListener(new DocumentListener() {
            private void sync() {
                quickButton.setEnabled(!quick.getText().isBlank());
                quickWrong = false;
                note();
                compose.edited();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                sync();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                sync();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                sync();
            }
        });
        ButtonGroup presets = new ButtonGroup();
        presets.add(preset15);
        presets.add(preset30);
        presets.add(preset60);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        right.add(preset15);
        right.add(preset30);
        right.add(preset60);
        quickButton.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        right.add(quickButton);

        JLabel hint = new JLabel("Enter로 바로 추가, 시간 칩으로 예상 소요 시간을 원클릭 선택");
        hint.setForeground(Theme.INK_SUB);
        hint.setFont(Theme.font(11));
        hint.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        // D-119 Q15: 날짜와 시각도 읽는다는 것을 예로 알린다.
        quickHint = hint.getText() + ". 예: 내일 오후 3시 팀 회의";
        quickNote = hint;
        note();
        panel.add(quick, BorderLayout.CENTER);
        panel.add(right, BorderLayout.EAST);
        panel.add(hint, BorderLayout.SOUTH);
        return panel;
    }

    /** 칸 글을 06 33번으로 읽은 값(D-118). 읽은 것이 없으면 글 그대로의 제목이다. */
    private Parsed quickParsed() {
        return perf.time(Op.QUICK_PARSE, () -> ScheduleParser.parse(quick.getText(), data.now(), data.getWeekStart()));
    }

    /**
     * 빠른 추가한 일(반복이면 그 사본)이 "마감 임박"에 들지 않고 고른 날의 "전체"에 들면 "전체"로 돌아간다(D-144). 넣은 일은 끝내지
     * 않은 일이라 "미완료"에는 늘 든다.
     */
    private void showAdded(Task last) {
        Predicate<Task> added = t -> t == last || last.getSeriesId() != null && last.getSeriesId().equals(t.getSeriesId());
        DayPlan plan = data.getBook().dayPlan(calendar.selected());
        if (filter == Filter.DUE_SOON && data.getBook().dueSoon().stream().noneMatch(added)
                && Stream.of(plan.dueToday(), plan.timed(), plan.untimed(), plan.period()).anyMatch(l -> l.stream().anyMatch(added))) {
            filter = Filter.ALL;
            filterAll.setSelected(true);
            refresh();
            filterChanged(By.AUTO);
        }
    }

    private static Result result(TaskSave.How how) {
        return switch (how) {
            case SAVED -> Result.ADDED;
            case INVALID -> Result.INVALID;
            case CANCELED -> Result.OVERLAP_CANCEL;
            default -> Result.SAVE_FAILED;
        };
    }

    private LocalDate quickDay() {
        return DefaultDates.forAdd(Screen.MAIN, calendar.selected(), null, data.today());
    }

    /** 읽은 것이 없으면 지금처럼 고른 날의 시각 없는 할 일이다. */
    private TaskDraft quickDraft() {
        return quickParsed().draft(quickDay(), quickMinutes, data.today());
    }

    /** 칸 아래 줄을 미리 보기나 안내로 맞춘다(D-119 Q14). 빨간 글은 칸 글을 고칠 때까지 둔다(05 입력 항목 5). */
    private void note() {
        if (quickWrong || quickNote == null) {
            return;
        }
        String preview = quick.getText().isBlank() ? null
                : quickParsed().preview(quickDay(), quickMinutes, data.now(), data.getWeekStart());
        quickNote.setText(preview != null ? preview : quickHint);
        quickNote.setForeground(Theme.INK_SUB);
    }

    public void showDay(LocalDate date) {
        calendar.pick(date);
    }

    private static String formatDuration(int minutes) {
        if (minutes <= 0) {
            return "예상 0분";
        }
        int h = minutes / 60;
        int m = minutes % 60;
        if (h == 0) {
            return "예상 " + m + "분";
        }
        return m == 0 ? "예상 " + h + "시간" : "예상 " + h + "시간 " + m + "분";
    }

    public void refresh() {
        LocalDate date = calendar.selected();
        note();
        String todayTag = date.equals(data.today()) ? ", 오늘" : "";
        listTitle.setText(date.getMonthValue() + "월 " + date.getDayOfMonth() + "일 ("
                + WEEK.charAt(date.getDayOfWeek().getValue() - 1) + ") 할 일" + todayTag);
        DayPlan full = data.getBook().dayPlan(date);

        List<Task> allTasks = new ArrayList<>();
        allTasks.addAll(full.dueToday());
        allTasks.addAll(full.timed());
        allTasks.addAll(full.untimed());
        int totalCount = allTasks.size();
        int doneCount = (int) allTasks.stream().filter(Task::isDone).count();
        // 남은 할 일과 예상은 "기간 안에 할 일"도 세고 달성은 세지 않는다(D-151).
        int remainCount = totalCount - doneCount + full.period().size();
        int remainMinutes = Stream.concat(allTasks.stream().filter(t -> !t.isDone()), full.period().stream())
                .mapToInt(Task::getDurationMinutes).sum();
        List<Task> dueSoon = data.getBook().dueSoon();

        summaryRemain.setText("남은 할 일 " + remainCount + "건");
        summaryTime.setText(formatDuration(remainMinutes));
        int allWithPeriod = totalCount + full.period().size();
        int pct = totalCount == 0 ? 0 : (int) Math.round(doneCount * 100.0 / totalCount);
        summaryRate.setText(allWithPeriod == 0 ? "일정 없음" : totalCount == 0 ? ""
                : "달성 " + doneCount + "/" + totalCount + " (" + pct + "%)");

        filterAll.setText("전체 " + allWithPeriod);
        filterOpen.setText("미완료 " + remainCount);
        filterDue.setText("마감 임박 " + dueSoon.stream().filter(t -> !t.isDone()).count());

        // "마감 임박"은 고른 날과 관계없다(D-140). 나머지는 그날 목록을 거른다(D-133).
        if (filter == Filter.DUE_SOON) {
            rows.showDue(full, dueSoon, "마감이 가까운 할 일이 없어요");
        } else {
            rows.showPlan(full, group -> filter == Filter.ALL || !group.equals("done"), "남은 할 일이 없어요");
        }
        boolean shown = samples.getAsBoolean();
        sampleBar.setVisible(shown);
        sampleButton.setVisible(shown);
        calendar.refresh();
        pet.repaint();
        Theme.clear(this); // 다시 만든 줄의 네모 바탕. 줄이 내려갈 때와 거르기는 데이터 변경 알림을 지나지 않는다(#803).
    }
}
