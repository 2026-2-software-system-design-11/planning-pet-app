package planningpet.schedule.view;

import java.awt.AWTEvent;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.DayPlan;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.ListEvents;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.PlaceEvents;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.WeekRow;

/** 할 일 줄 목록(07). 홈의 그날 목록과 일정관리 오른쪽 목록이 같이 쓴다. 옮기는 몫은 docs/porting/task-rows.md. */
public final class TaskRows extends JPanel implements Scrollable {
    /** 시각 알약을 누르면 할 일, 그 줄이 보이는 목록의 날, 누른 알약, 연 길을 받는다. 시각 고치기 창(S5)이 알약 아래에 뜬다. */
    public interface TimeOpener {
        void open(Task t, LocalDate day, Component anchor, By by);
    }

    /** 그날 일정이 하나도 없을 때의 글(D-33). */
    private static final String NO_PLAN = "아직 일정이 없어요. 작은 계획을 추가해 보세요.";

    /** D-99: 줄을 시간표에 놓으면 할 일, 놓은 날, 손을 놓은 자리의 앱 하루의 분을 받아 결과를 돌려준다. 놓은 자리 옆 글이 들어 있다(없으면 null). */
    public interface Placer {
        TaskSave place(Task t, LocalDate day, int minute);
    }

    private final AppData data;
    private final RewardController reward;
    private final BiConsumer<Task, By> onEdit;
    private final BiConsumer<Task, By> onDelete;
    private final TimeOpener onTime;
    /** 홈의 거르기. 사용 기록이 쓴다. */
    public Supplier<Enum<?>> filter = () -> null;
    /** "끝낸 일 {수}개" 묶음 제목. 묶음이 없으면 목록에 없다. */
    public final JButton doneHead = new JButton();
    /** D-88: 방금 체크해 아직 제자리에 머무는 일. 1.5초 뒤 "끝낸 일" 묶음으로 내려간다. */
    private final Set<Task> lingering = new HashSet<>();
    /** D-88: 마지막 체크에서 1.5초 뒤 머물던 일을 모두 내려보낸다. 이어서 체크하면 다시 센다. 검사가 값과 리스너를 본다. */
    final Timer settleTimer = new Timer(1500, e -> settle());
    /** 홈 목록에 끝내지 않은 줄로 그린 일. 다른 앱에서 끝났는지 본다(D-157). */
    private final Set<Task> open = new HashSet<>();
    /** 목록 위의 마우스 자리. 밖이면 null이다. 홈이 넣고 없으면 줄을 붙잡지 않는다(S246). */
    public Supplier<Point> mouse = () -> null;
    /** 지난번에 본 마우스 자리와 그 자리로 온 시각. */
    private Point at;
    private long movedAt;
    /** 지난번에 그린 묶음과 그 날과 거르기, 같은 것을 지금 값으로 다시 묶는 일. */
    private Map<String, List<Task>> drawn = Map.of();
    private String view = "";
    private Supplier<Map<String, List<Task>>> next = Map::of;
    /** 다른 앱의 저장으로 바뀌었지만 마우스가 나갈 때까지 제자리에 두는 줄과 감추는 줄(S246). */
    private final Set<Task> pinned = new HashSet<>();
    private final Set<Task> hidden = new HashSet<>();
    /** 머무는 일 가운데 다른 앱에서 끝낸 일. */
    private final Set<Task> theirs = new HashSet<>();
    /** 다른 앱이 지운 일을 체크했다(S259). 홈이 짧은 글을 띄운다. */
    public Runnable gone = () -> { };
    /** 이 앱에서 지금 고치는 일. 붙잡지 않는다. */
    private Task mine;
    /** D-94: 지난번에 그린 묶음(due, timed, untimed, period)과 그 날. 머무는 줄을 체크하기 전 자리에 두는 데 쓴다. */
    private Map<String, List<Task>> shown = Map.of();
    private LocalDate shownDay;
    /** "끝낸 일" 묶음을 접었는가. 앱을 끌 때까지 남고 저장하지 않는다. */
    private boolean doneFolded;
    /** 접기를 누르거나 머물던 줄을 내려보낸 뒤 목록을 다시 만든다. 홈 화면(MainScreen)이 넣는다. */
    public Runnable resort = () -> { };
    /** D-99: 일정관리 목록 줄을 끌어 놓을 시간표. 일정관리가 넣는다. 없으면 끌 수 없다(홈 목록). */
    TimetablePanel dropOn;
    /** D-99: 시간표에 놓을 때 부르는 놓기와 놓은 글 상자의 "되돌리기". 일정관리가 넣는다(docs/porting/drag.md C2f). */
    Placer place = (t, day, minute) -> null;
    Supplier<String> undo = () -> null;
    /** D-99: 끄는 중이라 흐리게 그리는 줄의 일. 끌지 않으면 null. 검사가 읽는다. */
    Task lifted;
    /** 끄는 동안 시간표를 굴리는 타이머(30ms마다). 끌지 않으면 null. 검사가 읽는다. */
    Timer rolling;
    /** 끄는 동안 0.5초마다 다른 앱이 그 일을 지웠는지 보는 타이머(S248). 끌지 않으면 null. 검사가 읽는다. */
    Timer watching;
    /** 다른 앱이 그 일을 지웠는가. 화면은 바꾸지 않는다. 일정관리가 넣는다. */
    Predicate<Task> deleted = t -> false;
    /** 다른 앱의 저장을 화면에 보인다. 일정관리가 넣는다. */
    Runnable catchUp = () -> { };
    /** 끌던 일이 지워졌을 때 마우스 옆에 보이는 글. 시간표 밖에서도 보이게 창의 떠 있는 층에 둔다. */
    final DropNote lost = new DropNote();

