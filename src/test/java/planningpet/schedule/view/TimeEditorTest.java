package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.HeadlessException;
import java.awt.Insets;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.FocusEvent;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Card;
import planningpet.common.view.Input;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.model.Typed;

/**
 * 시각 고치기 창. 번호는 docs/porting/schedule.md S5e, S5f 2절과 typed.md C1f 2절. 오늘은 11-18(수)이고 창은 띄우지 않는다.
 * 칸 아래 글의 폭이 글꼴에 달려 앞 검사가 남긴 Theme에 기대지 않게 앱처럼 Theme을 건다.
 */
@ExtendWith(ThemeOn.class)
class TimeEditorTest {
    private static final LocalDateTime NOW = LocalDateTime.parse("2026-11-18T15:23");

    /** 11-16부터 11-22까지의 기간 할 일 "보고서". at이 null이면 시각이 없다. */
    private static Task report(LocalDate placedOn, String at) {
        return (at == null ? task("보고서", placedOn) : task("보고서", placedOn).at(at)).period(d(16), d(22)).task();
    }

    /** 저장 함수와 빼기 함수가 받은 값, "닫음"을 차례로 적는다. */
    private final List<Object> calls = new ArrayList<>();
    /** 저장 함수와 빼기 함수가 돌려줄 값. */
    private boolean answer = true;

    private TimeEditor open(Task t, LocalDate day, LocalDateTime now) {
        TimeEditor e = new TimeEditor(t, day, now, (x, v) -> calls.add(v) && answer, (x, s) -> calls.add(s) && answer);
        e.close = () -> calls.add("닫음");
        return e;
    }

    private TimeEditor open(Task t, LocalDate day) {
        return open(t, day, NOW);
    }

    private static BorderLayout layout(Container c) {
        return (BorderLayout) c.getLayout();
    }

    /** 시작 칸의 글, 걸리는 시간, 실제 시각 글. */
    private static List<Object> values(TimeEditor e) {
        return List.of(e.start.getValue(), e.minutes.getValue(), e.realTime.getText());
    }

    private static JFormattedTextField field(JSpinner s) {
        return ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
    }

    /** 칸 글을 바꾸고 칸을 벗어날 때처럼 확정한다. 받지 않으면 false다. */
    private static boolean type(JSpinner s, String text) {
        field(s).setText(text);
        try {
            field(s).commitEdit();
            return true;
        } catch (ParseException x) {
            return false;
        }
    }

    /** 칸 글을 바꾸고 초점을 칸에서 "시각 빼기"로 옮긴다. 칸은 글을 확정하고, 받지 않으면 이전 값으로 되돌린다. */
    private static void leave(TimeEditor e, JSpinner s, String text) {
        try (Input.Focus focus = Input.focus()) {
            field(s).setText(text);
            focus.own(field(s));
            field(s).dispatchEvent(new FocusEvent(field(s), FocusEvent.FOCUS_LOST, false, e.clear));
        }
    }

    /** 칸 아래 글의 줄. 접지 않았으면 한 줄이다. */
    private static List<String> lines(JLabel l) {
        return List.of(l.getText().replaceAll("</?(html|font)[^>]*>", "").split("<br>"));
    }

    /** 칸 아래 글 위에 붙은 칸 묶음의 폭. */
    private static int group(TypedField t) {
        return t.notice.getParent().getComponent(0).getPreferredSize().width;
    }

    @Test
    void eTed1FirstValues() {
        Task run = task("운동", d(20)).at("10:00").minutes(45).task();
        assertEquals(List.of("10:00", 45, ""), values(open(run, d(20))));
        // 시각 없는 일은 defaultStart(창을 연 날, 지금): 오늘 15:23은 15:25, 다음 날 01:12는 앱 날 11-18의 01:15(다음 날)이다.
        Task laundry = task("빨래", d(18)).task();
        assertEquals(List.of("15:25", 30, ""), values(open(laundry, d(18))));
        TimeEditor dawn = open(laundry, d(18), LocalDateTime.parse("2026-11-19T01:12"));
        assertEquals(List.of("01:15(다음 날)", 30, "(목 01:15)"), values(dawn));
        // D-67: 11-17에 정해 두고 못 끝낸 계획은 시각 없는 할 일처럼 연다.
        assertEquals(List.of("15:25", 30, ""), values(open(report(d(17), "10:00"), d(18))));
    }

    @Test
    void eTed2RealTime() {
        TimeEditor e = open(task("독서", d(20)).at("01:30").nextDay().task(), d(20));
        assertEquals("(토 01:30)", e.realTime.getText());
        e.start.setValue("00:30(다음 날)");
        assertEquals("(토 00:30)", e.realTime.getText());
        e.start.setValue("23:55");
        assertEquals("", e.realTime.getText());
        // 시각 없는 기간 할 일은 창을 연 날로 옮겨지므로 그 날의 다음 날이다.
        TimeEditor p = open(report(d(16), null), d(18));
        p.start.setValue("01:00(다음 날)");
        assertEquals("(목 01:00)", p.realTime.getText());
    }

