package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerListModel;
import javax.swing.SwingUtilities;
import planningpet.app.model.AppData;
import planningpet.common.model.AppDay;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Card;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DefaultDates;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.Outcome;
import planningpet.schedule.model.DialogEvents.Place;
import planningpet.schedule.model.DialogEvents;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.FieldError;
import planningpet.schedule.model.FormField;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.TaskEvents;
import planningpet.schedule.model.Typed;

/**
 * 시각 고치기 창(05 시각 고치기 창, D-32, UC-05). 시작 시각과 걸리는 시간만 고친다. 창 내용은 창 없이 만들어 검사하고, 띄우기는
 * S5f다(docs/porting/schedule.md S5e). 두 칸에 쳐 넣은 글은 TypedField로 읽어 그 칸 묶음 바로 아래에 글을 보인다(D-98,
 * docs/porting/typed.md C1f).
 */
public final class TimeEditor extends LiveWindow {
    private static final List<String> FIELDS = List.of("시작 시각", "걸리는 시간");
    /**
     * 빨간 글이 뜬 뒤로는 두 칸이 바뀔 때마다 다시 검사해 맞으면 지운다(O4, D-43의 입력 창과 같은 꼴). 거짓이면 프로토타입처럼 다음
     * 저장까지 남는다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    static final boolean RECHECK = true;
    /**
     * 빨간 글은 접지 않는다(05 시각 고치기 창 1번, 2번 "빨간 글은 짧아 이 너비 안에 한 줄로 든다", S162). 프로토타입과 일부러 다름:
     * 시작 칸은 친 글만큼 좁아져 "x"를 치면 빨간 글을 두 줄로 접었다. 그 글을 친 채 저장해 칸이 좁은 채 남으면 한 줄이 칸 묶음보다
     * 조금 넓다. 그때 한 줄을 고른 것은 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    static final boolean RED_ONE_LINE = true;
    final JSpinner start = new JSpinner(new SpinnerListModel(Times.values()));
    /** 다음 날 새벽 값이면 칸 옆에 실제 날과 시각 "(토 01:30)"(D-77). */
    final JLabel realTime = new JLabel();
    /** 겹침 물음에서 취소한 뒤 시각 칸 위에 보이는 물은 날 "11/19(목)"(05, S357). */
    final JLabel askedDay = new JLabel();
    final JSpinner minutes;
    /** 두 칸에 쳐 넣은 글을 읽어 칸 묶음 바로 아래에 따로 글을 보인다(D-98). */
    final TypedField typedStart;
    final TypedField typedMinutes;
    /** 칸 아래 글이 늘거나 줄면 창 크기를 다시 맞춘다. 띄우는 쪽(S5f)이 넣는다. */
    Runnable relayout = () -> { };
    final JLabel error = new JLabel(" ");
    final JButton clear = new JButton("시각 빼기");
    final JButton cancel = new JButton("취소");
    final JButton save = new JButton("저장");
    final Card panel = new Card(new BorderLayout(0, 6), Theme.BUBBLE_RADIUS);
    /** 창을 연 목록의 날. 시각 없는 기간 할 일에 시각을 정하면 날짜가 이 날로 옮겨진다(D-65). */
    final LocalDate day;
    /** 실제 시각 글의 날. 시간표에 놓인 일은 그 날짜, 아니면 창을 연 날이다. "밤 4시"로 읽으면 저장 값은 그 다음 날이다(D-98). */
    private LocalDate base;
    /** 실제 시각 글에 적는 날의 앞날. 다른 앱이 옮긴 날을 따라가면 base와 다르다. */
    private LocalDate real;
    /** 저장을 눌러 빨간 글을 채운 적이 있는지. */
    private boolean checked;
    private final Task task;
    /** 창을 연 앱의 오늘. */
    private final LocalDate today;
    /** 창을 열 때의 값. 시간표에 없는 일은 시각 없음이고 마감이 있으면 기간 할 일이다(D-131). */
    private TaskDraft opened;
    /**
     * 저장 함수. 할 일과 창 값을 받아 창을 닫아도 되면 참이다. 겹침이나 범위 물음에서 취소하면 거짓이다. S5f가 TaskController.update를
     * 넣고, 저장에 실패하면 거짓을 돌려 창을 남긴다(O1, 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
     */
    private final BiPredicate<Task, TaskDraft> onSave;
    /** 시각 빼기 함수. 할 일과 범위를 받아 창을 닫아도 되면 참이다. S5f가 TaskController.clearTime을 넣는다(저장 실패는 onSave와 같다). */
    private final BiPredicate<Task, EditScope> onClear;
    /** 반복 사본의 시각 빼기 범위를 묻는다. 취소나 창 닫기는 null이다. 검사는 답을 바꿔 넣는다. */
    Function<Task, EditScope> askClear = t -> TaskDialog.chooseClear(this.data, ref, panel, t);
    /** of로 연 창의 저장이 묻는 겹침(D-87)과 반복 사본의 범위(D-42). 물음 창은 askClear처럼 창 위에 뜬다. 검사는 답을 바꿔 넣는다. */
    Predicate<Overlap> askOverlap = o -> TaskDialog.askOverlap(this.data, ref, panel, o);
    Function<Task, EditScope> askScope = t -> TaskDialog.chooseScope(this.data, ref, panel, t);
    /** 다른 앱이 저장한 최신 값. 지웠으면 null이다. of가 넣는다. */
    private Supplier<Task> latest = () -> null;
    /** 막혀서 합친 값을 보인 창은 칸을 따라가지 않는다(D-146). */
    private boolean held;
    /** 다른 앱이 바꾼 시작이나 걸리는 시간이 이 창에 보이는가. 이 창이 바꾸지 않았으면 겹침을 묻지 않는다(S355, S382). */
    private boolean followed;
    /** 다른 앱이 옮긴 날에 놓인 시작을 따라가기 앞의 열 때의 값. "밤 4시"가 그 날을 없애면 시작을 보지 않은 것으로 본다(D-148). */
    private TaskDraft unseen;
    /** 사용 기록: 앱 데이터와 창을 연 길(from이 넣는다), 빨간 글이 떴는가, 친 글을 받지 않은 적이 있는가. */
    private AppData data;
    private By by;
    private boolean errorSeen;
    private boolean typedRejected;