    /**
     * 둥근 체크는 reward의 complete와 uncomplete를 부르고, 연필, 휴지통, 시각 알약은 누르면 onEdit, onDelete, onTime에 알린다. 그것이
     * 여는 일정 입력 창(S4), 삭제 확인, 시각 고치기 창(S5)은 그 단위가 잇는다(docs/porting/task-rows.md S3v).
     */
    public TaskRows(AppData data, RewardController reward, BiConsumer<Task, By> onEdit, BiConsumer<Task, By> onDelete, TimeOpener onTime) {
        this.data = data;
        this.reward = reward;
        this.onEdit = (t, by) -> own(t, () -> onEdit.accept(t, by));
        this.onDelete = (t, by) -> own(t, () -> onDelete.accept(t, by));
        this.onTime = (t, day, at, by) -> own(t, () -> onTime.open(t, day, at, by));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        settleTimer.setRepeats(false);
        doneHead.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
        doneHead.setFont(Theme.bold(12));
        doneHead.setForeground(Theme.INK_SUB);
        doneHead.setHorizontalAlignment(SwingConstants.LEFT);
        doneHead.setBorder(BorderFactory.createEmptyBorder(14, 6, 4, 0));
        doneHead.setAlignmentX(LEFT_ALIGNMENT);
        doneHead.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        doneHead.addActionListener(e -> {
            doneFolded = !doneFolded;
            int done = drawn.getOrDefault("done", List.of()).size();
            data.usage().record(() -> ListEvents.folded(ListPlace.HOME, doneFolded, done));
            resort.run();
        });
    }

    /** D-88: 머물던 끝낸 줄을 "끝낸 일" 묶음으로 내려보낸다(1.5초가 지난 것과 같다). */
    public void settle() {
        settleTimer.stop();
        int rows = lingering.size();
        int others = (int) lingering.stream().filter(theirs::contains).count();
        if (rows > 0) {
            data.usage().record(() -> ListEvents.settled(rows, others));
        }
        if (held()) {
            rows().filter(theirs::contains).forEach(pinned::add);
        }
        theirs.clear();
        lingering.clear();
        resort.run();
    }

    /** 다른 실행의 값을 읽었다. 거기서 끝낸 줄도 제자리에서 회색이 되고 1.5초 뒤 내려간다(S245). 목록이 보이지 않으면 바로 내려간다. */
    public void read() {
        List<Task> done = open.stream().filter(Task::isDone).toList();
        boolean moved = mine != null && !alive(mine) || !others(drawn).equals(others(lay(next.get())));
        if (!done.isEmpty() && Press.shown(this)) {
            lingering.addAll(done);
            theirs.addAll(done);
            settleTimer.restart();
        }
        if (moved && held() && rows().findAny().isPresent()) {
            rows().filter(t -> !alive(t) || t != mine && (!lingering.contains(t) || theirs.contains(t))).forEach(pinned::add);
            hidden.clear();
            hidden.addAll(data.getBook().getTasks());
            rows().forEach(hidden::remove);
        }
    }

    /** 마우스가 목록 밖으로 나갔거나 10초 그대로면 붙잡은 줄을 놓는다. 앱 창이 0.5초마다 부른다. */
    public void follow() {
        if (!held() && holding()) {
            resort.run();
        }
    }

    /** 지난번에 그린 줄. */
    private Stream<Task> rows() {
        return drawn.values().stream().flatMap(List::stream);
    }

    /** 지금 보이는 일정 줄의 수. 접은 "끝낸 일"은 세지 않는다. */
    public int visible() {
        return drawn.entrySet().stream().filter(e -> !doneFolded || !e.getKey().equals("done")).mapToInt(e -> e.getValue().size()).sum();
    }

    private boolean holding() {
        return !pinned.isEmpty() || !hidden.isEmpty();
    }

    /** 마우스가 목록 위에 있고 10초 안에 움직였는가(S246, S282). */
    private boolean held() {
        Point p = mouse.get();
        long now = Press.motion().now();
        if (!Objects.equals(p, at)) {
            at = p;
            movedAt = now;
        }
        return p != null && now - movedAt < 10_000_000_000L;
    }

    /** 이 앱에서 t를 고친다. 그 줄은 바로 옮겨 간다(S246). */
    private void own(Task t, Runnable act) {
        mine = t;
        boolean was = pinned.remove(t);
        Object before = drawn;
        theirs.remove(t);
        try {
            act.run();
        } finally {
            mine = null;
            if (was && before == drawn) {
                pinned.add(t); // 창을 열었다 취소했다.
            }
        }
    }

    /** 지워지지 않았는가. */
    private boolean alive(Task t) {
        return data.getBook().find(t.getId()) != null;
    }

    /** 고치는 일을 뺀 묶음들. */
    private List<List<Task>> others(Map<String, List<Task>> groups) {
        return groups.values().stream().map(l -> l.stream().filter(t -> t != mine).toList()).toList();
    }

    /** 날과 거르기가 view인 묶음. 마우스가 목록 위면 붙잡은 줄은 지난번에 그린 자리이고, 아니면 모두 놓는다. */
    private Map<String, List<Task>> hold(String view, Map<String, List<Task>> groups, Supplier<Map<String, List<Task>>> again) {
        if (!view.equals(this.view) || !held()) {
            pinned.clear();
            hidden.clear();
        }
        this.view = view;
        next = again;
        drawn = lay(groups);
        if (holding() && rows().findAny().isEmpty()) { // 보이는 줄이 없으면 붙잡지 않는다.
            pinned.clear();
            hidden.clear();
            drawn = lay(groups);
        }
        return drawn;
    }

    /** 붙잡은 줄과, 붙잡는 동안 이 앱에서 체크해 머무는 줄(D-88)은 지난번에 그린 자리다. 새 목록에서 빠진 줄(D-66)은 바로 빠진다. */
    private Map<String, List<Task>> lay(Map<String, List<Task>> fresh) {
        Set<Task> stay = new HashSet<>(pinned);
        if (holding()) {
            rows().filter(t -> lingering.contains(t) && fresh.values().stream().anyMatch(l -> l.contains(t))).forEach(stay::add);
        }
        Map<String, List<Task>> out = new LinkedHashMap<>();
        fresh.forEach((name, l) -> out.put(name, new ArrayList<>(l.stream().filter(t -> !stay.contains(t) && !hidden.contains(t)).toList())));
        drawn.forEach((name, before) -> {
            for (int i = 0; i < before.size(); i++) {
                if (stay.contains(before.get(i))) {
                    place(before, i, out.get(name));
                }
            }
        });
        return out;
    }