    @Test
    void eTed3ClearShown() {
        assertTrue(open(task("운동", d(18)).at("10:00").task(), d(18)).clear.isVisible());
        assertTrue(open(report(d(18), "10:00"), d(18)).clear.isVisible());
        assertFalse(open(task("빨래", d(18)).task(), d(18)).clear.isVisible());
        assertFalse(open(report(d(17), "10:00"), d(18)).clear.isVisible());
    }

    @Test
    void tEdit6FixedHasNoClear() {
        assertFalse(open(task("수업", d(18)).kind(Kind.FIXED).at("13:00").minutes(75).task(), d(18)).clear.isVisible());
    }

    @Test
    void eTed4Content() {
        TimeEditor e = open(task("<b>시험</b> & 발표", d(18)).at("10:00").task(), d(18));
        assertEquals(new Insets(12, 14, 12, 14), e.panel.getInsets());
        Container fields = (Container) layout(e.panel).getLayoutComponent(BorderLayout.NORTH);
        JLabel title = (JLabel) layout(fields).getLayoutComponent(BorderLayout.NORTH);
        assertEquals("<html><b>&lt;b&gt;시험&lt;/b&gt; &amp; 발표</b></html>", title.getText());
        assertSame(e.error, layout(e.panel).getLayoutComponent(BorderLayout.CENTER));
        assertEquals(List.of(" ", Theme.SUNDAY, 12), List.of(e.error.getText(), e.error.getForeground(), e.error.getFont().getSize()));
        Container buttons = (Container) layout(e.panel).getLayoutComponent(BorderLayout.SOUTH);
        assertSame(e.clear.getParent(), layout(buttons).getLayoutComponent(BorderLayout.WEST));
        assertSame(e.save.getParent(), layout(buttons).getLayoutComponent(BorderLayout.EAST));
        assertEquals(List.of(e.cancel, e.save), List.of(e.save.getParent().getComponents()));
        assertEquals(List.of("시각 빼기", "취소", "저장"), List.of(e.clear.getText(), e.cancel.getText(), e.save.getText()));
    }

    @Test
    void eTed5EndCheck() {
        TimeEditor e = open(task("독서", d(18)).at("03:00").nextDay().minutes(60).task(), d(18));
        assertNull(e.check());
        e.minutes.setValue(65);
        assertEquals("다음 날 04:00까지 끝나야 해요", e.check());
        e.start.setValue("23:30");
        assertNull(e.check());
    }

    @Test
    void eTed6SaveAndCancel() {
        TimeEditor e = open(task("독서", d(18)).at("03:30").nextDay().minutes(60).task(), d(18));
        e.save.doClick();
        assertEquals(List.of(TaskDraft.END_PROBLEM, List.of()), List.of(e.error.getText(), calls));
        e.start.setValue("03:00(다음 날)");
        answer = false;
        e.save.doClick();
        assertEquals(List.of(e.draft()), calls);
        answer = true;
        e.save.doClick();
        assertEquals(List.of(e.draft(), e.draft(), "닫음"), calls);
        calls.clear();
        e.cancel.doClick();
        assertEquals(List.of("닫음"), calls);
    }

    @Test
    void eTed7SavedDateAndDue() {
        TaskDraft run = open(task("운동", d(20)).at("10:00").task(), d(20)).draft();
        assertEquals(List.of(d(20), LocalTime.of(10, 0), false, true), List.of(run.date(), run.startTime(), run.nextDay(), run.timeOnly()));
        // 기간 할 일은 창을 연 날로 옮기고 마감 칸은 비운다. 지난 날 줄에서 연 창은 오늘 11-18로 연다.
        TimeEditor p = open(report(d(16), null), d(19));
        p.start.setValue("01:30(다음 날)");
        TaskDraft v = p.draft();
        assertEquals(List.of(d(19), LocalTime.of(1, 30), true, 30), List.of(v.date(), v.startTime(), v.nextDay(), v.durationMinutes()));
        assertNull(v.dueDate());
        assertEquals(d(18), open(report(d(16), null), d(18)).draft().date());
    }