    /** 할 일 task를 창을 연 목록의 날 day와 앱 시계의 지금 now로 연다. */
    TimeEditor(Task task, LocalDate day, LocalDateTime now, BiPredicate<Task, TaskDraft> onSave,
            BiPredicate<Task, EditScope> onClear) {
        this.day = day;
        this.task = task;
        this.onSave = onSave;
        this.onClear = onClear;
        // D-67: 정한 날에 못 끝낸 기간 할 일은 시각 없는 할 일처럼 연다.
        today = AppDay.of(now);
        boolean placed = task.onTimetable(today);
        int from = placed ? task.startMinute() : DefaultDates.defaultStart(day, now);
        // 프로토타입과 일부러 다름(E-TED-13): 5분 단위가 아닌 저장 값도 목록 제자리에 끼워 그 값으로 연다.
        ((SpinnerListModel) start.getModel()).setList(Times.values(from));
        start.setValue(Times.value(from));
        base = placed ? task.getDate() : day;
        real = base;
        realTime.setText(Times.real(base, from));
        minutes = Ui.minutes(task.getDurationMinutes());
        opened = stored(task);
        typedMinutes = new TypedField(minutes, Typed::minutes, m -> m, () -> relayout.run());
        typedStart = new TypedField(start, x -> Typed.start(x, base, task.period() ? task.getDueDate() : null), Times::value,
                () -> relayout.run());
        typedStart.heard = r -> typed(FormField.START, r);
        typedMinutes.heard = r -> typed(FormField.MINUTES, r);
        typedStart.saveWith(save);
        typedMinutes.saveWith(save);
        // 값이 바뀌면 실제 시각 글을 고치고, 그만큼 칸 묶음 폭이 바뀌니 칸 아래 글을 그 폭으로 다시 접는다(05 시각 고치기 창 1번).
        start.addChangeListener(e -> {
            realTime.setText(Times.real(real, Times.minuteOf(start.getValue())));
            typedStart.refold();
        });
        error.setForeground(Theme.SUNDAY);
        error.setFont(Theme.font(12));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        // D-43: 맨 위에 할 일 제목, 단추는 오른쪽 아래에 취소, 저장 차례이고 시각 빼기는 왼쪽 아래다.
        JPanel fields = new JPanel(new BorderLayout(0, 4));
        fields.add(new JLabel("<html><b>" + Ui.esc(task.getTitle()) + "</b></html>"), BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout(12, 0));
        JPanel startRow = Ui.flow(new JLabel("시작 시각"), start, realTime);
        typedStart.wrap = () -> folds(typedStart) ? startRow.getPreferredSize().width : 0;
        row.add(column(startRow, typedStart.notice), BorderLayout.WEST);
        JPanel minutesRow = Ui.flow(new JLabel("걸리는 시간"), minutes, new JLabel("분"));
        typedMinutes.wrap = () -> folds(typedMinutes) ? minutesRow.getPreferredSize().width : 0;
        row.add(column(minutesRow, typedMinutes.notice), BorderLayout.CENTER);
        askedDay.setVisible(false);
        row.add(askedDay, BorderLayout.NORTH);
        fields.add(row, BorderLayout.CENTER);
        panel.add(fields, BorderLayout.NORTH);
        panel.add(error, BorderLayout.CENTER);
        clear.setVisible(placed && task.getKind() == Kind.TASK);
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.add(Ui.flow(clear), BorderLayout.WEST);
        buttons.add(Ui.flow(cancel, save), BorderLayout.EAST);
        panel.add(buttons, BorderLayout.SOUTH);
        cancel.addActionListener(e -> close(Outcome.CANCEL));
        save.addActionListener(e -> save());
        clear.addActionListener(e -> clear());
        for (JSpinner s : new JSpinner[] {start, minutes}) {
            s.addChangeListener(e -> recheck());
        }
    }