    /** before의 i째 줄을 그 앞 줄 뒤에 넣는다. */
    private static void place(List<Task> before, int i, List<Task> into) {
        int at = 0;
        for (int k = i - 1; k >= 0 && at == 0; k--) {
            at = into.indexOf(before.get(k)) + 1;
        }
        into.add(at, before.get(i));
    }

    /** 체크한 뒤 아직 제자리에 머무는 일이 있는가(D-88). */
    public boolean settling() {
        return !lingering.isEmpty();
    }

    /**
     * 줄 t가 목록의 보이는 칸에 들게 굴린다(docs/porting/quick-add.md O2, 프로토타입과 일부러 다름). 다시 놓기(revalidate)를 기다리지
     * 않고 보이는 칸과 목록을 지금 놓은 뒤 굴린다. t의 줄이 없으면 그대로다.
     */
    public void reveal(Task t) {
        getParent().doLayout();
        doLayout();
        for (Component c : getComponents()) {
            if (holds(c, t)) {
                scrollRectToVisible(c.getBounds());
            }
        }
    }

    /** 지금 놓은 목록에서 t의 첫 줄. 없으면 null. */
    private JComponent rowOf(Task t) {
        getParent().doLayout();
        doLayout();
        return (JComponent) Arrays.stream(getComponents()).filter(c -> holds(c, t)).findFirst().orElse(null);
    }

    /** c나 그 안의 부품이 t의 체크인가. */
    private static boolean holds(Component c, Task t) {
        if (c instanceof JComponent j && j.getClientProperty(Task.class) == t) {
            return true;
        }
        return c instanceof Container k && Arrays.stream(k.getComponents()).anyMatch(x -> holds(x, t));
    }

    /**
     * 홈 그날 목록(06 6번, D-31): 맨 위 "오늘 마감"인 기간 할 일, 시각 있는 일정을 시각과 함께, 그 아래 "시각 없는 할 일"(D-41), 맨
     * 아래 "기간 안에 할 일"(D-70), 맨 아래 "끝낸 일"(D-88). 일정이 하나도 없는 날은 흐린 안내다(D-33, docs/porting/task-rows.md S3w, S3x).
     */
    public void showPlan(DayPlan plan) {
        showPlan(plan, name -> true, NO_PLAN);
    }

    /**
     * "끝낸 일" 묶음("done")은 keep에 들 때만 보인다. 머무는 줄은 체크하기 전 묶음의 줄이므로 거르기를 켜도 1.5초 머문다(D-88,
     * D-94). 그날 일정이 있는데 남은 줄이 없으면 none을 보인다(D-133).
     */
    public void showPlan(DayPlan plan, Predicate<String> keep, String none) {
        clear();
        LocalDate day = plan.date();
        boolean all = keep.test("done");
        Map<String, List<Task>> groups = hold(day + " " + all, planned(plan, all), () -> planned(data.getBook().dayPlan(day), all));
        remember(plan);
        groups.get("due").forEach(t -> add(row(t, time(t), null, day)));
        groups.get("timed").forEach(t -> add(row(t, t.timed() ? data.getBook().timeText(t) : "", null, day)));
        group("시각 없는 할 일", groups.get("untimed"), day);
        group("기간 안에 할 일", groups.get("period"), day);
        List<Task> done = groups.get("done");
        if (groups.values().stream().allMatch(List::isEmpty)) {
            add(empty(plan.isEmpty() ? NO_PLAN : none));
        }
        if (!done.isEmpty()) {
            doneHead.setText("끝낸 일 " + done.size() + "개");
            doneHead.setIcon(fold(doneFolded));
            doneHead.setToolTipText(doneFolded ? "펼치기" : "접기");
            doneHead.getAccessibleContext().setAccessibleName("끝낸 일 " + done.size() + "개 " + (doneFolded ? "펼치기" : "접기"));
            add(doneHead);
            if (!doneFolded) {
                done.forEach(t -> add(row(t, t.onTimetable(data.today()) ? data.getBook().timeText(t) : "", null, day)));
            }
        }
        revalidate();
        repaint();
    }

    /**
     * 거르기 "마감 임박"(06 6번, D-140): tasks의 차례로 끝내지 않은 줄과 머무는 줄을 보이고 없으면 none이다. 다른 거르기로 돌아갈 때
     * 머무는 줄의 자리를 알게 그날 목록 plan의 묶음도 적어 둔다.
     */
    public void showDue(DayPlan plan, List<Task> tasks, String none) {
        clear();
        remember(plan);
        LocalDate today = data.today();
        hold("마감 임박", soon(tasks), () -> soon(data.getBook().dueSoon())).get("soon").forEach(t -> {
            if (!tasks.contains(t)) { // 붙잡은 줄
                add(row(t, time(t), null, t.period() ? t.listDay(today) : t.getDate()));
                return;
            }
            String text = data.getBook().dayText(t, plan.date());
            String time = !t.timedOnListDay(today) ? "" : text != null ? text : data.getBook().timeText(t);
            add(row(t, time, null, t.listDay(today), text == null || t.timed() ? data.getBook().dueText(t) : text));
        });
        if (getComponentCount() == 0) {
            add(empty(none));
        }
        revalidate();
        repaint();
    }

    private void clear() {
        removeAll();
        open.clear();
    }

    /** D-88: 끝낸 일은 체크한 자리에 잠깐 머문 뒤 맨 아래 "끝낸 일" 묶음으로 내려간다. 내려갔는가. */
    private boolean down(Task t) {
        return t.isDone() && !lingering.contains(t);
    }

    /** 그날 목록의 묶음마다 내려가지 않은 줄. 머무는 줄은 체크하기 전 자리다. */
    private Map<String, List<Task>> groups(DayPlan plan) {
        Map<String, List<Task>> groups = new LinkedHashMap<>();
        groups.put("due", new ArrayList<>(plan.dueToday()));
        groups.put("timed", new ArrayList<>(plan.timed().stream().filter(t -> !down(t)).toList()));
        groups.put("untimed", new ArrayList<>(plan.untimed().stream().filter(t -> !down(t)).toList()));
        groups.put("period", new ArrayList<>(plan.period()));
        stay(groups, plan.date());
        return groups;
    }