    @Test
    void eTed8ClearAndScope() {
        TimeEditor once = open(task("운동", d(18)).at("07:00").task(), d(18));
        once.askClear = t -> { throw new AssertionError("묻지 않는다"); };
        once.clear.doClick();
        assertEquals(List.of(EditScope.ONLY_THIS, "닫음"), calls);
        Task copy = task("운동", d(18)).at("07:00").series("s1", Repeat.DAILY).task();
        for (EditScope scope : EditScope.values()) {
            calls.clear();
            TimeEditor e = open(copy, d(18));
            e.askClear = t -> scope;
            e.clear.doClick();
            assertEquals(List.of(scope, "닫음"), calls);
        }
        // 취소나 창 닫기(null)는 빼기 함수를 부르지 않고, 함수가 거짓이면 창이 남는다.
        calls.clear();
        TimeEditor e = open(copy, d(18));
        e.askClear = t -> null;
        e.clear.doClick();
        answer = false;
        e.askClear = t -> EditScope.ONLY_THIS;
        e.clear.doClick();
        assertEquals(List.of(EditScope.ONLY_THIS), calls);
    }

    @Test
    void eTed13OffStepStoredValues() {
        TimeEditor e = open(task("운동", d(20)).at("09:03").minutes(27).task(), d(20));
        assertEquals(List.of("09:03", 27, "09:05", "09:00"), List.of(e.start.getValue(), e.minutes.getValue(),
                e.start.getNextValue(), e.start.getPreviousValue()));
        e.save.doClick();
        assertEquals(List.of("5분 단위로 정해 주세요 / 10분부터 720분까지, 5분 단위예요", List.of()), List.of(e.error.getText(), calls));
        e.start.setValue("09:05");
        e.minutes.setValue(30);
        e.save.doClick();
        assertEquals(List.of(e.draft(), "닫음"), calls);
        TimeEditor wide = open(task("일", d(20)).at("10:00").minutes(725).task(), d(20));
        assertEquals(List.of(725, "10분부터 720분까지, 5분 단위예요"), List.of(wide.minutes.getValue(), wide.check()));
    }

    @Test
    void eTed14RecheckAfterChange() {
        TimeEditor e = open(task("독서", d(18)).at("03:30").nextDay().minutes(30).task(), d(18));
        e.minutes.setValue(60);
        assertEquals(" ", e.error.getText());
        e.save.doClick();
        assertEquals(TaskDraft.END_PROBLEM, e.error.getText());
        e.minutes.setValue(30);
        assertEquals(" ", e.error.getText());
        e.start.setValue("03:35(다음 날)");
        assertEquals(TaskDraft.END_PROBLEM, e.error.getText());
        assertEquals(List.of(), calls);
    }

    @Test
    void eTed15NoticesUnderGroups() {
        TimeEditor e = open(task("운동", d(18)).at("10:00").task(), d(18));
        Container fields = (Container) layout(e.panel).getLayoutComponent(BorderLayout.NORTH);
        Container row = (Container) layout(fields).getLayoutComponent(BorderLayout.CENTER);
        assertSame(e.typedStart.notice.getParent(), layout(row).getLayoutComponent(BorderLayout.WEST));
        assertSame(e.typedMinutes.notice.getParent(), layout(row).getLayoutComponent(BorderLayout.CENTER));
        assertSame(e.start.getParent(), layout(e.typedStart.notice.getParent()).getLayoutComponent(BorderLayout.NORTH));
        assertSame(e.minutes.getParent(), layout(e.typedMinutes.notice.getParent()).getLayoutComponent(BorderLayout.NORTH));
        for (TypedField t : List.of(e.typedStart, e.typedMinutes)) {
            assertSame(t.notice, layout(t.notice.getParent()).getLayoutComponent(BorderLayout.CENTER));
            assertEquals(List.of(2, false), List.of(layout(t.notice.getParent()).getVgap(), t.notice.isVisible()));
        }
        assertTrue(type(e.minutes, "27"));
        assertEquals(List.of(25, "5분 단위로 맞췄어요(25분)", Theme.INK_DIM, false), List.of(e.minutes.getValue(),
                e.typedMinutes.notice.getText(), e.typedMinutes.notice.getForeground(), e.typedStart.notice.isVisible()));
    }

    @Test
    void eTed16LongNoticeWraps() {
        TimeEditor e = open(task("운동", d(18)).at("10:00").task(), d(18));
        e.relayout = () -> calls.add("다시 맞춤");
        Snap.layOut(e.panel, e.panel.getPreferredSize().width, e.panel.getPreferredSize().height);
        int buttons = e.save.getParent().getParent().getY();
        assertTrue(type(e.minutes, "730"));
        assertTrue(type(e.start, "04:10(다음 날)"));
        assertEquals(List.of("03:55(다음 날)", "(목 03:55)"), List.of(e.start.getValue(), e.realTime.getText()));
        for (TypedField t : List.of(e.typedMinutes, e.typedStart)) {
            List<String> lines = lines(t.notice);
            assertEquals(t == e.typedStart ? "하루는 새벽 4시에 끝나서 03:55(다음 날)로 맞췄어요" : "최대 720분(12시간)까지 넣을 수 있어요",
                    String.join(" ", lines));
            assertEquals(2, lines.size());
            for (String line : lines) {
                assertTrue(t.notice.getFontMetrics(t.notice.getFont()).stringWidth(line) <= group(t));
                assertEquals(line.chars().filter(c -> c == '(').count(), line.chars().filter(c -> c == ')').count());
            }
        }
        Snap.layOut(e.panel, e.panel.getPreferredSize().width, e.panel.getPreferredSize().height);
        assertTrue(e.save.getParent().getParent().getY() > buttons);
        assertTrue(calls.contains("다시 맞춤"));
    }

