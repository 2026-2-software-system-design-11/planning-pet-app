package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.app.model.PromptEvents.Answer;
import planningpet.app.model.PromptEvents.Prompt;
import planningpet.common.model.Words;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Prompts;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.Outcome;
import planningpet.schedule.model.DialogEvents.Place;
import planningpet.schedule.model.DialogEvents;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.FieldError;
import planningpet.schedule.model.FormField;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.TaskEvents;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/**
 * 일정 입력 창(05 일정 입력 창, UC-03, UC-05, UC-06). 추가와 수정에 같은 창을 쓴다. 창 내용은 창 없이 만들어 검사하고, 물음 창 넷(05 그 밖의
 * 창과 알림)은 고른 답을 07의 값으로 바꿔 controller에 넘긴다(docs/porting/task-dialog.md S4a, S4l). 예시 지우기 확인 창도 같은 꼴이다
 * (docs/porting/examples.md C5c).
 */
public final class TaskDialog extends LiveWindow {
    static final String OVERLAP = "시간이 겹쳐요";
    static final String SCOPE = "반복 일정 저장";
    static final String DELETE = "일정 삭제";
    static final String CLEAR = "시각 빼기";
    static final String SAMPLES = "예시 지우기";
    /** 떠 있는 삭제 창이 최신 값을 보는 사이. */
    private static final int WATCH_MS = 500;
    private static final String[] SCOPES = {"이 일정만", "이후 반복 모두", "취소"};
    private static final Answer[] SCOPE_ANSWERS = {Answer.ONLY_THIS, Answer.FOLLOWING, Answer.CANCEL};
    /**
     * S4 O2: 수정 창의 삭제가 저장에 실패하면 창을 남긴다(06 22번 "일정 입력 창은 이때 닫지 않고 입력값을 남긴다"). 거짓이면 지우기를 고른 뒤
     * 늘 닫는다(프로토타입). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    static final boolean DELETE_FAIL_STAYS = true;

    private final AppData data;
    private final Clock clock;
    private final TaskController tasks;
    /** 고치는 일정. 추가 창이면 null이다. 삭제의 저장에 실패하면 되돌린 일정으로 바뀐다. */
    private Task editing;
    final TaskForm form;
    /** 창을 열 때의 값. 저장할 때 이 값과 다른 칸이 건드린 칸이다(D-131). */
    private TaskDraft opened;
    final JButton cancel = new JButton("취소");
    final JButton save = new JButton("저장");
    /** 수정 창에만 있다(05 일정 입력 창). */
    final JButton delete;
    final JPanel panel = new JPanel(new BorderLayout());
    /** 물음 창의 부모와 물음. 부모는 프로토타입처럼 메인 창 내용이고 dialog가 넣는다. 검사는 물음의 답을 바꿔 넣는다. */
    private Component parent;
    Predicate<Overlap> ask;
    Supplier<EditScope> scope;
    ToIntFunction<JOptionPane> confirm;
    /** 다른 앱이 바꾼 자리나 걸리는 시간이 이 창에 보이는가. 이 창이 바꾸지 않았으면 겹침을 묻지 않는다(S355, S382). */
    private boolean followed;
    /** 막힌 창이 다시 보일 때 이 창의 시각이 새 기간 밖이라 빠졌는가. 빠졌으면 shown이 그때 보인 시작이다(S572). */
    private boolean lost;
    private LocalTime shown;
    /** 사용 기록: 창을 연 길(from이 넣는다), 빨간 글이 뜬 칸, 받지 않은 글이 저장을 막은 적이 있는가. */
    private By by;
    private final Set<FormField> errorFields = EnumSet.noneOf(FormField.class);
    private boolean blockedTyped;

