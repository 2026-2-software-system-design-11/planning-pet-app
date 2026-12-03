package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 한 파일을 읽은 두 앱. B의 시각 고치기 창이 떠 있는 사이 A가 저장하면 건드리지 않은 칸이 새 값이 된다(06 4번, S249). */
@ExtendWith(ThemeOn.class)
class LiveTimeTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> closed = new ArrayList<>();
    private final List<Covered> covered = new ArrayList<>();

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        final Task task = data.getBook().getTasks().get(0);
    }

    private TimeEditor open(Tasks.Spec... specs) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new)));
        Run b = new Run();
        covered.clear();
        closed.clear();
        b.tasks.setOnCovered(covered::add);
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.close = () -> closed.add("닫음");
        w.askOverlap = o -> fail();
        return w;
    }

    /** 다른 앱이 지금 값에서 wrote로 저장한다. */
    private void other(Tasks.Spec wrote) {
        Run a = new Run();
        a.tasks.update(a.task, TaskDraft.of(a.task, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
    }

    private static Tasks.Spec at(String hhmm) {
        return task("과제", d(18)).at(hhmm);
    }

    /** 창에 보이는 값. */
    private static String shown(TimeEditor w) {
        return w.start.getValue() + " " + w.minutes.getValue() + (w.askedDay.isVisible() ? " " + w.askedDay.getText() : "");
    }

    private String saved() {
        Task t = new Run().task;
        return (t.period() ? t.getStartDay().getDayOfMonth() + "~" + t.getDueDate().getDayOfMonth() + " " : "") + t.getDate().getDayOfMonth() + " " + t.getStartTime()
                + " " + t.getDurationMinutes();
    }

    /** 건드리지 않은 칸만 새 값이다. 보고 고친 칸은 덮은 칸이 아니고 건드린 칸은 덮은 칸이다. 날짜는 보이지 않고 저장할 때 합친다(S357). */
    @Test
    void T_LIVE_110_untouched() throws Exception {
        TimeEditor w = open(at("14:00"));
        int[] fitted = {0};
        w.relayout = () -> fitted[0]++;
        w.follow();
        assertEquals(0, fitted[0]);
        other(task("과제", d(19)).at("15:00").minutes(90));
        w.follow();
        assertEquals("15:00 90", shown(w));
        w.minutes.setValue(120);
        w.start.setValue("16:00");
        w.save.doClick();
        assertEquals(List.of("19 16:00 120", List.of(), List.of("닫음")), List.of(saved(), covered, closed));
        w = open(at("14:00"));
        w.start.setValue("16:00");
        other(at("15:00").minutes(90));
        w.follow();
        assertEquals("16:00 90", shown(w));
        w.save.doClick();
        assertEquals(List.of("18 16:00 90", 1), List.of(saved(), covered.size()));
    }

    /** 다른 앱이 놓은 기간 할 일의 시작과 다음 날 새벽의 시작도 보인다. */
    @Test
    void T_LIVE_111_placedPlan() throws Exception {
        TimeEditor w = open(plan().at("14:00"));
        other(plan().at("15:00").minutes(90));
        w.follow();
        assertEquals("15:00 90", shown(w));
        w.save.doClick();
        assertEquals(List.of("18~22 18 15:00 90", List.of()), List.of(saved(), covered));
        w = open(at("14:00"));
        other(at("01:30").nextDay());
        w.follow();
        assertEquals(List.of("01:30(다음 날) 30", "(목 01:30)"), List.of(shown(w), w.realTime.getText()));
    }

    private static Tasks.Spec plan() {
        return task("과제", d(18)).period(d(18), d(22));
    }

    /** 이 창이 고치지 않은 시각과 날은 따라간 뒤 저장해도 따라가지 않은 때와 같이 남는다(S303). 시각 없이 열어 보지 못한 시각은 덮은 글이 있다. */
    @Test
    void T_LIVE_112_notLost() throws Exception {
        Tasks.Spec moved = task("과제", d(20)).period(d(18), d(22)).at("10:00").minutes(60);
        Tasks.Spec[][] changes = {{at("14:00"), moved}, {at("14:00"), plan().minutes(60)}, {plan().at("14:00"), moved}, {plan(), moved},
            {plan().at("14:00"), task("과제", d(19)).at("15:00").minutes(60)}, {task("과제", d(18)), at("15:00").minutes(60)},
            {at("14:00"), task("과제", d(19)).minutes(60)}, {at("14:00"), task("과제", d(19)).at("01:30").nextDay().minutes(60)}};
        for (Tasks.Spec[] c : changes) {
            for (boolean longer : new boolean[] {false, true}) {
                List<String> ends = new ArrayList<>();
                for (boolean follows : new boolean[] {false, true}) {
                    TimeEditor w = open(c[0]);
                    w.askOverlap = o -> true;
                    other(c[1]);
                    if (follows) {
                        w.follow();
                    }
                    if (longer) {
                        w.minutes.setValue(120);
                    }
                    w.save.doClick();
                    ends.add(saved() + (c[0].task().timed() ? "" : covered.size()));
                }
                assertEquals(ends.get(0), ends.get(1));
            }
        }
    }

    /** 다른 앱이 옮긴 날은 보이지 않으므로 이 창의 저장이 그 날을 없애면 덮은 글이 있다(D-148). 그 날에 들어가는 저장은 글이 없다. */
    @Test
    void T_LIVE_131_unseenDay() throws Exception {
        TimeEditor w = open(plan().at("14:00"));
        other(task("과제", d(20)).period(d(18), d(22)).at("10:00").minutes(60));
        w.follow();
        assertEquals("14:00 60", shown(w));
        w.start.setValue("11:00");
        w.save.doClick();
        assertEquals("18~22 18 11:00 60", saved());
        assertEquals(List.of("다른 창에서 10:00으로 바꾼 것을 11:00으로 바꿨어요"), covered.get(0).lines());
        for (boolean night : new boolean[] {true, false}) {
            w = open(at("14:00"));
            other(task("과제", d(20)).at("10:00"));
            w.follow();
            field(w.start).setText(night ? "밤 4시" : "16:00");
            field(w.start).commitEdit();
            w.save.doClick();
            assertEquals(List.of(night ? "19 04:00 30" : "20 16:00 30", night ? 1 : 0), List.of(saved(), covered.size()));
        }
    }

    /** 다른 날의 새벽을 따라가면 저장할 날의 실제 날을 적는다(D-77). */
    @Test
    void T_LIVE_132_realDay() throws Exception {
        TimeEditor w = open(at("14:00"));
        other(task("과제", d(19)).at("01:30").nextDay());
        w.follow();
        assertEquals("(금 01:30)", w.realTime.getText());
        w.start.setValue("02:00(다음 날)");
        assertEquals("(금 02:00)", w.realTime.getText());
        w.save.doClick();
        assertEquals("19 02:00 30", saved());
    }

    /** 쳐 넣는 중인 칸은 그대로이고 다른 칸은 바뀐다. "밤 4시"로 읽은 시작은 옮길 날과 함께 그대로다(D-98). */
    @Test
    void T_LIVE_113_typing() throws Exception {
        TimeEditor w = open(at("14:00"));
        field(w.start).setText("13");
        other(at("15:00").minutes(90));
        w.follow();
        assertEquals(List.of("14:00 90", "13:00"), List.of(shown(w), field(w.start).getText()));
        field(w.start).setValue("14:00");
        field(w.minutes).setText("4");
        other(at("15:00").minutes(120));
        w.follow();
        assertEquals(List.of("15:00 90", "4"), List.of(shown(w), field(w.minutes).getText()));
        w = open(at("04:00"));
        field(w.start).setText("밤 4시");
        field(w.start).commitEdit();
        other(task("과제", d(20)).at("15:00"));
        w.follow();
        assertEquals(List.of("04:00 30", d(19)), List.of(shown(w), w.draft().date()));
    }

    private static JFormattedTextField field(JSpinner s) {
        return ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
    }

    /** 이 창이 자리를 바꾸지 않았으면 다른 앱이 바꾼 자리로 묻지 않는다(S355, S382). 바꿨거나 늘렸거나 다른 앱이 바꾸지 않은 자리면 묻는다. */
    @Test
    void T_LIVE_114_notAsked() throws Exception {
        List<String> asked = new ArrayList<>();
        for (int how = 0; how < 5; how++) {
            TimeEditor w = open(at(how < 4 ? "14:00" : "16:30").minutes(60), study());
            w.askOverlap = o -> asked.add(o.question());
            other(how < 4 ? at("16:30").minutes(60) : at("16:30").minutes(60).memo("초안"));
            w.follow();
            switch (how) {
                case 1 -> w.minutes.setValue(45);
                case 2 -> w.minutes.setValue(90);
                case 3 -> w.start.setValue("16:40");
                default -> { } // 4는 열 때부터 겹친 자리다.
            }
            w.save.doClick();
            assertEquals(List.of("닫음"), closed);
            assertEquals(how < 2 ? 0 : how - 1, asked.size());
        }
    }

    private static Tasks.Spec study() {
        return task("스터디", d(18)).seq(2).at("16:00").minutes(60);
    }

    /** 시각 없이 연 창과 다른 앱이 시각을 뺀 창의 시작 칸, 지운 일은 그대로다. */
    @Test
    void T_LIVE_115_startKept() throws Exception {
        Tasks.Spec[][] changes = {{task("과제", d(18)), at("15:00").minutes(90)}, {at("14:00"), task("과제", d(18)).minutes(90)}};
        for (Tasks.Spec[] c : changes) {
            TimeEditor w = open(c[0]);
            Object start = w.start.getValue();
            other(c[1]);
            w.follow();
            assertEquals(start + " 90", shown(w));
        }
        TimeEditor w = open(at("14:00"));
        Run a = new Run();
        a.tasks.delete(a.task, DeleteScope.ONLY_THIS);
        w.follow();
        assertEquals("14:00 30", shown(w));
    }

    /** 다른 앱이 기간을 켜거나 껐으면 두 칸 모두 그대로다. 쳐 넣는 중이어도 걸리는 시간만 홀로 바뀌지 않는다. */
    @Test
    void T_LIVE_130_toggled() throws Exception {
        Tasks.Spec[][] changes = {{at("14:00"), plan().minutes(480)}, {plan().at("14:00"), at("15:00").minutes(480)}};
        for (Tasks.Spec[] c : changes) {
            for (String typed : new String[] {"14:00", "13:00"}) {
                TimeEditor w = open(c[0]);
                field(w.start).setText(typed);
                other(c[1]);
                w.follow();
                assertEquals(List.of("14:00 30", typed), List.of(shown(w), field(w.start).getText()));
            }
        }
    }

    /** 막혀서 합친 값을 보인 창은 따라가지 않는다(D-146). */
    @Test
    void T_LIVE_116_blocked() throws Exception {
        TimeEditor w = open(at("20:00").minutes(60));
        w.start.setValue("23:00");
        other(at("20:00").minutes(480));
        w.save.doClick();
        assertEquals(List.of("23:00 480", TaskDraft.END_PROBLEM, List.of()), List.of(shown(w), w.error.getText(), closed));
        other(at("21:00").minutes(90));
        w.follow();
        assertEquals("23:00 480", shown(w));
    }

    /** 띄운 동안만 0.5초마다 따라간다. 누르고 있거나 저장이 묻는 동안은 읽지 않고 다음에 읽는다. */
    @Test
    void T_LIVE_117_whileShown() throws Exception {
        TimeEditor w = open(at("14:00"), study());
        AtomicBoolean busy = new AtomicBoolean(true);
        w.askOverlap = o -> {
            other(at("14:00").minutes(90));
            tick(w);
            assertEquals("15:45 60", shown(w));
            return false;
        };
        w.during(busy::get, () -> {
            assertEquals(List.of(500, true), List.of(w.live.getDelay(), w.live.isRunning()));
            other(at("14:00").minutes(60));
            tick(w);
            assertEquals("14:00 30", shown(w));
            busy.set(false);
            tick(w);
            assertEquals("14:00 60", shown(w));
            w.start.setValue("15:45");
            w.save.doClick();
            tick(w);
            assertEquals("15:45 90", shown(w));
        });
        assertEquals(false, w.live.isRunning());
    }

    /** 반복 사본의 시각 빼기 범위를 묻는 동안은 읽지 않는다. */
    @Test
    void T_LIVE_118_askClear() throws Exception {
        TimeEditor w = open(at("14:00").series("s", Repeat.DAILY));
        w.askClear = t -> {
            other(at("15:00"));
            tick(w);
            assertEquals("14:00 30", shown(w));
            return null;
        };
        w.during(() -> false, () -> {
            w.clear.doClick();
            tick(w);
            assertEquals("15:00 30", shown(w));
        });
    }

    private static void tick(TimeEditor w) {
        w.live.getActionListeners()[0].actionPerformed(null);
    }
}