    @Test
    void tType15RedNoticeOneLine() {
        TimeEditor e = open(task("운동", d(18)).at("10:00").task(), d(18));
        int wide = e.panel.getPreferredSize().width;
        leave(e, e.start, "25:00");
        leave(e, e.minutes, "30abc");
        assertEquals(List.of(Typed.START_BAD, Typed.MINUTES_BAD), List.of(e.typedStart.notice.getText(), e.typedMinutes.notice.getText()));
        for (TypedField t : List.of(e.typedStart, e.typedMinutes)) {
            assertEquals(Theme.SUNDAY, t.notice.getForeground());
            assertTrue(t.notice.getPreferredSize().width <= group(t));
        }
        assertEquals(List.of("10:00", 30, wide), List.of(e.start.getValue(), e.minutes.getValue(), e.panel.getPreferredSize().width));
    }

    @Test
    void tType13TypedSaveBlocks() {
        Task run = task("운동", d(18)).at("10:00").task();
        TimeEditor e = open(run, d(18));
        field(e.minutes).setText("30abc");
        e.save.doClick();
        assertEquals(List.of(Typed.MINUTES_BAD, Theme.SUNDAY, List.of()), List.of(e.typedMinutes.notice.getText(),
                e.typedMinutes.notice.getForeground(), calls));
        TimeEditor s = open(run, d(18));
        field(s.start).setText("abc");
        s.save.doClick();
        assertEquals(List.of(Typed.START_BAD, List.of()), List.of(String.join(" ", lines(s.typedStart.notice)), calls));
        // 빈 칸은 받을 수 없는 글이 아니라 막지 않고 이전 값으로 저장한다.
        TimeEditor b = open(run, d(18));
        field(b.start).setText("");
        field(b.minutes).setText(" ");
        b.save.doClick();
        assertEquals(List.of(LocalTime.of(10, 0), 30, "닫음"), List.of(((TaskDraft) calls.get(0)).startTime(),
                ((TaskDraft) calls.get(0)).durationMinutes(), calls.get(1)));
    }

    @Test
    void tType14SaveAfterRedNotice() {
        TimeEditor e = open(task("운동", d(18)).at("10:00").task(), d(18));
        leave(e, e.minutes, "30abc");
        assertEquals(List.of(Typed.MINUTES_BAD, "30"), List.of(e.typedMinutes.notice.getText(), field(e.minutes).getText()));
        e.save.doClick();
        assertEquals(List.of(30, "닫음"), List.of(((TaskDraft) calls.get(0)).durationMinutes(), calls.get(1)));
    }

    @Test
    void tEdit48NightFourMovesDate() {
        Task copy = task("운동", d(17)).at("21:00").series("s1", Repeat.DAILY).task();
        TimeEditor e = open(copy, d(17), LocalDateTime.parse("2026-11-18T22:00"));
        assertTrue(type(e.start, "밤 4시"));
        assertEquals(List.of("04:00", "18일(수) 04:00으로 읽었어요"), List.of(e.start.getValue(), String.join(" ", lines(e.typedStart.notice))));
        e.save.doClick();
        TaskDraft v = (TaskDraft) calls.get(0);
        assertEquals(List.of(d(18), LocalTime.of(4, 0), false, "닫음"), List.of(v.date(), v.startTime(), v.nextDay(), calls.get(1)));
    }

    @Test
    void eTed17NightFourKeepsDue() {
        TimeEditor last = open(report(d(22), "10:00"), d(22));
        assertTrue(type(last.start, "밤 4시"));
        assertEquals(List.of("03:55(다음 날)", "마감(22일) 안에 두려고 03:55로 맞췄어요"), List.of(last.start.getValue(),
                String.join(" ", lines(last.typedStart.notice))));
        assertEquals(List.of(d(22), LocalTime.of(3, 55), true), List.of(last.draft().date(), last.draft().startTime(), last.draft().nextDay()));
        // 다음 날이 마감 날이면 옮긴다(E-TYPE-8).
        TimeEditor before = open(report(d(21), "10:00"), d(21));
        assertTrue(type(before.start, "밤 4시"));
        assertEquals(List.of(d(22), LocalTime.of(4, 0)), List.of(before.draft().date(), before.draft().startTime()));
    }