    /** 머무는 줄의 자리를 알게 적어 둔다. */
    private void remember(DayPlan plan) {
        shown = groups(plan);
        shownDay = plan.date();
    }

    /** showPlan이 그릴 묶음. all이면 "끝낸 일"까지다. */
    private Map<String, List<Task>> planned(DayPlan plan, boolean all) {
        Map<String, List<Task>> groups = groups(plan);
        groups.put("done", all ? Stream.of(plan.timed(), plan.untimed()).flatMap(List::stream).filter(this::down).toList() : List.of());
        return groups;
    }

    private Map<String, List<Task>> soon(List<Task> tasks) {
        return Map.of("soon", tasks.stream().filter(t -> !down(t)).toList());
    }

    /** 시각 없는 묶음의 줄의 시각. 붙잡은 줄은 다른 앱이 시각을 정했을 수 있다. */
    private String time(Task t) {
        return pinned.contains(t) && t.onTimetable(data.today()) ? data.getBook().timeText(t) : "";
    }

    /** 줄이 없을 때의 흐린 글. */
    private static JLabel empty(String text) {
        JLabel empty = Ui.hint(text);
        empty.setFont(Theme.font(13));
        empty.setForeground(Theme.INK_SUB);
        empty.setBorder(BorderFactory.createEmptyBorder(16, 6, 0, 0));
        return empty;
    }

    /** 일정관리 목록(06 7번): 줄마다 그 줄의 날을 줄 앞 날짜와 목록의 날로 넘긴다. 줄이 없으면 흐린 안내다(05 일정관리). */
    public void show(List<WeekRow> rows) {
        removeAll();
        if (rows.isEmpty()) {
            add(Ui.hint("이번 주에 시각 없는 할 일이 없어요."));
        }
        rows.forEach(r -> add(row(r.task(), null, r.day(), r.day())));
        revalidate();
        repaint();
    }

    /**
     * D-94: 머무는 줄은 체크하기 전에 그린 묶음과 순서 그대로 둔다. 끝낸 기간 할 일은 dayPlan에서 "시각 없는 할 일"로 옮겨 가므로
     * 지난번 묶음으로 돌려놓는다. 그 날 목록에서 빠진 일(다른 날을 보며 끝낸 기간 할 일, D-66)은 그대로 빠진다.
     */
    private void stay(Map<String, List<Task>> groups, LocalDate day) {
        if (day.equals(shownDay)) {
            Set<Task> here = new HashSet<>();
            groups.values().forEach(here::addAll);
            shown.forEach((name, before) -> {
                for (int i = 0; i < before.size(); i++) {
                    Task t = before.get(i);
                    if (!lingering.contains(t) || !here.contains(t)) {
                        continue;
                    }
                    groups.values().forEach(l -> l.remove(t));
                    place(before, i, groups.get(name));
                }
            });
        }
    }