    /** 칸 아래 글을 접는가. 빨간 글은 접지 않는다(RED_ONE_LINE). */
    private static boolean folds(TypedField t) {
        return !(RED_ONE_LINE && Theme.SUNDAY.equals(t.notice.getForeground()));
    }

    /** 칸 묶음과 그 바로 아래 글. 묶음은 위에 붙는다. */
    private static JPanel column(JComponent fields, JLabel notice) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.add(fields, BorderLayout.NORTH);
        p.add(notice, BorderLayout.CENTER);
        return p;
    }

    /**
     * 06 2번 검사의 두 칸 문장을 " / "로 잇는다. 맞으면 null이다. 칸이 받는 값이면 끝이 다음 날 04:00을 넘을 때의 문장 하나다(D-77).
     * 프로토타입과 일부러 다름(E-TED-13): 프로토타입은 끝만 보아 5분 단위가 아니거나 범위 밖인 저장 값을 그대로 넘긴다.
     */
    String check() {
        List<String> problems = problems().stream().map(FieldError::message).toList();
        return problems.isEmpty() ? null : String.join(" / ", problems);
    }

    private List<FieldError> problems() {
        return draft().validate().stream().filter(p -> FIELDS.contains(p.field())).toList();
    }

    /** 뜬 빨간 글을 사용 기록에 남긴다. merged는 다른 앱의 값과 합친 뒤인가. */
    private void shown(boolean merged) {
        List<FieldError> problems = problems();
        errorSeen |= !problems.isEmpty();
        if (data != null) {
            errors(data, Place.TIME_EDITOR, problems, merged);
        }
    }

    private void typed(FormField field, Typed.Read r) {
        typedRejected |= r.rejected();
        if (data != null) {
            data.usage().record(() -> DialogEvents.typed(Place.TIME_EDITOR, field, r));
        }
    }

    /**
     * 창 값(timeOnly). 날짜는 옮겨 갈 날이라 기간 할 일은 창을 연 날, 그 밖은 창을 열 때의 그 일의 날짜다. 시작 칸 값이 "밤 4시"로 읽은 값이면
     * 실제 시각 글의 날에서 옮길 날 수만큼 뒤다(D-98). 마감 칸은 비운다(task-edit.md "07 안에서 정한 것"). 제목, 유형, 메모는 그 일의
     * 값이고 update의 timeOnly 길은 쓰지 않는다.
     */
    TaskDraft draft() {
        int s = Times.minuteOf(start.getValue());
        int days = typedStart.days(start.getValue());
        return draft(days > 0 ? base.plusDays(days) : opened.date(), null, s, (int) minutes.getValue());
    }

    /** 그 일의 값. 시간표에 없으면 시각 없음이고, 못 끝낸 계획이 놓여 있던 시각은 seen에 둔다. */
    private TaskDraft stored(Task t) {
        return draft(t.period() ? day : t.getDate(), t.getDueDate(), t.onTimetable(today) ? t.startMinute() : null,
                t.getDurationMinutes()).seen(TaskDraft.of(t, today).startMinute());
    }

    private TaskDraft draft(LocalDate date, LocalDate due, Integer s, int length) {
        return new TaskDraft(task.getKind(), task.getTitle(), task.getCategory(), date, due,
                s == null ? null : LocalTime.of(s % Task.DAY / 60, s % 60), length, task.getMemo(), null,
                null, s != null && s >= Task.DAY, null, null, true, true);
    }

    /** 저장 단추. 친 채 저장이면 막고, 검사에 걸리면 창 아래 문장만 채우고, 통과하면 저장 함수가 참일 때 닫는다. */
    private void save() {
        presses++;
        // D-98: 받을 수 없는 글을 친 채 저장을 누르면 저장하지 않고 창을 남겨 그 칸 아래 빨간 글과 커서를 둔다.
        if (typedStart.blocks() || typedMinutes.blocks()) {
            return;
        }
        String problem = check();
        if (problem != null) {
            checked = true;
            shown(false);
            error.setText(problem);
        } else if (work(() -> onSave.test(task, draft()))) {
            close(Outcome.SAVED);
        }
    }

    /** 프로토타입과 일부러 다름(E-TED-14): 프로토타입은 빨간 글을 저장을 누를 때만 바꾼다. */
    private void recheck() {
        if (RECHECK && checked) {
            String problem = check();
            error.setText(problem == null ? " " : problem);
        }
    }

    private void fill(int at) {
        ((SpinnerListModel) start.getModel()).setList(Times.values(at));
        start.setValue(Times.value(at));
    }

    /**
     * 시작 시각과 걸리는 시간 칸만 따라간다. 날짜는 따라가지 않고 저장할 때 합친다(S356, S357). 빠진 시각은 보이지 않고, 기간을 켜거나 끈
     * 일은 두 칸 모두 그대로다(D-146). 놓인 날이 저장할 날과 다른 기간 할 일의 시작은 보지 않은 것으로 둔다(D-148).
     */
    @Override
    void follow() {
        Task live = latest.get();
        if (live == null || held) {
            return;
        }
        TaskDraft was = opened;
        TaskDraft now = stored(live);
        TaskDraft mine = draft();
        boolean toggled = (now.dueDate() == null) != (was.dueDate() == null);
        boolean startKept = toggled || TaskForm.typing(start) || now.startTime() == null || !mine.date().equals(was.date())
                || live.period() && !live.getDate().equals(mine.date());
        TaskDraft to = mine.follow(noDue(was), noDue(now), startKept, toggled || TaskForm.typing(minutes));
        opened = draft(was.date(), was.dueDate(), to.startMinute(), to.durationMinutes()).seen(to.seen());
        if (now.date().equals(was.date())) {
            unseen = null;
        } else if (unseen == null) {
            unseen = was;
        }
        if (opened.equals(was)) {
            return;
        }
        followed |= opened.moves(was) || was.durationMinutes() > opened.durationMinutes();
        if (!Objects.equals(opened.startMinute(), was.startMinute())) {
            real = live.getDate();
            fill(opened.startMinute());
        }
        if (opened.durationMinutes() != was.durationMinutes()) {
            minutes.setValue(opened.durationMinutes());
        }
        relayout.run();
    }

    /** d의 저장이 견줄 열 때의 값. */
    private TaskDraft base(TaskDraft d) {
        return unseen == null || d.date().equals(opened.date()) ? opened
                : draft(opened.date(), opened.dueDate(), unseen.startMinute(), opened.durationMinutes()).seen(unseen.seen());
    }

    private TaskDraft noDue(TaskDraft d) {
        return draft(d.date(), null, d.startMinute(), d.durationMinutes()).seen(d.seen());
    }

    /** 다른 앱이 바꾼 날짜와 그 실제 시각을 보인다(S304, S357). "밤 4시"로 옮긴 날은 옮기기 전 날에서 다시 센다. */
    private void follow(LocalDate to) {
        base = to.minusDays(typedStart.days(start.getValue()));
        real = base;
        realTime.setText(Times.real(base, Times.minuteOf(start.getValue())));
        askedDay.setText(Times.day(to));
        askedDay.setVisible(true);
        relayout.run();
    }

    /** 다른 앱이 바꾼 값과 합쳐 저장할 수 없는 값과 빨간 글을 보인다(D-146). 다음 저장은 지금의 최신 값과 견준다. */
    private void show(TaskDraft merged, Task latest) {
        LocalDate shown = draft().date();
        held = true;
        unseen = null;
        opened = stored(latest);
        fill(merged.startMinute());
        if ((int) minutes.getValue() != merged.durationMinutes()) {
            minutes.setValue(merged.durationMinutes());
        }
        if (!merged.date().equals(shown)) {
            follow(merged.date());
        }
        checked = true;
        recheck();
        shown(true);
        relayout.run();
    }

    /** 시각 빼기 단추. 반복 사본이 아니면 묻지 않고 ONLY_THIS다. 범위 물음에서 취소하면 아무것도 하지 않고 창이 남는다(D-72). */
    private void clear() {
        boolean cleared = work(() -> {
            EditScope scope = task.getSeriesId() == null ? EditScope.ONLY_THIS : askClear.apply(task);
            return scope != null && onClear.test(task, scope);
        });
        if (cleared) {
            close(Outcome.CLEARED);
        }
    }

    /**
     * 07 seq-uc05: 저장은 TaskController.update, 시각 빼기는 clearTime이다. 저장에 실패하면 둘 다 거짓이라 창이 남고 고친 값이 칸에 그대로다
     * (O1, 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
     */
    public static TimeEditor of(Task task, LocalDate day, LocalDateTime now, TaskController tasks) {
        TimeEditor[] e = new TimeEditor[1];
        e[0] = new TimeEditor(task, day, now, (t, d) -> {
            TaskDraft base = e[0].base(d);
            LocalDate[] canceled = new LocalDate[1]; // 취소한 물음의 날
            boolean saved = tasks.update(t, base, d, o -> {
                LocalDate in = tasks.savedDay(t, base, d);
                boolean insert = e[0].followed && !d.moves(base) || e[0].askOverlap.test(o);
                canceled[0] = insert ? null : in;
                return insert;
            }, () -> e[0].askScope.apply(t), new TaskEvents.Way(TaskEvents.Via.TIME_EDITOR, e[0].ref, e[0].by)).done();
            if (canceled[0] != null && (e[0].askedDay.isVisible() || !canceled[0].equals(d.date()))) {
                e[0].follow(canceled[0]);
            }
            TaskDraft merged = saved ? null : tasks.blocked(t, base, d);
            Task live = merged == null ? null : tasks.stored(t);
            if (live != null) {
                e[0].show(merged, live);
            }
            return saved;
        }, (t, s) -> !tasks.clearTime(t, s, new TaskEvents.Way(TaskEvents.Via.CLEAR_TIME, e[0].ref, e[0].by)).failed());
        e[0].latest = () -> tasks.latest(task);
        return e[0];
    }

    /** 떠 있던 동안을 사용 기록에 남긴다. by는 창을 연 길이다. */
    public TimeEditor from(AppData data, By by) {
        this.data = data;
        this.by = by;
        return this;
    }

    @Override
    public void during(BooleanSupplier busy, Runnable show) {
        if (data == null) {
            super.during(busy, show);
        } else {
            recorded(data, () -> super.during(busy, show), () -> DialogEvents.timeOpened(ref, by, task),
                    seconds -> DialogEvents.timeClosed(ref, outcome, presses, errorSeen, typedRejected, seconds));
        }
    }

    /** 창을 여는가(프로토타입 TaskController.editTime). 끝낸 일과 창을 연 날이 오늘 전인 기간 할 일은 열지 않는다(D-94, D-99, T-EDIT-42). */
    public static boolean opens(Task task, LocalDate day, LocalDate today) {
        return !task.isDone() && !(task.period() && day.isBefore(today));
    }

    /** 창 내용. 앱에서 여는 검사가 칸과 단추를 찾는다. */
    public JComponent content() {
        return panel;
    }

    /** 창 내용, 기본 단추 저장(Enter), Esc 닫기를 넣는다(프로토타입 open). */
    void into(JRootPane root) {
        root.setContentPane(panel);
        root.setDefaultButton(save);
        root.registerKeyboardAction(e -> close(Outcome.ESC), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /**
     * 창(프로토타입 open): 메인 창 내용 root가 든 앱 창 위의 제목 줄 없는 앱 모달 창이고 바탕은 투명하다. 칸 아래 글이 늘고 줄면 크기를 다시
     * 맞추고 누른 단추 anchor 아래에 둔다(spot). headless 검사는 창을 만들 수 없어 into와 spot을 본다.
     */
    public JDialog dialog(JComponent root, Component anchor) {
        JDialog d = AppIcon.on(new JDialog(SwingUtilities.getWindowAncestor(root), Dialog.ModalityType.APPLICATION_MODAL));
        d.setUndecorated(true);
        try {
            d.setBackground(new Color(0, 0, 0, 0));
        } catch (UnsupportedOperationException | java.awt.IllegalComponentStateException ignored) {
            // 창 투명을 못 쓰는 환경이면 모서리 밖이 바탕색으로 보인다(프로토타입과 같다).
        }
        into(d.getRootPane());
        relayout = d::pack;
        close = d::dispose;
        listen(d);
        d.pack();
        d.setLocation(spot(anchor, d.getSize(), root, root.getLocationOnScreen()));
        return d;
    }

    /**
     * 창의 왼쪽 위(화면 좌표, root의 화면 자리 rootOnScreen을 더함): 누른 단추 anchor 바로 아래 2px. 단추를 덮지 않아 빨리 두 번 누른 두
     * 번째가 창에 닿지 않는다(D-102). 창이 root 오른쪽 밖으로 나가면 오른쪽 끝을 root 오른쪽 끝에 맞춰 왼쪽으로 밀고, root보다 넓으면
     * 왼쪽 끝을 맞춘다(05 시각 고치기 창).
     */
    static Point spot(Component anchor, Dimension size, Component root, Point rootOnScreen) {
        Point p = SwingUtilities.convertPoint(anchor, 0, 0, root);
        return new Point(rootOnScreen.x + Math.max(0, Math.min(p.x, root.getWidth() - size.width)),
                rootOnScreen.y + p.y + anchor.getHeight() + 2);
    }
}