    @Test
    void eTed18ShortTextKeepsRedOneLine() {
        TimeEditor e = open(task("운동", d(18)).at("10:00").task(), d(18));
        for (String typed : List.of("x", "점심")) {
            assertFalse(type(e.start, typed));
            assertEquals(Typed.START_BAD, e.typedStart.notice.getText());
        }
        field(e.start).setText("a");
        e.save.doClick();
        assertEquals(List.of(Typed.START_BAD, List.of()), List.of(e.typedStart.notice.getText(), calls));
    }

    /** 앱 창 내용 root 안 (x, y)에 크기 w x 26인 단추를 놓는다. */
    private static JButton anchor(Container root, int x, int y, int w) {
        JButton b = new JButton();
        b.setBounds(x, y, w, 26);
        root.add(b);
        return b;
    }

    @Test
    void tEdit45Spot() {
        JPanel root = new JPanel(null);
        root.setSize(1000, 680);
        Dimension size = new Dimension(300, 120);
        Point screen = new Point(100, 40);
        JButton clock = anchor(root, 900, 300, 26);
        JButton pill = anchor(root, 400, 200, 90);
        assertEquals(new Point(800, 368), TimeEditor.spot(clock, size, root, screen));
        assertEquals(new Point(500, 268), TimeEditor.spot(pill, size, root, screen));
        root.setSize(250, 680);
        assertEquals(new Point(100, 368), TimeEditor.spot(clock, size, root, screen));
    }

    @Test
    void eTed9SpotEdge() {
        JPanel root = new JPanel(null);
        root.setSize(1000, 680);
        JPanel inner = new JPanel(null);
        inner.setBounds(20, 10, 900, 100);
        root.add(inner);
        Dimension size = new Dimension(300, 120);
        assertEquals(new Point(800, 78), TimeEditor.spot(anchor(inner, 680, 0, 26), size, root, new Point(100, 40)));
        assertEquals(new Point(800, 78), TimeEditor.spot(anchor(inner, 681, 0, 26), size, root, new Point(100, 40)));
        assertEquals(new Point(799, 78), TimeEditor.spot(anchor(inner, 679, 0, 26), size, root, new Point(100, 40)));
    }

    /** 창 내용, 기본 단추 저장, Esc 닫기. 창은 창 없이 만들 수 없다(E-TED-10). */
    @Test
    void eTed10Window() {
        TimeEditor e = open(task("빨래", d(18)).task(), d(18));
        JRootPane root = new JRootPane();
        e.into(root);
        root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
        assertEquals(List.of(e.panel, e.save, List.of("닫음")), List.of(root.getContentPane(), root.getDefaultButton(), calls));
        assertThrows(HeadlessException.class, () -> e.dialog(new JPanel(), new JButton()));
    }

    /** 끝낸 일과 창을 연 날이 오늘 전인 기간 할 일만 열지 않는다(E-TED-11, 프로토타입 editTime). */
    @Test
    void eTed11NotOpening() {
        Task done = task("토익", d(18)).done(d(18)).task();
        Task past = task("빨래", d(17)).task();
        assertEquals(List.of(false, false, true, true, true), List.of(TimeEditor.opens(done, d(18), d(18)),
                TimeEditor.opens(report(d(16), null), d(17), d(18)), TimeEditor.opens(report(d(16), null), d(18), d(18)),
                TimeEditor.opens(past, d(17), d(18)), TimeEditor.opens(report(d(16), null), d(19), d(18))));
    }

    // 아래는 앱처럼 TaskController로 연 창(of)이다. 겹침 물음은 글을 적고 넣기로, 범위 물음은 "범위"를 적고 scope로 답한다.
    private final MemoryStore store = new MemoryStore();
    private final List<String> failed = new ArrayList<>();
    private AppData data;
    private TaskController tasks;
    private LocalDateTime now;
    private EditScope scope = EditScope.ONLY_THIS;

    /** at에 일정 have가 있는 앱. */
    private void app(String at, Task... have) {
        now = LocalDateTime.parse(at);
        data = Apps.data(at, have);
        tasks = new TaskController(data, new AppController(data, store, failed::add));
    }

    /** title인 date 일정을 목록의 날 day로 연 창. */
    private TimeEditor wired(String title, LocalDate date, LocalDate day) {
        Task t = data.getBook().getTasks().stream().filter(x -> x.getTitle().equals(title) && x.getDate().equals(date)).findFirst()
                .orElseThrow();
        TimeEditor e = TimeEditor.of(t, day, now, tasks);
        e.askOverlap = o -> calls.add(o.question());
        e.askScope = x -> calls.add("범위") ? scope : null;
        e.askClear = x -> scope;
        e.close = () -> calls.add("닫음");
        return e;
    }