    /** editing이 null이면 date로 여는 추가 창, 아니면 그 일정의 수정 창이다. clock은 앱 시계다. */
    public TaskDialog(AppData data, Clock clock, TaskController tasks, Task editing, LocalDate date) {
        this.data = data;
        this.clock = clock;
        this.tasks = tasks;
        this.editing = editing;
        form = form(data, clock, editing, date);
        opened = editing == null ? form.draft() : form.draft().seen(TaskDraft.of(editing, data.today()).startMinute());
        ask = o -> askOverlap(data, ref, parent, o);
        scope = () -> chooseScope(data, ref, parent, this.editing);
        confirm = pane -> chooseDelete(parent, pane);
        form.saveWith(save);
        form.hear((field, r) -> data.usage().record(() -> DialogEvents.typed(Place.TASK_DIALOG, field, r)));
        // D-43: 오른쪽 아래에 취소, 저장 차례이고 삭제는 수정 창의 왼쪽 아래다.
        panel.add(form.panel, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new BorderLayout());
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        right.add(cancel);
        right.add(save);
        buttons.add(right, BorderLayout.EAST);
        delete = editing == null ? null : new JButton("삭제");
        if (delete != null) {
            buttons.add(Ui.flow(delete), BorderLayout.WEST);
            delete.addActionListener(e -> work(() -> {
                delete();
                return false;
            }));
        }
        panel.add(buttons, BorderLayout.SOUTH);
        cancel.addActionListener(e -> close(Outcome.CANCEL));
        save.addActionListener(e -> {
            presses++;
            if (work(this::trySave)) {
                close(Outcome.SAVED);
            } else {
                form.relayout.run();
            }
        });
    }

    /** 앱의 입력 창 칸. 지금은 그때그때 앱 시계로 잰다(T-DEF-23). 반복 사본이면 반복 칸이 그 반복의 방식과 마지막 날짜를 보인다(D-42). */
    static TaskForm form(AppData data, Clock clock, Task editing, LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        TaskForm f = editing == null ? new TaskForm(date, now, data.getWeekStart()) : new TaskForm(editing, now, data.getWeekStart());
        f.clock = () -> LocalDateTime.now(clock);
        if (editing != null && editing.getSeriesId() != null) {
            f.showSeries(editing.getRepeat(), data.getBook().seriesEnd(editing));
        }
        return f;
    }

    /** 창 제목 줄. */
    static String title(Task editing) {
        return editing == null ? "일정 추가" : "일정 수정";
    }

