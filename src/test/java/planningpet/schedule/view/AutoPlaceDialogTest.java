package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.HeadlessException;
import java.awt.Rectangle;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.StreamHandler;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Card;
import planningpet.common.view.Input;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Placement.Gone;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDiff;

/** 자동 배치 결과 창. 번호는 docs/porting/auto-place-dialog.md 2절이다. 주는 11-16(월)부터이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class AutoPlaceDialogTest {
    private static final String TAIL = "까지, 할 일마다 그 날짜(기간 할 일은 기간) 안의 빈 시간에 놓았어요";
    private static final String NEXT_YES = "이번 주엔 자리가 없어요. 마감 11/29(일)까지 시간이 있으니 다음 주에서 자동 배치하면 놓을 수 있어요";
    private final MemoryStore store = new MemoryStore();
    /** 데이터 변경 "알림", 실패 창 글, 놓인 블록 보이기에 넘긴 일, "닫음"을 차례로 적는다. */
    private final List<Object> calls = new ArrayList<>();
    private AppData data;

    /** now에 일정 have로 연 앱의 결과 창(of, 11-16 주). */
    private AutoPlaceDialog app(String now, Task... have) {
        AppData data = Apps.data(now, have);
        data.onChange(() -> calls.add("알림"));
        AutoPlaceDialog a = AutoPlaceDialog.of(data, d(16), LocalDateTime.parse(now), false, new TaskController(data, new AppController(data, store, calls::add)),
                calls::add);
        a.close = () -> calls.add("닫음");
        return a;
    }

    /** 시계가 at인 앱의 결과 창(11-16 주). at을 바꾸면 시계가 바뀐다. */
    private AutoPlaceDialog moving(String[] at, Task... have) {
        data = new AppData(new Clock() {
            public ZoneId getZone() { return ZoneId.systemDefault(); }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return LocalDateTime.parse(at[0]).atZone(getZone()).toInstant(); }
        }, List.of(have), List.of());
        AutoPlaceDialog a = AutoPlaceDialog.of(data, d(16), data.now(), false, new TaskController(data, new AppController(data, store, calls::add)), calls::add);
        a.close = () -> calls.add("닫음");
        return a;
    }

    /** 06 T-AUTO-18: 지난 자리가 있으면 저장하지 않고 같은 창에 새 표를 보이고, 다시 적용하면 들어간다(S318). */
    @Test
    void tAuto18PastSlot() {
        Task a = task("A", d(18)).minutes(60).task();
        String[] at = {"2026-11-18T10:07"};
        AutoPlaceDialog w = moving(at, a, task("수업", d(18)).kind(Kind.FIXED).at("09:00").minutes(120).task());
        long[] t = clock(w);
        at[0] = "2026-11-18T13:37";
        w.apply.doClick();
        assertEquals(List.of(List.of(), 0, false, List.of(List.of("A", "11월 18일", "13:40 ~ 14:40", "60분")), "11월 18일 13:40부터 11월 22일" + TAIL),
                List.of(calls, store.saves, a.timed(), rows(w), w.head.getText()));
        after(w, t, 1500);
        w.apply.doClick();
        assertEquals(List.of(List.of(List.of(a), "닫음"), 1, "13:40"), List.of(calls, store.saves, a.getStartTime().toString()));
    }

    /** w의 새 표를 재는 시계(나노초). 새 표가 보이기 전에 바꿔 넣는다. */
    private static long[] clock(AutoPlaceDialog w) {
        long[] t = {0};
        w.nanos = () -> t[0];
        return t;
    }

    /** 시계가 millis 흐른 뒤 창의 타이머가 부르는 일을 한다. */
    private static void after(AutoPlaceDialog w, long[] t, int millis) {
        t[0] += millis * 1_000_000L;
        w.listen();
    }

    /** 13:57에 자소서 초안 120분과 통계 과제 60분의 창을 연다. 적용을 누르기 전에 자소서 초안이 60분으로 바뀐다. */
    private AutoPlaceDialog changed(long[][] t) {
        return changed(t, w -> { });
    }

    /** changed와 같되 적용을 누르기 앞서 before를 한다. */
    private AutoPlaceDialog changed(long[][] t, Consumer<AutoPlaceDialog> before) {
        calls.clear();
        Task essay = task("자소서 초안", d(18)).minutes(120).task();
        AutoPlaceDialog w = moving(new String[] {"2026-11-18T13:57"}, essay, task("통계 과제", d(18)).seq(2).minutes(60).task());
        t[0] = clock(w);
        minutes(essay, 60);
        before.accept(w);
        w.apply.doClick();
        return w;
    }

    private void minutes(Task t, int minutes) {
        data.getBook().update(t, task(t.getTitle(), t.getDate()).minutes(minutes).draft(), EditScope.ONLY_THIS);
    }

    /** 06 T-AUTO-28: 새 표가 보인 뒤 1초까지 적용이 흐리고 듣지 않으며 그 뒤에는 새 표대로 넣는다(S387, S391, S392, S394, S396). */
    @Test
    void tAuto28HoldsAfterNewTable() {
        long[][] t = {null};
        AutoPlaceDialog w = changed(t);
        assertEquals(List.of(true, 1000), List.of(w.hold.isRunning(), w.hold.getInitialDelay()));
        List<List<Object>> rows = rows(w);
        assertEquals(List.of("14:00 ~ 15:00", "15:00 ~ 16:00"), rows.stream().map(r -> r.get(2)).toList());
        List<Object> seen = new ArrayList<>();
        for (int wait : new int[] {0, 300, 300, 400}) {
            after(w, t[0], wait);
            seen.add(w.apply.isEnabled());
            w.apply.doClick();
        }
        assertEquals(List.of(List.of(false, false, false, false), List.of(), 0, rows), List.of(seen, calls, store.saves, rows(w)));
        after(w, t[0], 500);
        assertEquals(List.of(true, false), List.of(w.apply.isEnabled(), w.hold.isRunning()));
        w.apply.doClick();
        assertEquals(List.of(1, "닫음"), List.of(store.saves, calls.get(1)));
        AutoPlaceDialog closing = changed(t);
        after(closing, t[0], 300);
        closing.cancel.doClick();
        closing.hold.stop();
        assertEquals(List.of("닫음"), calls);
    }

    /** 06 T-AUTO-29: 또 새 표가 보이면 1초를 다시 센다. 처음 연 창의 적용은 바로 듣는다. */
    @Test
    void tAuto29CountsAgain() {
        long[][] t = {null};
        AutoPlaceDialog w = changed(t);
        after(w, t[0], 1500);
        minutes(data.getBook().getTasks().get(1), 30);
        w.apply.doClick();
        after(w, t[0], 900);
        assertFalse(w.apply.isEnabled());
        after(w, t[0], 200);
        assertEquals(List.of(true, 0, true), List.of(w.apply.isEnabled(), store.saves, moving(new String[] {"2026-11-18T13:57"}, task("빨래", d(18)).task()).apply.isEnabled()));
    }

    /**
     * E-APD-13: 적용에 초점이 있었으면 1초 뒤 적용에 초점을 청한다. 초점이 표에 있었거나 취소로 옮겼으면 청하지 않는다.
     * 창이 없으면 초점을 청해도 옮겨지지 않으므로 자바가 남기는 거절 기록으로 청했는지 본다.
     */
    @Test
    void eApd13FocusBack() {
        Logger log = Logger.getLogger("java.awt.focus.Component");
        List<String> asked = new ArrayList<>();
        Handler heard = new StreamHandler() {
            @Override
            public void publish(LogRecord r) {
                asked.add(r.getMessage());
            }
        };
        log.setLevel(Level.ALL);
        log.setUseParentHandlers(false);
        log.addHandler(heard);
        List<Boolean> seen = new ArrayList<>();
        try (Input.Focus focus = Input.focus()) {
            for (String[] c : new String[][] {{"적용", "표"}, {"적용", "취소"}, {"표", "표"}}) {
                long[][] t = {null};
                AutoPlaceDialog w = changed(t, v -> pressedWith(focus, v, c[0].equals("적용") ? v.apply : v.table));
                focus.own(c[1].equals("표") ? w.table : w.cancel);
                asked.clear();
                after(w, t[0], 1500);
                seen.add(asked.contains("requestFocus is not accepted"));
            }
        } finally {
            log.removeHandler(heard);
            log.setUseParentHandlers(true);
            log.setLevel(null);
        }
        assertEquals(List.of(true, false, false), seen);
    }

    /** 초점을 owner에 두고 적용이 흐려지면 표로 옮긴다. 실제 창에서 흐려진 단추의 초점이 옮겨 가는 것을 흉내 낸다. */
    private static void pressedWith(Input.Focus focus, AutoPlaceDialog w, Component owner) {
        focus.own(owner);
        w.apply.addPropertyChangeListener("enabled", e -> {
            if (Boolean.FALSE.equals(e.getNewValue())) {
                focus.own(w.table);
            }
        });
    }

    /** 06 T-AUTO-19: 지나지 않은 자리면 바로 들어간다. */
    @Test
    void tAuto19NotPast() {
        Task a = task("A", d(18)).minutes(60).task();
        String[] at = {"2026-11-18T10:07"};
        AutoPlaceDialog w = moving(at, a, task("수업", d(18)).kind(Kind.FIXED).at("09:00").minutes(120).task());
        at[0] = "2026-11-18T10:30";
        w.apply.doClick();
        assertEquals(List.of(List.of(List.of(a), "닫음"), "11:00"), List.of(calls, a.getStartTime().toString()));
    }

    /** 06 T-AUTO-20: 날이 바뀌어 놓을 일이 없으면 저장 없이 닫고 까닭은 DAY다(S343). */
    @Test
    void tAuto20NextDay() {
        Task chore = task("빨래", d(18)).task();
        String[] at = {"2026-11-18T23:20"};
        AutoPlaceDialog w = moving(at, chore);
        at[0] = "2026-11-19T04:01";
        w.apply.doClick();
        assertEquals(List.of(List.of("닫음"), 0, false, EnumSet.of(Gone.DAY)), List.of(calls, store.saves, chore.timed(), w.gone()));
    }

    /** 06 T-AUTO-21: 날이 바뀌어도 지난 자리가 없으면 그대로 들어간다(S375). */
    @Test
    void tAuto21NextDayNotPast() {
        Task chore = task("빨래", d(19)).task();
        String[] at = {"2026-11-18T23:20"};
        AutoPlaceDialog w = moving(at, chore);
        at[0] = "2026-11-19T04:01";
        w.apply.doClick();
        assertEquals(List.of(List.of(List.of(chore), "닫음"), "09:00", Set.of()), List.of(calls, chore.getStartTime().toString(), w.gone()));
    }

    /** 06 T-AUTO-22: 새 안에 놓지 못한 일만 있으면 빈 표, "놓지 못한 일", 흐린 적용으로 남고 까닭은 없다. 창을 다시 보면 칸이 하나다. */
    @Test
    void tAuto22OnlyUnplaced() {
        String[] at = {"2026-11-18T23:20"};
        AutoPlaceDialog w = moving(at, task("빨래", d(18)).task());
        at[0] = "2026-11-18T23:50";
        long[] t = clock(w);
        w.apply.doClick();
        assertEquals(List.of(List.of(), List.of(), List.of(line("빨래", "날짜 11/18(수)", "그날 빈 시간이 모자라요")), false, Set.of(), 2),
                List.of(calls, rows(w), missed(w), w.apply.isEnabled(), w.gone(), w.missed.getParent().getComponentCount()));
        after(w, t, 1500);
        assertFalse(w.apply.isEnabled());
    }

    /** 06 T-AUTO-23: 놓지 못한 일이 없어진 새 표에는 "놓지 못한 일" 칸이 남지 않는다. */
    @Test
    void tAuto23UnplacedGone() {
        Task big = task("큰일2", d(19)).seq(3).minutes(720).task();
        String[] at = {"2026-11-18T10:07"};
        AutoPlaceDialog w = moving(at, task("A", d(18)).task(), task("큰일", d(19)).seq(2).minutes(720).task(), big);
        JComponent middle = (JComponent) SwingUtilities.getAncestorOfClass(JScrollPane.class, w.table).getParent();
        assertEquals(List.of(2, 2), List.of(w.table.getRowCount(), middle.getComponentCount()));
        data.getBook().delete(big, DeleteScope.ONLY_THIS);
        at[0] = "2026-11-18T13:37";
        w.apply.doClick();
        assertNull(w.missed);
        assertEquals(List.of(2, 1), List.of(w.table.getRowCount(), middle.getComponentCount()));
    }

    /** 06 T-AUTO-24: 새 표의 줄이 늘면 표와 창 내용이 그만큼 높다. */
    @Test
    void tAuto24MoreRows() {
        String[] at = {"2026-11-18T10:07"};
        AutoPlaceDialog w = moving(at, chores(1));
        int height = w.content().getPreferredSize().height;
        data.getBook().add(task("늦은 일", d(18)).draft());
        at[0] = "2026-11-18T13:37";
        w.apply.doClick();
        JComponent scroll = (JComponent) SwingUtilities.getAncestorOfClass(JScrollPane.class, w.table);
        assertEquals(List.of(2, new Dimension(560, 32 + 36 * 2), height + 36),
                List.of(w.table.getRowCount(), scroll.getPreferredSize(), w.content().getPreferredSize().height));
    }

    private AutoPlaceDialog laundry(String applyAt) {
        return laundry(applyAt, () -> { });
    }

    /** 10:09:50에 열어 other가 바꾼 뒤 applyAt에 적용한 빨래의 창. 처음 표는 10:10이다. */
    private AutoPlaceDialog laundry(String applyAt, Runnable other) {
        calls.clear();
        String[] at = {"2026-11-18T10:09:50"};
        AutoPlaceDialog w = moving(at, task("빨래", d(18)).task());
        assertEquals("10:10 ~ 10:40", rows(w).get(0).get(2));
        at[0] = "2026-11-18T" + applyAt;
        other.run();
        w.apply.doClick();
        return w;
    }

    /** 06 T-AUTO-25, T-AUTO-26: 지난 지 5분이 안 된 자리는 그대로 넣고(S386, S388, S389, S393) 5분이 지나면 새 표다(S390). */
    @Test
    void tAuto25And26JustPast() {
        for (String at : List.of("10:10:05", "10:11:00", "10:13:00", "10:14:30", "10:14:59")) {
            laundry(at);
            assertEquals(List.of("10:10", "닫음"), List.of(data.getBook().getTasks().get(0).getStartTime().toString(), calls.get(1)), at);
        }
        for (String[] c : new String[][] {{"10:15:30", "10:20 ~ 10:50"}, {"10:15:00", "10:15 ~ 10:45"}}) {
            AutoPlaceDialog w = laundry(c[0]);
            assertEquals(List.of(List.of(), false, c[1]), List.of(calls, data.getBook().getTasks().get(0).timed(), rows(w).get(0).get(2)));
        }
        AutoPlaceDialog busy = laundry("10:12:00", () -> data.getBook().add(task("회의", d(18)).kind(Kind.FIXED).at("10:30").draft()));
        assertEquals(List.of(List.of(), false, "11:00 ~ 11:30"), List.of(calls, data.getBook().getTasks().get(0).timed(), rows(busy).get(0).get(2)));
        AutoPlaceDialog longer = laundry("10:12:00", () -> minutes(data.getBook().getTasks().get(0), 60));
        assertEquals(List.of(List.of(), false, "10:15 ~ 11:15"), List.of(calls, data.getBook().getTasks().get(0).timed(), rows(longer).get(0).get(2)));
    }

    /** 06 T-AUTO-27: 줄이 여럿이고 첫 자리만 1분 전에 지났으면 모두 그대로 넣는다(S395). */
    @Test
    void tAuto27FirstRowPast() {
        Task wash = task("빨래", d(18)).task();
        Task stat = task("통계 과제", d(18)).seq(2).minutes(60).task();
        String[] at = {"2026-11-18T10:09:50"};
        AutoPlaceDialog w = moving(at, wash, stat, task("수업", d(18)).seq(3).kind(Kind.FIXED).at("10:40").minutes(140).task());
        at[0] = "2026-11-18T10:11:00";
        w.apply.doClick();
        assertEquals(List.of("10:10", "13:00", "닫음"), List.of(wash.getStartTime().toString(), stat.getStartTime().toString(), calls.get(1)));
    }

    /** now에 일정 have가 있는 앱에서 weekStart 주의 결과 창을 만든다. */
    private static AutoPlaceDialog open(String now, LocalDate weekStart, Task... have) {
        return new AutoPlaceDialog(Apps.data(now, have), weekStart, LocalDateTime.parse(now),
                p -> new TaskController.Applied(new Change<>(false, TaskDiff.NONE), null, Set.of()));
    }

    private static List<List<Object>> rows(AutoPlaceDialog a) {
        TableModel m = a.table.getModel();
        return IntStream.range(0, m.getRowCount()).mapToObj(r -> IntStream.range(0, 4).mapToObj(c -> m.getValueAt(r, c)).toList()).toList();
    }

    /** 11-18의 30분 할 일 n개. */
    private static Task[] chores(int n) {
        return IntStream.range(0, n).mapToObj(i -> task("일" + i, d(18)).task()).toArray(Task[]::new);
    }

    /** 이번 주 10:02는 10:05부터, 07:00은 그날 09:00부터, 다른 주는 첫날 09:00부터다. 끝은 주의 마지막 날이다(E-APD-1). */
    @Test
    void eApd1Head() {
        assertEquals(List.of("11월 18일 10:05부터 11월 22일" + TAIL, "11월 18일 09:00부터 11월 22일" + TAIL, "11월 23일 09:00부터 11월 29일" + TAIL),
                Stream.of(open("2026-11-18T10:02", d(16)), open("2026-11-18T07:00", d(16)), open("2026-11-18T10:02", d(23)))
                        .map(a -> a.head.getText()).toList());
    }

    /**
     * 프로토타입과 일부러 다름(E-APD-10, O5 잠정): 주의 마지막 날 밤에 지금을 5분 단위로 올린 때가 다음 달력 날짜면(23:57, 다음 날 01:00)
     * 시작이 끝 뒤인 글 대신 놓을 시간이 남지 않았다고 쓴다. 23:55는 그날이다.
     */
    @Test
    void eApd10LastNight() {
        String none = "이번 주에는 놓을 시간이 남지 않았어요";
        assertEquals(List.of("11월 22일 23:55부터 11월 22일" + TAIL, none, none),
                Stream.of("2026-11-22T23:55", "2026-11-22T23:57", "2026-11-23T01:00").map(t -> open(t, d(16)).head.getText()).toList());
    }

    /** 표 글과 끝이 자정인 "24:00"(E-APD-2). 칸을 고칠 수 없고 열을 옮길 수 없고 표 크기는 560 x (32 + 36 x 줄 수)다(E-APD-3, #717). */
    @Test
    void eApd2Table() {
        Task job = task("알바", d(19)).kind(Kind.FIXED).at("09:00").minutes(720).task();
        Task night = task("야간", d(19)).kind(Kind.FIXED).at("21:00").minutes(120).task();
        AutoPlaceDialog a = open("2026-11-18T10:00", d(16), task("빨래", d(18)).task(), job, night, task("일기", d(19)).minutes(60).task());
        assertEquals(List.of(List.of("빨래", "11월 18일", "10:00 ~ 10:30", "30분"), List.of("일기", "11월 19일", "23:00 ~ 24:00", "60분")), rows(a));
        assertFalse(a.table.isCellEditable(0, 0) || a.table.isCellEditable(1, 3) || a.table.getTableHeader().getReorderingAllowed());
        assertEquals(List.of(new Dimension(560, 32), new Dimension(560, 68), new Dimension(560, 212)), Stream.of(0, 1, 5)
                .map(n -> SwingUtilities.getAncestorOfClass(JScrollPane.class, open("2026-11-18T10:00", d(16), chores(n)).table).getPreferredSize())
                .toList());
    }

    /** "놓지 못한 일" 칸의 일 줄 글. 맨 위 제목과 맨 아래 흐린 안내는 뺀다. */
    private static List<String> missed(AutoPlaceDialog a) {
        Component[] box = a.missed.getComponents();
        return Arrays.stream(box, 1, box.length - 1).map(c -> ((JLabel) c).getText()).toList();
    }

    /** 놓지 못한 일 한 줄: 굵은 제목과 날짜 글, 그 아래 빨간 까닭. */
    private static String line(String title, String date, String reason) {
        return "<html><div style='width:400px'><b>" + title + "</b> " + date + "<br><font color='#C24135'>" + reason + "</font></div></html>";
    }

    /** 06 T-AUTO-15의 창 몫: 11-22 23:40(남은 20분)에 놓지 못한 셋이 대상 순서대로 날짜 글과 빨간 까닭을 보인다. */
    @Test
    void tAuto15Reasons() {
        AutoPlaceDialog a = open("2026-11-22T23:40", d(16), task("E", d(22)).seq(1).task(), task("P", d(16)).seq(2).period(d(16), d(22)).task(),
                task("Q", d(16)).seq(3).period(d(16), d(29)).task());
        assertEquals(List.of(line("P", "마감 11/22(일)", "마감까지 빈 시간이 모자라요"), line("Q", "마감 11/29(일)", NEXT_YES),
                line("E", "날짜 11/22(일)", "그날 빈 시간이 모자라요")), missed(a));
    }

    /** 06 T-AUTO-17의 창 몫: 다음 주 날마다 고정 "알바" 09:00 720분이면 다음 주에도 자리가 없다는 까닭이고, 알바가 없으면 T-AUTO-15와 같다. */
    @Test
    void tAuto17NoRoomNextWeek() {
        Task q = task("Q", d(16)).period(d(16), d(29)).minutes(720).task();
        Task[] busy = Stream.concat(Stream.of(q), IntStream.rangeClosed(23, 29)
                .mapToObj(n -> task("알바", d(n)).id("알바" + n).kind(Kind.FIXED).at("09:00").minutes(720).task())).toArray(Task[]::new);
        String none = "이번 주엔 자리가 없어요. 다음 주에도 자리가 없어요. 걸리는 시간을 나누거나 다른 일을 옮겨 보세요";
        assertEquals(List.of(line("Q", "마감 11/29(일)", none)), missed(open("2026-11-22T23:40", d(16), busy)));
        assertEquals(List.of(line("Q", "마감 11/29(일)", NEXT_YES)), missed(open("2026-11-22T23:40", d(16), q)));
    }

    /** 놓은 일이 없으면 적용이 흐리다. 단추는 취소, 적용 순이다(E-APD-4). */
    @Test
    void eApd4ApplyDim() {
        AutoPlaceDialog none = open("2026-11-18T23:50", d(16), task("빨래", d(18)).task());
        AutoPlaceDialog one = open("2026-11-18T10:00", d(16), task("빨래", d(18)).task());
        assertEquals(List.of(false, true), List.of(none.apply.isEnabled(), one.apply.isEnabled()));
        assertEquals(List.of(one.cancel, one.apply), List.of(one.apply.getParent().getComponents()));
    }

    /** 놓지 못한 일이 없으면 칸이 없다. 있으면 굵은 13 제목, 꺾쇠를 글자로 둔 굵은 제목과 날짜 글, 빨간 까닭, 흐린 안내다(E-APD-5). */
    @Test
    void eApd5Unplaced() {
        assertNull(open("2026-11-18T10:00", d(16), task("빨래", d(18)).task()).missed);
        List<JLabel> box = Arrays.stream(open("2026-11-18T23:50", d(16), task("<빨래&개기>", d(18)).task()).missed.getComponents())
                .map(c -> (JLabel) c).toList();
        assertEquals(List.of("놓지 못한 일", "<html><div style='width:400px'><b>&lt;빨래&amp;개기&gt;</b> 날짜 11/18(수)<br>"
                + "<font color='#C24135'>그날 빈 시간이 모자라요</font></div></html>", "다른 일을 옮기거나, 걸리는 시간을 나누거나, 시각을 정해 보세요"),
                box.stream().map(JLabel::getText).toList());
        assertEquals(List.of(Theme.bold(13), Theme.INK_DIM), List.of(box.get(0).getFont(), box.get(2).getForeground()));
    }

    /** 취소는 닫기만 하고 저장과 알림이 없다(E-APD-6). 적용은 저장한 뒤 놓은 일을 놓인 블록 보이기에 넘기고 닫는다. */
    @Test
    void eApd6Cancel() {
        Task chore = task("빨래", d(18)).task();
        AutoPlaceDialog a = app("2026-11-18T10:00", chore);
        a.cancel.doClick();
        assertEquals(List.of(List.of("닫음"), 0, false), List.of(List.copyOf(calls), store.saves, chore.timed()));
        a.apply.doClick();
        assertEquals(List.of(List.of("닫음", "알림", List.of(chore), "닫음"), 1, "10:00"), List.of(calls, store.saves, chore.getStartTime().toString()));
    }

    /**
     * #717 웜 미니멀: 머리 글과 표와 "놓지 못한 일" 칸이 카드 하나에 들고, 머리 글은 시계 아이콘과 굵은 14, 표는 줄 높이 36에 세로선 없는 CARD_EDGE
     * 가로선, 고른 줄 MINT_SOFT, 머리 줄 굵은 12 INK_SUB, 적용은 주 행동이다(디자인 시스템 10절 자동 배치 결과 창).
     */
    @Test
    void i717Look() {
        AutoPlaceDialog a = open("2026-11-18T23:00", d(16), task("빨래", d(18)).task(), task("일기", d(18)).minutes(60).task());
        Component head = a.table.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(a.table, "할 일", false, false, -1, 0);
        assertEquals(List.of(a.head.getParent(), a.head.getParent()), List.of(SwingUtilities.getAncestorOfClass(Card.class, a.table),
                SwingUtilities.getAncestorOfClass(Card.class, a.missed)));
        assertEquals(List.of(Theme.bold(14), true, 36, false, Theme.CARD_EDGE, Theme.MINT_SOFT, Theme.bold(12), Theme.INK_SUB, true),
                List.of(a.head.getFont(), a.head.getIcon() != null, a.table.getRowHeight(), a.table.getShowVerticalLines(), a.table.getGridColor(),
                        a.table.getSelectionBackground(), head.getFont(), head.getForeground(),
                        a.apply.getClientProperty(RoundButtonUI.PRIMARY)));
    }

    /**
     * E-APD-11(QA D1): 창 내용이 화면의 쓸 수 있는 높이 768보다 길면 표만 줄여 그 안에 들고 단추 줄이 보인다. 넘치는 줄은 표에 남아 스크롤로
     * 보인다. 들어가는 창은 그대로다.
     */
    @Test
    void eApd11FitsScreen() {
        AutoPlaceDialog many = open("2026-11-18T10:00", d(16), IntStream.range(0, 30).mapToObj(i -> task("일" + i, d(18 + i % 5)).task()).toArray(Task[]::new));
        AutoPlaceDialog one = open("2026-11-18T10:00", d(16), task("빨래", d(18)).task());
        many.fit(768);
        one.fit(768);
        JComponent c = many.content();
        Snap.layOut(c, c.getPreferredSize().width, c.getPreferredSize().height);
        Rectangle apply = SwingUtilities.convertRectangle(many.apply.getParent(), many.apply.getBounds(), c);
        assertEquals(List.of(30, true, true, new Dimension(560, 68)), List.of(many.table.getRowCount(), c.getHeight() <= 768,
                apply.height > 0 && apply.y + apply.height <= c.getHeight(), SwingUtilities.getAncestorOfClass(JScrollPane.class, one.table).getPreferredSize()));
    }

    /** 창은 창 없이 만들 수 없다(E-APD-9). */
    @Test
    void eApd9Window() {
        assertThrows(HeadlessException.class, () -> open("2026-11-18T10:00", d(16)).dialog(new JPanel()));
    }

    /** 프로토타입과 일부러 다름(E-APD-8, O2 잠정): 적용이 저장에 실패하면 되돌린 알림과 실패 창 글(D-135) 뒤 놓인 블록 보이기 없이 닫고 빨래는 시각이 없다. */
    @Test
    void eApd8ApplyFails() {
        Task chore = task("빨래", d(18)).task();
        AutoPlaceDialog a = app("2026-11-18T10:00", chore);
        store.failing = true;
        a.apply.doClick();
        assertEquals(List.of(List.of("알림", "할 일 자동 배치 저장에 실패해서 바꾸기 전으로 돌렸어요.", "닫음"), false), List.of(calls, chore.timed()));
    }
}