    /** 시작 from분, 걸리는 시간 minutes로 저장한다. */
    private static void save(TimeEditor e, int from, int minutes) {
        e.start.setValue(Times.value(from));
        e.minutes.setValue(minutes);
        e.save.doClick();
    }

    /** 일정마다 "제목 일 시각 분". 시각이 없으면 "-"다. */
    private List<String> times() {
        return data.getBook().getTasks().stream().map(t -> t.getTitle() + " " + t.getDate().getDayOfMonth() + " "
                + (t.timed() ? t.getStartTime() : "-") + " " + t.getDurationMinutes()).toList();
    }

    @Test
    void tEdit4SetTime() {
        app("2026-11-18T15:23", task("빨래", d(18)).task());
        save(wired("빨래", d(18), d(18)), 840, 60);
        assertEquals(List.of(List.of("빨래 18 14:00 60"), 1, List.of("닫음")),
                List.of(times(), data.getBook().dayPlan(d(18)).timed().size(), calls));
    }

    @Test
    void tEdit5ClearJoinsUntimed() {
        app("2026-11-18T09:00", task("가", d(18)).seq(1).task(), task("다", d(18)).seq(5).task(), task("나", d(18)).seq(3).at("10:00").task());
        wired("나", d(18), d(18)).clear.doClick();
        assertEquals(List.of("가", "나", "다"), data.getBook().dayPlan(d(18)).untimed().stream().map(Task::getTitle).toList());
    }

    @Test
    void tEdit9PeriodMovesToOpenedDay() {
        app("2026-11-16T10:00", report(d(16), null));
        save(wired("보고서", d(16), d(18)), 840, 30);
        Task p = data.getBook().getTasks().get(0);
        assertEquals(List.of(d(18), LocalTime.of(14, 0), d(22), 1, 0), List.of(p.getDate(), p.getStartTime(), p.getDueDate(),
                data.getBook().dayPlan(d(18)).timed().size(), data.getBook().dayPlan(d(19)).timed().size()));
    }

    /** "운동" 11-16~11-22 07:00, 매일. */
    private void daily(String at) {
        Task[] copies = new Task[7];
        for (int n = 16; n <= 22; n++) {
            copies[n - 16] = task("운동", d(n)).seq(n).at("07:00").series("s1", Repeat.DAILY).task();
        }
        app(at, copies);
    }

    @Test
    void tEdit12ClearCopies() {
        daily("2026-11-16T06:00");
        wired("운동", d(18), d(18)).clear.doClick();
        scope = EditScope.THIS_AND_AFTER;
        wired("운동", d(19), d(19)).clear.doClick();
        assertEquals(List.of("운동 16 07:00 30", "운동 17 07:00 30", "운동 18 - 30", "운동 19 - 30", "운동 20 - 30", "운동 21 - 30",
                "운동 22 - 30"), times());
    }

    @Test
    void tEdit13ClearPeriod() {
        app("2026-11-18T10:00", report(d(20), "14:00"));
        wired("보고서", d(20), d(20)).clear.doClick();
        Task p = data.getBook().getTasks().get(0);
        assertEquals(List.of(d(18), false, d(16), d(22)), List.of(p.getDate(), p.timed(), p.getStartDay(), p.getDueDate()));
    }

    @Test
    void tEdit22PastRowSavesToday() {
        app("2026-11-18T10:00", task("지원서", d(12)).period(d(12), d(20)).task());
        save(wired("지원서", d(12), d(18)), 840, 30);
        assertEquals(List.of(List.of("지원서 18 14:00 30"), d(20)), List.of(times(), data.getBook().getTasks().get(0).getDueDate()));
    }

    /** 시각 없는 일을 그대로 저장해도 시각이 들어가고, 창을 연 뒤 바뀐 날짜와 걸리는 시간은 남는다(D-131). */
    @Test
    void savesOnlyTouchedFields() {
        app("2026-11-17T10:00", task("빨래", d(18)).task());
        TimeEditor e = wired("빨래", d(18), d(18));
        data.getBook().update(data.getBook().getTasks().get(0), task("빨래", d(20)).minutes(60).draft(), EditScope.ONLY_THIS);
        e.save.doClick(0);
        assertEquals(List.of("빨래 20 09:00 60"), times());
    }