    /** 창 내용, 기본 단추 저장(Enter), Esc 닫기를 넣는다. 메모 칸의 Enter는 그 칸이 먼저 받아 줄바꿈이다(05 일정 입력 창). */
    void into(JRootPane root) {
        root.setContentPane(panel);
        root.setDefaultButton(save);
        root.registerKeyboardAction(e -> close(Outcome.ESC), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** 창 내용. 홈에서 여는 검사가 칸과 단추를 찾는다(docs/porting/task-dialog.md S4m). */
    public JComponent content() {
        return panel;
    }

    /**
     * 창(프로토타입 open): 메인 창 내용 root가 든 앱 창 위의 앱 모달 창이고 root 가운데다(E-TDLG-7). 물음 창도 root 가운데에 뜬다. 칸 아래
     * 글이 늘고 줄면 크기를 다시 맞춘다. 닫기 단추는 기본대로 숨기기만 한다(계획 4절 Q5). headless 검사는 창을 만들 수 없어 into와 단추를 본다.
     */
    public JDialog dialog(JComponent root) {
        JDialog d = AppIcon.on(new JDialog(SwingUtilities.getWindowAncestor(root), title(editing), Dialog.ModalityType.APPLICATION_MODAL));
        into(d.getRootPane());
        parent = root;
        form.relayout = d::pack;
        close = d::dispose;
        listen(d);
        d.pack();
        d.setLocationRelativeTo(root);
        return d;
    }

    /**
     * 저장 단추(프로토타입 trySave). 친 채 저장이면 막고(D-98), 검사에 걸리면 칸 아래에 모두 보이고 거짓이다(UC-03 5a). 통과하면 controller가
     * 묻고 바꾼 결과다. 겹침이나 범위에서 취소했거나 저장에 실패했으면 거짓이라 창이 남는다(T-OVL-1, T-SAVE-3).
     */
    private boolean trySave() {
        if (form.blocked()) {
            blockedTyped = true;
            return false;
        }
        TaskDraft draft = form.draft();
        List<FieldError> problems = draft.validate();
        form.showErrors(problems);
        seen(problems, false);
        if (!problems.isEmpty()) {
            return false;
        }
        if (editing == null) {
            return tasks.add(draft, ask, new TaskEvents.Way(TaskEvents.Via.DIALOG, ref, by)).done();
        }
        LocalDate[] canceled = new LocalDate[1]; // 취소한 물음의 날
        TaskDraft base = form.emptied() ? opened.at(LocalTime.MIN) : opened; // 비운 시각은 다른 앱이 놓은 시각도 뺀다(S562).
        boolean saved = tasks.update(editing, base, draft, o -> {
            LocalDate day = tasks.savedDay(editing, base, draft);
            boolean insert = followed && !draft.moves(base) || ask.test(o);
            canceled[0] = insert ? null : day;
            return insert;
        }, scope, new TaskEvents.Way(TaskEvents.Via.DIALOG, ref, by)).done();
        if (saved && lost && Objects.equals(draft.startTime(), shown)) {
            tasks.timeLeft();
        }
        LocalDate day = canceled[0];
        if (day != null && !day.equals(draft.date()) && draft.on(day).validate().isEmpty()) {
            opened = opened.on(day);
            form.follow(day);
        }
        TaskDraft merged = saved ? null : tasks.blocked(editing, base, draft);
        Task live = merged == null ? null : tasks.stored(editing);
        if (live != null) { // 다른 앱이 바꾼 칸과 합치면 저장할 수 없다(D-146). 다음 저장은 지금의 최신 값과 견준다.
            lost |= tasks.leavesTime(editing, base, draft);
            shown = merged.startTime();
            editing = live;
            opened = form(data, clock, editing, null).draft().seen(opened.dueDate() == null ? null : opened.seen());
            form.show(merged, editing);
            seen(form.draft().validate(), true);
        }
        return saved;
    }

    /** 저장을 눌러 뜬 빨간 글을 사용 기록에 남긴다. merged는 다른 앱의 값과 합친 뒤인가. */
    private void seen(List<FieldError> problems, boolean merged) {
        problems.forEach(e -> errorFields.add(e.id().field));
        errors(data, Place.TASK_DIALOG, problems, merged);
    }

    /** 떠 있던 동안을 사용 기록에 남긴다. by는 창을 연 길이다. */
    public TaskDialog from(By by) {
        this.by = by;
        return this;
    }

    /** 추가 창은 읽지 않는다. */
    @Override
    public void during(BooleanSupplier busy, Runnable show) {
        Runnable run = editing == null ? show : () -> super.during(busy, show);
        if (by == null) {
            run.run();
        } else {
            recorded(data, run, () -> DialogEvents.taskOpened(ref, by, editing, form.draft(),
                    editing != null && data.getSampleIds().contains(editing.getId())), this::closed);
        }
    }

    private Event closed(long seconds) {
        form.relayout = () -> { }; // 닫힌 창의 크기를 다시 맞추지 않는다.
        return DialogEvents.taskClosed(ref, outcome, presses, errorFields, blockedTyped, form.changed(opened), form.draft(), seconds);
    }

    @Override
    void follow() {
        Task live = tasks.latest(editing);
        if (live != null) {
            TaskDraft was = opened;
            opened = form.follow(was, TaskDraft.of(live, data.today()), live.isDone());
            followed |= opened.moves(was) || was.durationMinutes() > opened.durationMinutes();
        }
    }

    /** 삭제 단추. S4a의 확인과 범위를 묻고 취소면 남는다. 지웠으면 닫고, 저장에 실패해 일정이 남았으면 창도 남는다(DELETE_FAIL_STAYS). */
    private void delete() {
        DeleteScope s = confirmDelete(data, ref, editing, () -> tasks.latest(editing), confirm);
        if (s == null) {
            return;
        }
        tasks.delete(editing, s, new TaskEvents.Way(TaskEvents.Via.DIALOG, ref, by));
        // 저장에 실패하면 TaskBook.restore가 지운 일정을 같은 id의 새 객체로 되돌린다. 남는 창은 그 객체를 고친다. 다른 앱이 처음부터 시작했으면
        // 앱의 데이터는 지웠어도 앞의 값이라 파일의 값을 본다(S571).
        Task back = tasks.stored(editing);
        if (!DELETE_FAIL_STAYS || back == null) {
            close(Outcome.DELETED);
        } else {
            editing = back;
        }
    }

    /** 겹침 물음(D-87). 넣기를 고르면 참. TaskController의 ask로 넘긴다. dialog는 물은 창이고 없으면 null이다(사용 기록). */
    public static boolean askOverlap(AppData data, Ref dialog, Component parent, Overlap overlap) {
        return overlap(data, dialog, () -> choose(parent, OVERLAP, overlapPane(overlap)));
    }

    static boolean overlap(AppData data, Ref dialog, IntSupplier show) {
        return insert(Prompts.ask(data, Prompt.OVERLAP, null, dialog, show, Answer.YES, Answer.CANCEL));
    }

    /** 반복 사본 저장 범위(D-42). 취소나 창 닫기는 null. TaskController의 chooseScope로 넘긴다. */
    public static EditScope chooseScope(AppData data, Ref dialog, Component parent, Task task) {
        return scope(data, dialog, Prompt.SCOPE_EDIT, () -> choose(parent, SCOPE, scopePane(task)));
    }

    static EditScope scope(AppData data, Ref dialog, Prompt prompt, IntSupplier show) {
        return editScope(Prompts.ask(data, prompt, null, dialog, show, SCOPE_ANSWERS));
    }

    /**
     * 삭제 확인(D-41). 반복 사본이면 범위도 묻는다. 취소나 창 닫기는 null이고 TaskController.delete를 부르지 않는다. 떠 있는 동안 latest로
     * 그 일의 최신 값을 보고 닫히면 멈춘다(D-145).
     */
    public static DeleteScope confirmDelete(AppData data, Ref dialog, Task task, Supplier<Task> latest, ToIntFunction<JOptionPane> ask) {
        JOptionPane pane = deletePane(task);
        boolean series = task.getSeriesId() != null;
        return deleteScope(task, Prompts.ask(data, series ? Prompt.SCOPE_DELETE : Prompt.DELETE, null, dialog,
                () -> watched(watch(follow(pane, task, latest)), () -> ask.applyAsInt(pane)),
                series ? SCOPE_ANSWERS : new Answer[] {Answer.YES, Answer.CANCEL}));
    }

    /** confirmDelete의 ask. 확인 창을 띄우고 고른 단추의 번호를 돌려준다. */
    public static int chooseDelete(Component parent, JOptionPane pane) {
        return choose(parent, DELETE, pane);
    }

    /** ask가 답할 때까지만 watch를 켠다. */
    static int watched(Timer watch, IntSupplier ask) {
        watch.start();
        try {
            return ask.getAsInt();
        } finally {
            watch.stop();
        }
    }

    /** 떠 있는 동안 되풀이해 tick을 부르는 멈춘 타이머. 두 번이 1초 안이다(D-145). */
    static Timer watch(Runnable tick) {
        return new Timer(WATCH_MS, e -> tick.run());
    }

    /** 삭제 창의 글을 최신 값에 맞춘다(06 5번, D-145). 열 때 끝낸 일이면 읽지 않고, 지워졌으면 글을 바꾸지 않는다. */
    static Runnable follow(JOptionPane pane, Task task, Supplier<Task> latest) {
        if (task.isDone()) {
            return () -> { };
        }
        String first = (String) pane.getMessage();
        String finished = quoted(task, "은", "는") + " 다른 창에서 끝낸 할 일이에요. "
                + (task.getSeriesId() == null ? "삭제할까요?" : "반복 일정이에요.");
        List<JLabel> lines = new ArrayList<>();
        lines(pane, lines);
        String[] shown = {first};
        return () -> {
            Task now = latest.get();
            String text = now == null ? shown[0] : !now.isDone() ? first
                    : finished + (now.getRewardPoints() > 0 ? " 받은 " + now.getRewardPoints() + "P는 남아요" : "");
            if (!text.equals(shown[0])) {
                shown[0] = text;
                // 줄바꿈은 제목에만 있어 글이 바뀌어도 줄 수가 같다.
                Iterator<String> next = Arrays.stream(text.split("\n")).filter(l -> !l.isBlank()).iterator();
                lines.forEach(l -> l.setText(next.next()));
                fit(SwingUtilities.getWindowAncestor(pane));
            }
        };
    }

    /** pane이 보이는 글의 줄(빈 줄은 빼고). setMessage는 단추까지 새로 만들어 골라 둔 것을 잃으므로 이 글만 바꾼다. */
    private static void lines(Container in, List<JLabel> out) {
        for (Component c : in.getComponents()) {
            if (c instanceof JLabel l && l.getText() != null && !l.getText().isBlank()) {
                out.add(l);
            } else if (c instanceof Container k) {
                lines(k, out);
            }
        }
    }

    /** 바뀐 글에 맞춘다. 가운데를 두어 단추가 제자리다. */
    private static void fit(Window w) {
        if (w != null) {
            int middle = w.getX() + w.getWidth() / 2;
            w.pack();
            w.setLocation(middle - w.getWidth() / 2, w.getY());
        }
    }

    /** 반복 사본의 시각 빼기 범위(D-72, 05 그 밖의 창과 알림). 취소나 창 닫기는 null. TimeEditor가 부른다. */
    static EditScope chooseClear(AppData data, Ref dialog, Component parent, Task task) {
        return scope(data, dialog, Prompt.SCOPE_CLEAR, () -> choose(parent, CLEAR, clearPane(task)));
    }

    /** 예시 지우기 확인(D-74, 06 31번). 지우기를 고르면 참이고 취소나 창 닫기는 거짓이다. TaskController.clearSamples의 confirm으로 넘긴다. */
    public static boolean confirmSamples(AppData data, IntSupplier show) {
        return Prompts.ask(data, Prompt.SAMPLES, null, null, show, Answer.YES, Answer.CANCEL) == 0;
    }

    /** confirmSamples의 show. 확인 창을 띄우고 고른 단추의 번호를 돌려준다. */
    public static int chooseSamples(Component parent, String question) {
        return choose(parent, SAMPLES, samplesPane(question));
    }

    /** 예시 지우기 창 내용. 글은 clearSamples가 만든 물음이고 처음 골라 둔 단추는 취소다(프로토타입 Chooser). */
    static JOptionPane samplesPane(String question) {
        return pane(question, new String[] {"지우기", "취소"}, 1);
    }

    /** 겹침 창 내용. 글은 Overlap.question()이고 처음 골라 둔 단추는 넣기다(05). */
    static JOptionPane overlapPane(Overlap overlap) {
        return pane(overlap.question(), new String[] {"넣기", "취소"}, 0);
    }

    /** 범위 창 내용. 처음 골라 둔 단추는 취소다(프로토타입 Chooser). */
    static JOptionPane scopePane(Task task) {
        return pane(quoted(task, "은", "는") + " 반복 일정이에요. 어디까지 바꿀까요?", SCOPES, 2);
    }

    /** 시각 빼기 범위 창 내용. 처음 골라 둔 단추는 이 일정만이다(프로토타입 TaskController.clearTime). */
    static JOptionPane clearPane(Task task) {
        return pane(quoted(task, "은", "는") + " 반복 일정이에요. 어디까지 시각을 뺄까요?", SCOPES, 0);
    }

    /** 삭제 확인 창 내용. 반복 사본이 아니면 삭제, 취소이고 처음 골라 둔 단추는 둘 다 취소다. */
    static JOptionPane deletePane(Task task) {
        if (task.getSeriesId() == null) {
            return pane(quoted(task, "을", "를") + " 삭제할까요?", new String[] {"삭제", "취소"}, 1);
        }
        return pane(quoted(task, "은", "는") + " 반복 일정이에요.", SCOPES, 2);
    }

    /** 넣기(0)만 참이다. */
    static boolean insert(int answer) {
        return answer == 0;
    }

    /** 이 일정만(0), 이후 반복 모두(1). 취소(2)와 창 닫기(-1)는 null. */
    static EditScope editScope(int answer) {
        return answer == 0 ? EditScope.ONLY_THIS : answer == 1 ? EditScope.THIS_AND_AFTER : null;
    }

    /** 반복 사본이 아니면 삭제(0)만 ONLY_THIS다. 반복 사본은 범위 창과 같은 번호다. */
    static DeleteScope deleteScope(Task task, int answer) {
        if (task.getSeriesId() == null) {
            return answer == 0 ? DeleteScope.ONLY_THIS : null;
        }
        return answer == 0 ? DeleteScope.ONLY_THIS : answer == 1 ? DeleteScope.THIS_AND_AFTER : null;
    }

    /** 고른 단추의 번호. 창을 닫았거나 아직 고르지 않았으면 -1(JOptionPane.CLOSED_OPTION)이다. */
    static int answer(JOptionPane pane) {
        Object[] options = pane.getOptions();
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(pane.getValue())) {
                return i;
            }
        }
        return JOptionPane.CLOSED_OPTION;
    }

    /** 프로토타입 JOptionPane.showOptionDialog와 같은 차례로 창을 만들고 띄우고 닫는다. 단추 글은 로캘을 따르지 않는다. */
    private static int choose(Component parent, String title, JOptionPane pane) {
        JDialog dialog = AppIcon.dialog(pane, parent, title);
        pane.selectInitialValue();
        dialog.setVisible(true);
        dialog.dispose();
        return answer(pane);
    }

    private static String quoted(Task task, String withBatchim, String without) {
        return "'" + task.getTitle() + "'" + Words.josa(task.getTitle(), withBatchim, without);
    }

    private static JOptionPane pane(String message, String[] options, int initial) {
        return new JOptionPane(message, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options, options[initial]);
    }
}