    /** 묶음 제목 앞의 작은 삼각형. 펼쳤으면 아래, 접었으면 오른쪽을 가리킨다. */
    private static Icon fold(boolean folded) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.INK_SUB);
                if (folded) {
                    g.fillPolygon(new int[] {x + 2, x + 8, x + 2}, new int[] {y + 1, y + 5, y + 9}, 3);
                } else {
                    g.fillPolygon(new int[] {x, x + 10, x + 5}, new int[] {y + 2, y + 2, y + 8}, 3);
                }
                g.dispose();
            }

            @Override
            public int getIconWidth() {
                return 10;
            }

            @Override
            public int getIconHeight() {
                return 10;
            }
        };
    }

    /** 제목 아래에 묶음의 줄. 비면 제목도 없다. */
    private void group(String name, List<Task> tasks, LocalDate day) {
        if (tasks.isEmpty()) {
            return;
        }
        JLabel head = Ui.hint(name);
        head.setFont(Theme.bold(12));
        head.setForeground(Theme.INK_SUB);
        head.setBorder(BorderFactory.createEmptyBorder(14, 6, 4, 0));
        add(head);
        tasks.forEach(t -> add(row(t, time(t), null, day)));
    }

    /**
     * 제목 칸. 글(getText)은 HTML(화면 읽기 프로그램이 읽는다)이고, 그림은 한 줄로 그려 칸 폭을 넘으면 "…"로 줄인다. HTML 라벨은 좁으면
     * 두 줄로 꺾여 줄 높이를 넘었다. 끝낸 일은 흐린 글에 취소선, 메모가 있으면 끝에 흐린 "메모"다(docs/porting/task-rows.md S3t).
     * 일정관리 목록은 줄 앞 날짜 date("11/14 ")를 줄이지 않고 제목이 그 뒤 남는 폭을 받는다. dim이면 흐린 글이다(D-69, D-94).
     */
    public static final class TitleLabel extends JLabel {
        private final Task t;
        private final String date;
        private final boolean dim;

        TitleLabel(Task t, String date, boolean dim) {
            super("<html>" + date + (t.isDone() ? "<s>" + Ui.esc(t.getTitle()) + "</s>" : Ui.esc(t.getTitle()))
                    + (t.getMemo().isBlank() ? "" : " <font size='2' color='" + Theme.hex(Theme.INK_SUB) + "'>메모</font>") + "</html>");
            this.t = t;
            this.date = date;
            this.dim = dim;
            setFont(Theme.font(14));
            setMinimumSize(new Dimension(0, 0));
            setPreferredSize(new Dimension(40, 24));
        }

        private int memoWidth(FontMetrics sm) {
            return t.getMemo().isBlank() ? 0 : sm.stringWidth("메모") + 5;
        }

        /** 지금 폭에서 그리는 제목 글(날짜 뒤, "…"로 줄였으면 그 글). 검사가 읽는다(T-LIST-9). */
        public String shown() {
            FontRenderContext frc = getFontMetrics(getFont()).getFontRenderContext();
            int max = getWidth() - Ui.width(date, getFont(), frc) - memoWidth(getFontMetrics(Theme.font(11)));
            return Ui.fit(t.getTitle(), getFont(), frc, max);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics fm = g.getFontMetrics(getFont());
            String text = shown();
            int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g.setFont(getFont());
            g.setColor(t.isDone() || dim ? Theme.INK_DIM : Theme.INK);
            g.drawString(date + text, 0, y);
            int dx = Ui.width(date, getFont(), g.getFontRenderContext());
            int tw = dx + Ui.width(text, getFont(), g.getFontRenderContext());
            if (t.isDone()) {
                g.fillRect(dx, y - fm.getAscent() / 3 - 1, tw - dx, 1);
            }
            if (!t.getMemo().isBlank()) {
                g.setFont(Theme.font(11));
                g.setColor(Theme.INK_DIM);
                g.drawString("메모", tw + 5, y);
            }
            g.dispose();
        }
    }

    /**
     * 제목 아래 둘째 줄 왼쪽의 표시(D-94). 흐린 마감 글("~11/22까지", D-65)과 하려던 일("17일에 하려던 일", D-67), 빨간 "오늘 마감"이나
     * "마감"(D-70, D-93), 빨간 "지난 날"(D-44, 일정관리 목록) 순이다. 하나도 없으면 null(docs/porting/task-rows.md S3u).
     */
    static JLabel marks(String due, String note, String tag, boolean past) {
        StringBuilder html = new StringBuilder();
        BiConsumer<String, String> part = (text, color) -> {
            if (text != null) {
                html.append(html.length() == 0 ? "" : " ").append("<font color='").append(color).append("'>").append(text)
                        .append("</font>");
            }
        };
        String subHex = Theme.hex(Theme.INK_SUB);
        String dangerHex = Theme.hex(Theme.DANGER);
        part.accept(due, subHex);
        part.accept(note, subHex);
        part.accept(tag, dangerHex);
        part.accept(past ? "지난 날" : null, dangerHex);
        if (html.length() == 0) {
            return null;
        }
        JLabel label = new JLabel("<html>" + html + "</html>");
        label.setFont(Theme.font(12));
        label.setBorder(BorderFactory.createEmptyBorder(0, RoundCheck.SIZE + 10, 0, 0));
        return label;
    }

    /** D-67: 시각을 정한 날에 못 끝낸 기간 할 일이면 "{일}일에 하려던 일"(정한 날의 일), 아니면 null. */
    static String missedNote(Task t, LocalDate today) {
        return t.missed(today) ? t.getDate().getDayOfMonth() + "일에 하려던 일" : null;
    }

    /**
     * D-70, D-93: 끝내지 않은 기간 할 일을 마감 날 목록(listDay)에서 보면, 그날이 오늘이면 "오늘 마감", 앞날이면 "마감"이다. 마감이
     * 지났으면 null이다.
     */
    static String dueTag(Task t, LocalDate listDay, LocalDate today) {
        if (!t.period() || t.isDone() || !t.getDueDate().equals(listDay)) {
            return null;
        }
        return listDay.equals(today) ? "오늘 마감" : listDay.isAfter(today) ? "마감" : null;
    }

    /** 고정 일정 줄의 "고정" 꼬리표(D-35): TRACK 바탕, CARD_LINE 테두리의 작은 둥근 꼬리표다. 부를 때마다 새 라벨이다. */
    static JLabel fixedTag() {
        JLabel tag = new JLabel("고정") {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.TRACK);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.setColor(Theme.CARD_LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        tag.setFont(Theme.bold(11));
        tag.setForeground(Theme.INK_SUB);
        tag.setBorder(BorderFactory.createEmptyBorder(2, 7, 2, 7));
        return tag;
    }

    /**
     * 할 일 한 줄. time이 ""이면 "시각 정하기", listDay는 이 줄이 보이는 목록의 날이다(D-65). 순서는 D-59, 아래에 가는 선, 끝낸 줄은
     * 민트빛 바탕. rowDay가 있으면 일정관리 목록 줄이라 줄 앞에 그 날짜를 붙이고 작은 시계
     * 단추와 연필, 휴지통을 둘째 줄에 둔다(time은 쓰지 않는다, D-102, docs/porting/schedule.md S5a2). 홈 목록은 null이다.
     */
    JPanel row(Task t, String time, LocalDate rowDay, LocalDate listDay) {
        return row(t, time, rowDay, listDay, data.getBook().dueText(t));
    }

    /** due는 둘째 줄의 마감 글이다. "마감 임박"의 시작 전 일은 기간 글이다(D-140). */
    private JPanel row(Task t, String time, LocalDate rowDay, LocalDate listDay, String due) {
        boolean withDate = rowDay != null;
        if (!withDate && !t.isDone()) {
            open.add(t);
        }
        // 마우스를 올린 줄은 DAY 바탕이다(디자인 시스템 10절 홈, docs/porting/task-rows.md S3z).
        boolean[] over = {false};
        boolean deleted = pinned.contains(t) && !alive(t);
        JPanel row = new JPanel(new BorderLayout(6, 0)) {
            @Override
            public void paint(Graphics graphics) {
                // D-99: 끄는 동안 그 줄은 흐리게 남는다. 다른 앱이 지운 줄도 흐리다(S246).
                Graphics2D g = (Graphics2D) graphics.create();
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, lifted == t || deleted ? 0.4f : 1f));
                super.paint(g);
                g.dispose();
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // 줄을 누르는 동안 배율 없이 바탕만 MINT_PALE로 간다(design-system.md 11절).
                Press press = Press.of(this);
                if (t.isDone() || over[0] || press.value() > 0) {
                    Color clear = new Color(Theme.MINT_PALE.getRGB() & 0xFFFFFF, true);
                    g.setColor(press.mix(over[0] ? Theme.DAY : t.isDone() ? Theme.ROW_DONE : clear, Theme.MINT_PALE));
                    g.fillRoundRect(0, 1, getWidth(), getHeight() - 3, 12, 12);
                }
                g.setColor(Theme.CARD_EDGE);
                g.fillRect(6, getHeight() - 1, getWidth() - 12, 1);
                g.dispose();
            }

            @Override
            public Dimension getMaximumSize() {
                // 일정관리 목록 줄은 둘째 줄이 한 줄인지 두 줄인지(D-94)에 따라 높이가 바뀐다.
                return withDate ? new Dimension(Integer.MAX_VALUE, getPreferredSize().height) : super.getMaximumSize();
            }
        };
        row.setOpaque(false);
        row.setBorder(withDate ? BorderFactory.createEmptyBorder(3, 6, 3, 4) : BorderFactory.createEmptyBorder(5, 6, 6, 4));
        row.setAlignmentX(LEFT_ALIGNMENT);
        JCheckBox box = RoundCheck.style(new JCheckBox());
        box.setSelected(t.isDone());
        box.putClientProperty(Task.class, t);
        box.getAccessibleContext().setAccessibleName((t.isDone() ? "끝냄 취소: " : "끝냄: ") + t.getTitle());
        // UC-07, UC-08: 끝내지 않은 일은 끝내고 끝낸 일은 체크를 푼다(프로토타입 TaskController.check의 갈래).
        // D-88: 홈 목록에서 체크하면 제자리에 머물고 마지막 체크에서 1.5초 뒤 묶음으로 내려간다. 풀면 바로 제자리다.
        box.addActionListener(e -> own(t, () -> {
            if (t.isDone()) {
                lingering.remove(t);
                reward.uncomplete(t, withDate ? ListPlace.SCHEDULE_LIST : ListPlace.HOME);
            } else {
                if (!withDate) {
                    lingering.add(t);
                    if (isShowing()) {
                        settleTimer.restart();
                    }
                }
                reward.complete(t, withDate ? ListPlace.SCHEDULE_LIST : ListPlace.HOME, withDate ? null : filter.get());
            }
            if (!alive(t)) {
                gone.run();
            }
        }));
        LocalDate today = data.today();
        // D-69: 일정관리 목록의 지난 반복 사본은 흐린 제목과 걸리는 시간이다.
        boolean dim = withDate && t.pastCopy(today);
        JLabel minutes = new JLabel(t.getDurationMinutes() + "분", JLabel.RIGHT);
        minutes.setFont(Theme.font(13));
        minutes.setForeground(t.isDone() || dim ? Theme.INK_DIM : Theme.INK_SUB);
        minutes.setPreferredSize(new Dimension(Math.max(34, minutes.getPreferredSize().width), 20));
        int iconButton = withDate ? 26 : 28;
        CircleButton pencil = new CircleButton(Icons.Kind.PENCIL, iconButton, "수정", true);
        ListPlace place = withDate ? ListPlace.SCHEDULE_LIST : ListPlace.HOME;
        pencil.addActionListener(e -> onEdit.accept(t, new By(From.PENCIL, place)));
        CircleButton trash = new CircleButton(Icons.Kind.TRASH, iconButton, "삭제", true);
        trash.addActionListener(e -> onDelete.accept(t, new By(From.TRASH, place)));
        // D-94, D-102: 끝낸 줄은 시각을 정하지 않는다. 홈의 지난 날 목록에서 기간 할 일의 시각은 정하지 않는다. 일정관리 목록의 지난 날
        // 줄은 마감이 남았으면 오늘로 정하고(D-99), 마감이 지났으면 정하지 않는다.
        boolean pastPeriod = !t.isDone() && t.period() && listDay.isBefore(today) && (!withDate || t.getDueDate().isBefore(today));
        String why = !pastPeriod ? null : withDate ? "마감이 지난 일은 시각을 정할 수 없어요" : "지난 날에는 시각을 정할 수 없어요";
        TimePill when = withDate ? TimePill.icon(t.isDone(), t.isDone() || pastPeriod, why)
                : new TimePill(time, t.isDone(), t.isDone() || pastPeriod, why);
        // 마감이 지난 줄은 목록의 날(지난 날)을 그대로 넘겨 시각 고치기 창을 여는 쪽도 막는다(D-99, 06 T-EDIT-42).
        boolean toToday = withDate && t.period() && listDay.isBefore(today) && !t.getDueDate().isBefore(today);
        LocalDate openDay = toToday ? today : listDay;
        boolean[] byRow = new boolean[1]; // 줄을 눌러 시각 단추가 눌리는 중인가
        when.addActionListener(e -> onTime.open(t, openDay, when,
                new By(byRow[0] ? From.ROW_CLICK : withDate ? From.SCHEDULE_CLOCK : From.HOME_PILL, place)));
        // D-35: 고정 일정도 체크한다. 체크 옆에 "고정" 꼬리표를 둔다.
        row.add(t.getKind() == Kind.FIXED ? middle(box, fixedTag()) : middle(box), BorderLayout.WEST);
        String date = withDate ? rowDay.getMonthValue() + "/" + rowDay.getDayOfMonth() + " " : "";
        TitleLabel label = new TitleLabel(t, date, dim);
        // D-33: 메모가 있으면 제목이나 줄 빈 곳에 마우스를 올렸을 때 보인다. 일정관리 목록의 마감이 지난 줄은 까닭이 먼저다(D-99).
        String tip = withDate && t.pastDue(today) ? lockedTip(t) : memoTip(t);
        label.setToolTipText(tip);
        row.setToolTipText(tip);
        row.add(label, BorderLayout.CENTER);
        // D-94: 마감 글, 하려던 일, "오늘 마감"과 "마감"은 제목 아래 둘째 줄 왼쪽이다. 제목이 줄의 폭을 먼저 받는다.
        // D-44, D-69, D-78: 일정관리 목록에서 끝내지 않은 일의 세는 날이 지났으면 "지난 날"이다. 지난 반복 사본과 끝낸 일은 없다.
        // D-102: 일정관리 목록의 마감 날 줄은 줄 앞 날짜가 마감 날이라 "~11/22까지"를 빼고 "마감", "오늘 마감"만 보인다.
        boolean past = withDate && !t.isDone() && t.countDay().isBefore(today) && !t.pastCopy(today);
        String tag = dueTag(t, listDay, today);
        JLabel marks = marks(withDate && tag != null ? null : due, missedNote(t, today), tag, past);
        if (withDate) {
            // 일정관리 오른쪽 목록은 좁아서 걸리는 시간만 첫 줄 오른쪽이고 단추는 둘째 줄 오른쪽에 틈 없이 둔다(D-102).
            row.add(middle(minutes), BorderLayout.EAST);
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            buttons.add(when);
            buttons.add(pencil);
            buttons.add(trash);
            row.add(SecondLine.of(marks, buttons), BorderLayout.SOUTH);
        } else {
            row.add(middle(when, minutes, pencil, trash), BorderLayout.EAST);
            if (marks != null) {
                row.add(marks, BorderLayout.SOUTH);
            }
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, marks == null ? 44 : 62));
        }
        // 줄과 제목 칸을 오른쪽 버튼으로 누르면 수정, 삭제 메뉴다(05 홈 "할 일 고치기와 지우기", docs/porting/task-rows.md S3y).
        // 운영체제마다 누를 때나 뗄 때 팝업 깃발이 서서 둘 다 본다. 빨리 두 번 누르면 수정이다.
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    TaskMenu.of(data, place, onEdit, onDelete, t).show(e.getComponent(), e.getX(), e.getY());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                mousePressed(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                // D-102: 한 번 누르면 아무 일도 없고 두 번 누르면 수정이다. 설정 "목록 누르기"를 켜면 왼쪽 단추 한 번이 시각 단추를 누른 것과
                // 같고(흐린 단추면 아무 일도 없다) 두 번째 누름은 아무 일도 하지 않는다(docs/porting/list-click.md C3a).
                if (data.isListClickTime()) {
                    if (e.getClickCount() == 1 && SwingUtilities.isLeftMouseButton(e)) {
                        byRow[0] = true;
                        try {
                            when.doClick(0);
                        } finally {
                            byRow[0] = false;
                        }
                    }
                } else if (e.getClickCount() == 2) {
                    onEdit.accept(t, new By(From.DOUBLE_CLICK, place));
                }
            }
        };
        label.addMouseListener(mouse);
        row.addMouseListener(mouse);
        // 줄 바탕과 제목을 누르면 줄이 눌린다. 체크, 시각 알약, 연필, 휴지통은 그 부품만 눌린다.
        Press.watchMouse(row, label);
        // D-99: 끝낸 줄과 마감이 지난 기간 할 일(#272)은 끌리지 않는다.
        if (withDate && !t.isDone() && !t.pastDue(today) && dropOn != null) {
            draggable(t, row, label);
        }
        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                over[0] = true;
                row.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                // 마우스가 아직 줄 안(자식 위)이면 바탕을 둔다. 창 없는 줄은 보이지 않아 늘 끈다.
                over[0] = row.isShowing() && row.getMousePosition(true) != null;
                row.repaint();
            }
        };
        // 줄과 줄 안 버튼 위에 있는 동안이다. 듣는이가 없는 걸리는 시간, 둘째 줄, "고정" 위의 마우스는 줄이 받는다.
        List.of(row, label, box, pencil, trash, when).forEach(c -> c.addMouseListener(hover));
        return row;
    }

    /** D-99: 체크박스, 연필, 휴지통을 뺀 줄을 잡아 시간표로 끈다. 줄 위는 펼친 손, 끄는 동안 쥔 손, 놓을 수 없는 날 위는 금지 모양이다. */
    private void draggable(Task t, JComponent... parts) {
        MouseAdapter drag = new MouseAdapter() {
            private Point from;
            private boolean on;
            /** 끌기를 시작한 때. 사용 기록에 쓴다. */
            private long began;
            /** D-99: 끄는 동안 마우스가 시간표 끝에 머물면 굴린다. inView는 보이는 칸 좌표의 마우스 자리다. */
            private Point inView;
            private Component held;
            /** 마지막 마우스 자리(held 좌표). */
            private Point last;
            private final Timer roll = new Timer(30,
                    ev -> held.setCursor(dropOn.dragTo(dropOn.roll(inView, 30)) ? DragCursors.NO : DragCursors.GRAB));
            /** D-99: 끄는 동안 Esc를 누르면 그만두고, 상자가 시간표 밖에 놓을 때처럼 줄 자리로 돌아간다. */
            private final AWTEventListener esc = ev -> {
                if (ev.getID() == KeyEvent.KEY_PRESSED && ((KeyEvent) ev).getKeyCode() == KeyEvent.VK_ESCAPE) {
                    stop();
                    ended(t, PlaceEvents.Outcome.ESCAPED, seconds());
                    DragReturn.start(parts[0], SwingUtilities.convertPoint(held, last, parts[0]), dropOn.boxSize(t));
                }
            };

            /** 다른 앱이 지웠으면 끌기를 끝내고 글을 보인다(S248). 돌아갈 줄이 없어 돌아가는 상자도 없다. */
            private final Timer watch = new Timer(500, ev -> {
                if (deleted.test(t)) {
                    stop();
                    ended(t, PlaceEvents.Outcome.GONE, seconds());
                    JRootPane root = SwingUtilities.getRootPane(dropOn);
                    if (root != null) {
                        Point at = SwingUtilities.convertPoint(dropOn.getParent(), inView, root.getLayeredPane());
                        root.getLayeredPane().add(lost, JLayeredPane.POPUP_LAYER);
                        lost.open("다른 창에서 지운 할 일이에요", null, at.x + 12, at.y + 12, at.x - 12, null);
                    }
                    catchUp.run();
                }
            });

            private long seconds() {
                return (System.nanoTime() - began) / 1_000_000_000L;
            }

            private void stop() {
                on = false;
                watching = null;
                watch.stop();
                from = null;
                lifted = null;
                rolling = null;
                roll.stop();
                Toolkit.getDefaultToolkit().removeAWTEventListener(esc);
                for (JComponent c : parts) {
                    c.setCursor(DragCursors.OPEN);
                }
                dropOn.drag(null);
                // 기간 할 일의 두 줄이 함께 흐렸다 진해지도록 목록 전체를 다시 그린다(프로토타입과 일부러 다름, docs/porting/drag.md E-DRAG-4).
                TaskRows.this.repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                from = SwingUtilities.isLeftMouseButton(e) ? e.getPoint() : null;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (from == null || !on && from.distance(e.getPoint()) <= 5) {
                    return;
                }
                if (!on) {
                    on = true;
                    began = System.nanoTime();
                    Press.of(parts[0]).cut(); // 끌기 모습(D-99)이 줄의 눌림을 이어받는다
                    lifted = t;
                    TaskRows.this.repaint();
                    Toolkit.getDefaultToolkit().addAWTEventListener(esc, AWTEvent.KEY_EVENT_MASK);
                    dropOn.drag(t);
                    held = e.getComponent();
                    rolling = roll;
                    roll.start();
                    lost.close();
                    watching = watch;
                    watch.start();
                }
                inView = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), dropOn.getParent());
                last = e.getPoint();
                e.getComponent().setCursor(dropOn.dragTo(onTable(e)) ? DragCursors.NO : DragCursors.GRAB);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!on) {
                    from = null;
                    return;
                }
                Point p = onTable(e);
                TimetablePanel.Spot spot = p == null ? null : dropOn.spotAt(p);
                stop();
                long seconds = seconds(); // 놓은 뒤에 묻는 동안은 세지 않는다.
                Point back = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), parts[0]);
                if (spot == null) {
                    ended(t, PlaceEvents.Outcome.OUTSIDE, seconds);
                    // 시간표 밖에 놓으면 바뀌는 것 없이 상자가 목록의 그 줄 자리로 돌아간다.
                    DragReturn.start(parts[0], back, dropOn.boxSize(t));
                    return;
                }
                // 놓을 수 없는 날이면 되돌리기 없는 까닭 글이다(07 placeAt은 글만 돌려준다, docs/porting/drag.md C2f).
                // 놓기가 최신 값을 읽으므로 놓은 뒤에 본다(D-137). 그 일이 놓이지 않았으면(S344) 블록이 없다.
                TaskSave made = place.place(t, spot.day(), spot.minute());
                String text = made == null ? null : made.text();
                ended(t, made == null ? null : made.drop(), seconds);
                Task live = data.getBook().find(t.getId());
                Runnable u = dropOn.blocked(live != null ? live : t, spot.day()) == null ? () -> dropOn.note.say(undo.get()) : null;
                dropOn.dropped(text, u, live != null && live.timed() && !live.isDone() ? live : null, p);
                // 놓을 수 없는 날에 놓아도 상자가 줄 자리로 돌아간다(까닭 글은 dropped가 띄운다). 물음에서 취소해 글이 없으면 돌아가는
                // 상자도 없다(열린 선택 O7, 05, 06이 정하지 않음, 페르소나 투표 전 잠정, README.md 일정관리 절).
                // 최신 값을 읽어 목록이 다시 그려졌으면 새 줄 자리다(E-DRAG-6). 지워졌으면 줄이 없다(E-DRAG-10).
                JComponent to = text == null || u != null || live == null ? null : parts[0].getParent() == TaskRows.this ? parts[0] : rowOf(live);
                if (to != null) {
                    DragReturn.start(to, SwingUtilities.convertPoint(dropOn, p, to), dropOn.boxSize(t));
                }
            }
        };
        for (JComponent c : parts) {
            c.setCursor(DragCursors.OPEN);
            c.addMouseListener(drag);
            c.addMouseMotionListener(drag);
        }
    }

    /** 끌기가 끝난 것을 사용 기록에 남긴다(docs/data/events-d.md). outcome을 모르면 남기지 않는다. */
    private void ended(Task t, PlaceEvents.Outcome outcome, long seconds) {
        if (outcome != null) {
            data.usage().record(() -> PlaceEvents.ended(data, t, outcome, seconds));
        }
    }

    /** 마우스 자리를 시간표 좌표로. 시간표의 보이는 칸 밖이면 null. */
    private Point onTable(MouseEvent e) {
        Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), dropOn);
        return dropOn.getVisibleRect().contains(p) ? p : null;
    }

    /** 일정관리 목록의 마감이 지난 줄의 툴팁(D-99). 메모가 있으면 그 아래에 memoTip과 같은 꼴로 잇는다(docs/porting/schedule.md S5a). */
    static String lockedTip(Task t) {
        String why = "마감이 지난 일은 옮길 수 없어요";
        String memo = memoTip(t);
        return memo == null ? why : memo.replace("<div style='width:280px'>", "<div style='width:280px'>" + why + "<br>");
    }

    /** 메모가 있으면 마우스를 올렸을 때 200자까지 보인다(D-33). 글자 수는 코드 포인트로 센다(06 읽는 법). 공백뿐이면 null(docs/porting/task-rows.md S3aa). */
    static String memoTip(Task t) {
        if (t.getMemo().isBlank()) {
            return null;
        }
        String memo = t.getMemo();
        // 프로토타입과 일부러 다름: 프로토타입은 UTF-16 단위로 잘라 200번째 자리의 이모지를 반쪽으로 남겼다(porting/README.md 4절).
        String m = memo.codePointCount(0, memo.length()) > 200 ? memo.substring(0, memo.offsetByCodePoints(0, 200)) + "…" : memo;
        return "<html><div style='width:280px'>" + Ui.esc(m).replace("\n", "<br>") + "</div></html>";
    }

    /** 부품을 가로로 놓고 줄 높이의 가운데에 맞춘다. 둘째부터는 앞과 4 띄운다. 칸은 불투명이고 앱의 Theme.clear가 투명하게 한다. */
    static JPanel middle(JComponent... parts) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints k = new GridBagConstraints();
        for (int i = 0; i < parts.length; i++) {
            k.gridx = i;
            k.insets = new Insets(0, i == 0 ? 0 : 4, 0, 0);
            p.add(parts[i], k);
        }
        return p;
    }

    /** 목록 폭을 보이는 칸에 맞춰서 긴 제목이 버튼을 밀어내지 않게 한다. 제목은 남는 폭에서 줄어든다(D-94). */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return 64;
    }
}