    /** 합친 자리의 겹침에서 취소하면 실제 시각 글이 합친 날을 보인다. 이어서 넣으면 그날에 들어간다(S304). */
    @Test
    void cancelShowsMergedDay() {
        app("2026-11-17T10:00", task("빨래", d(18)).task(), task("스터디", d(20)).at(LocalTime.of(1, 0)).nextDay().task());
        TimeEditor e = wired("빨래", d(18), d(18));
        e.start.setValue(Times.value(1500));
        assertEquals("(목 01:00)", e.realTime.getText());
        data.getBook().update(data.getBook().getTasks().get(0), task("빨래", d(20)).draft(), EditScope.ONLY_THIS);
        e.askOverlap = o -> false;
        e.save.doClick(0);
        assertEquals(List.of("(토 01:00)", "01:00(다음 날)"), List.of(e.realTime.getText(), e.start.getValue()));
        e.askOverlap = o -> true;
        e.save.doClick(0);
        assertEquals("빨래 20 01:00 30", times().get(0));
    }

    /** 취소하면 시각 칸 위에 물은 날이 한 줄로 남고, 다시 물을 때도 날짜가 붙는다. 다른 앱이 처음 날로 되돌려 다시 물으면 그날이다(S356, S357). */
    @Test
    void T_TWO_41_cancelShowsAskedDay() {
        app("2026-11-17T10:00", task("빨래", d(18)).minutes(60).task(), task("스터디", d(19)).at("16:00").minutes(60).task(),
                task("운동", d(19)).at("17:00").minutes(60).task(), task("회의", d(18)).at("17:00").minutes(60).task());
        TimeEditor e = wired("빨래", d(18), d(18));
        e.relayout = () -> calls.add("다시 맞춤");
        e.askOverlap = o -> !calls.add(o.question());
        e.start.setValue(Times.value(960));
        e.minutes.setValue(60);
        Dimension before = e.panel.getPreferredSize();
        data.getBook().update(data.getBook().getTasks().get(0), task("빨래", d(19)).minutes(60).draft(), EditScope.ONLY_THIS);
        e.askOverlap = o -> true;
        store.failing = true;
        save(e, 960, 60);
        store.failing = false;
        e.askOverlap = o -> !calls.add(o.question());
        assertFalse(e.askedDay.isVisible());
        save(e, 960, 60);
        assertEquals(List.of(true, "11/19(목)"), List.of(e.askedDay.isVisible(), e.askedDay.getText()));
        Dimension after = e.panel.getPreferredSize();
        assertEquals(List.of(before.width, before.height + e.askedDay.getPreferredSize().height), List.of(after.width, after.height));
        Snap.layOut(e.panel, after.width, after.height);
        assertTrue(y(e.askedDay) + e.askedDay.getHeight() <= y(e.start) && e.askedDay.getWidth() >= e.askedDay.getPreferredSize().width);
        save(e, 1020, 60);
        data.getBook().update(data.getBook().getTasks().get(0), task("빨래", d(18)).minutes(60).draft(), EditScope.ONLY_THIS);
        e.save.doClick(0);
        assertEquals(List.of("11/19(목) 16:00~17:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?", "11/19(목) 17:00~18:00 '운동'과 60분 겹쳐요. 그래도 넣을까요?",
                "17:00~18:00 '회의'와 60분 겹쳐요. 그래도 넣을까요?"), calls.stream().filter(c -> !c.equals("다시 맞춤")).toList());
        assertEquals(List.of("11/18(수)", "다시 맞춤"), List.of(e.askedDay.getText(), calls.get(calls.size() - 1)));
    }

    /** 취소한 창에서 "밤 4시"로 옮긴 날을 다시 취소하고 넣어도 물은 날의 다음 날 그대로다. */
    @Test
    void askedDayThenNextNight() {
        app("2026-11-17T10:00", task("빨래", d(18)).task(), task("스터디", d(19)).at("16:00").task(), task("새벽", d(20)).at("04:00").task());
        TimeEditor e = wired("빨래", d(18), d(18));
        e.askOverlap = o -> false;
        data.getBook().update(data.getBook().getTasks().get(0), task("빨래", d(19)).draft(), EditScope.ONLY_THIS);
        save(e, 960, 30);
        assertTrue(type(e.start, "밤 4시"));
        e.save.doClick(0);
        assertEquals("11/20(금)", e.askedDay.getText());
        e.askOverlap = o -> true;
        e.save.doClick(0);
        assertEquals("빨래 20 04:00 30", times().get(0));
    }

    /** 걸리는 시간만 줄인 창은 다른 앱이 옮긴 기간 할 일의 놓인 날로 묻지 않고(S355, S382), 늘렸으면 묻는다(S381). */
    @Test
    void minutesOnlyKeepsQuietForPeriod() {
        app("2026-11-17T10:00", report(d(17), "16:00"), task("스터디", d(18)).at("16:00").task());
        TimeEditor e = wired("보고서", d(17), d(17));
        data.getBook().placeAt(data.getBook().getTasks().get(0), d(18), 960, EditScope.ONLY_THIS);
        e.askOverlap = o -> !calls.add(o.question());
        e.minutes.setValue(45);
        e.save.doClick(0);
        assertEquals(List.of("11/18(수) 16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), calls);
        calls.clear();
        e.minutes.setValue(15);
        e.save.doClick(0);
        assertEquals(List.of(List.of("닫음"), "보고서 18 16:00 15"), List.of(calls, times().get(0)));
    }

    private static int y(JComponent c) {
        return SwingUtilities.convertPoint(c.getParent(), c.getLocation(), SwingUtilities.getAncestorOfClass(Card.class, c)).y;
    }

    /** 겹침에서 취소해도 물은 날이 창의 날이면 날짜 줄이 없고, 저장에 실패해도 없다. 기간 할 일은 창을 연 날로 다시 묻는다. */
    @Test
    void noAskedDayForOwnDay() {
        app("2026-11-17T10:00", report(d(18), null), task("스터디", d(18)).at("16:00").minutes(60).task());
        TimeEditor e = wired("보고서", d(18), d(18));
        e.askOverlap = o -> !calls.add(o.question());
        data.getBook().update(data.getBook().getTasks().get(0), task("보고서", d(17)).period(d(17), d(21)).draft(), EditScope.ONLY_THIS);
        save(e, 960, 30);
        assertFalse(e.askedDay.isVisible());
        e.askOverlap = o -> calls.add(o.question());
        store.failing = true;
        e.save.doClick(0);
        assertFalse(e.askedDay.isVisible());
        store.failing = false;
        e.save.doClick(0);
        assertEquals("보고서 18 16:00 30", times().get(0));
        String q = "16:00~17:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?";
        assertEquals(List.of(q, q, q, "닫음"), calls);
    }

    @Test
    void tEdit43TimeEditorKeepsDoneCopy() {
        Task[] copies = new Task[5];
        for (int n = 16; n <= 20; n++) {
            Tasks.Spec copy = task("영어 단어", d(n)).id("영어 단어 " + n).seq(n).at("21:00").series("S", Repeat.DAILY);
            copies[n - 16] = (n == 18 ? copy.done(d(18)) : copy).task();
        }
        app("2026-11-18T10:00", copies);
        scope = EditScope.THIS_AND_AFTER;
        save(wired("영어 단어", d(17), d(17)), 1320, 30);
        List<String> moved = times();
        wired("영어 단어", d(17), d(17)).clear.doClick();
        assertEquals(List.of("영어 단어 16 21:00 30", "영어 단어 17 22:00 30", "영어 단어 18 21:00 30", "영어 단어 19 22:00 30",
                "영어 단어 20 22:00 30"), moved);
        assertEquals(List.of("영어 단어 16 21:00 30", "영어 단어 17 - 30", "영어 단어 18 21:00 30", "영어 단어 19 - 30",
                "영어 단어 20 - 30"), times());
    }

    /** 자기 자신과 재지 않고, 기간 할 일에 시각을 정할 때도 묻는다(T-OVL-4의 시각 고치기 창 몫). */
    @Test
    void tOvl4TimeEditorAsks() {
        app("2026-11-16T10:00", task("과제", d(17)).at("18:30").minutes(60).task(), report(d(16), null),
                task("알바", d(17)).kind(Kind.FIXED).at("18:00").minutes(240).task());
        save(wired("과제", d(17), d(17)), 1140, 60);
        save(wired("보고서", d(16), d(17)), 1260, 30);
        assertEquals(List.of("18:00~22:00 '알바'와 60분 겹쳐요. 그래도 넣을까요?", "닫음",
                "18:00~22:00 '알바'와 30분 겹쳐요. 그래도 넣을까요?", "닫음"), calls.subList(0, 4));
    }

    /** 저장과 시각 빼기가 저장에 실패하면 창이 남고 고친 값이 칸에 그대로다(E-TED-12, O1 잠정). */
    @Test
    void eTed12FailedSaveKeepsWindow() {
        app("2026-11-18T10:00", task("빨래", d(18)).task(), task("운동", d(18)).at("10:00").task());
        store.failing = true;
        TimeEditor e = wired("빨래", d(18), d(18));
        save(e, 840, 60);
        wired("운동", d(18), d(18)).clear.doClick();
        assertEquals(List.of("14:00", 60, List.of(), List.of("빨래 18 - 30", "운동 18 10:00 30")),
                List.of(e.start.getValue(), e.minutes.getValue(), calls, times()));
        assertEquals(List.of("일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요.", "일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요."), failed);
    }
}
