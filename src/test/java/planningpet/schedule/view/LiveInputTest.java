package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.nio.file.Path;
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
import planningpet.common.view.Ui;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 한 파일을 읽은 두 앱. B의 수정 창이 떠 있는 사이 A가 저장하면 건드리지 않은 칸이 새 값이 된다(06 4번, S249). */
@ExtendWith(ThemeOn.class)
class LiveInputTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> closed = new ArrayList<>();
    private final List<Covered> covered = new ArrayList<>();
    private Run b;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = new TaskController(data, new AppController(data, store, e -> { }));
        final Task task = data.getBook().getTasks().get(0);
    }

    /** 다른 앱이 지금 값에서 wrote로 저장한다. */
    private void other(Tasks.Spec wrote) {
        Run a = new Run();
        a.tasks.update(a.task, TaskDraft.of(a.task, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
    }

    private TaskDialog open(Tasks.Spec... specs) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new)));
        b = new Run();
        b.tasks.setOnCovered(covered::add);
        covered.clear();
        closed.clear();
        TaskDialog w = new TaskDialog(b.data, Apps.clock(NOW), b.tasks, b.task, d(18));
        w.close = () -> closed.add("닫음");
        w.ask = o -> fail();
        return w;
    }

    private static Tasks.Spec at(String hhmm) {
        return task("과제", d(18)).at(hhmm);
    }

    /** 창에 보이는 값. */
    private static String shown(TaskDialog w) {
        TaskForm f = w.form;
        return f.title.getText() + " " + f.category.getSelectedItem() + " " + Ui.dateOf(f.date).getDayOfMonth()
                + (f.period.isSelected() ? "~" + Ui.dateOf(f.due).getDayOfMonth() : "") + " " + (f.timed.isSelected() ? f.start.getValue() : "없음")
                + " " + f.minutes.getValue() + " " + f.memo.getText();
    }

    private String saved() {
        Task t = new Run().task;
        return t.getTitle() + " " + t.getCategory().label() + " " + t.getDate().getDayOfMonth()
                + (t.period() ? "~" + t.getDueDate().getDayOfMonth() : "") + " " + t.getStartTime() + " " + t.getDurationMinutes() + " " + t.getMemo();
    }

    private static Tasks.Spec other() {
        return task("보고서", d(19)).id("과제").at("15:00").minutes(90).memo("초안").category(Category.STUDY);
    }

    /** 건드리지 않은 칸은 새 값이고 건드린 칸은 그대로다. 저장하면 둘 다 남는다. */
    @Test
    void T_LIVE_63_untouched() throws Exception {
        TaskDialog w = open(at("14:00"));
        w.form.title.setText("리포트");
        other(other());
        w.follow();
        assertEquals("리포트 학업 19 15:00 90 초안", shown(w));
        assertEquals("보고서 학업 19 15:00 90 초안", saved());
        w.save.doClick();
        assertEquals(List.of("리포트 학업 19 15:00 90 초안", List.of("닫음")), List.of(saved(), closed));
        // 보지 않고 덮은 칸은 덮은 글이 있다(S250).
        assertEquals(List.of("다른 창에서 보고서로 바꾼 것을 리포트로 바꿨어요"), covered.get(0).lines());
    }

    /** 바뀐 값을 보고 고쳐 저장한 것은 덮은 것이 아니다(정해진 것 2). */
    @Test
    void T_LIVE_65_seenThenEdited() throws Exception {
        TaskDialog w = open(at("14:00"));
        other(other());
        w.follow();
        w.follow();
        assertEquals("보고서 학업 19 15:00 90 초안", shown(w));
        w.form.start.setValue("16:00");
        w.save.doClick();
        assertEquals(List.of("보고서 학업 19 16:00 90 초안", List.of()), List.of(saved(), covered)); // 바뀐 값을 보고 고쳤다.
    }

    /** 커서가 있어도 글자를 고치지 않았으면 바뀌고, 쳐 넣는 중인 칸은 그대로다. */
    @Test
    void T_LIVE_64_typing() throws Exception {
        TaskDialog w = open(at("14:00"));
        w.form.title.setCaretPosition(1);
        field(w.form.start).setText("13");
        other(other());
        w.follow();
        assertEquals("보고서 학업 18 14:00 90 초안", shown(w));
        assertEquals(List.of(1, "13:00"), List.of(w.form.title.getCaretPosition(), field(w.form.start).getText()));
        field(w.form.start).setValue("14:00");
        field(w.form.minutes).setText("4");
        other(other().minutes(120));
        w.follow();
        assertEquals("보고서 학업 19 15:00 90 초안", shown(w));
        assertEquals("4", field(w.form.minutes).getText());
    }

    private static JFormattedTextField field(JSpinner s) {
        return ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
    }

    private static Tasks.Spec study() {
        return task("스터디", d(18)).seq(2).at("16:00").minutes(60);
    }

    /** 다른 앱이 바꾼 자리가 창에 보여도 이 창이 자리를 바꾸지 않았으면 겹침을 묻지 않는다(S355, S382). 바꿨거나 늘렸으면 묻는다(D-141). */
    @Test
    void T_LIVE_66_notAsked() throws Exception {
        List<String> asked = new ArrayList<>();
        for (int how = 0; how < 5; how++) {
            TaskDialog w = open(at(how < 3 ? "14:00" : "16:30").minutes(60), study());
            w.ask = o -> asked.add(o.question());
            other(how < 3 ? at("16:30").minutes(60) : at("16:30").minutes(60).memo("초안"));
            w.follow();
            switch (how) {
                case 0 -> w.form.title.setText("보고서");
                case 1 -> w.form.minutes.setValue(45);
                case 2 -> w.form.minutes.setValue(90);
                case 3 -> w.form.start.setValue("16:40");
                default -> w.form.title.setText("보고서"); // 열 때부터 겹친 자리다. 앱 하나와 같이 묻는다.
            }
            w.save.doClick();
            assertEquals(List.of("닫음"), closed);
            assertEquals(how < 2 ? 0 : how - 1, asked.size());
        }
    }

    /** 다른 앱이 기간을 켜거나 꺼도 자리를 건드리지 않았으면 새로 연 창과 같다. */
    @Test
    void T_LIVE_67_periodToggled() throws Exception {
        Tasks.Spec plan = task("과제", d(18)).period(d(18), d(22));
        TaskDialog w = open(at("14:00"));
        other(plan);
        w.follow();
        assertEquals("과제 기타 18~22 없음 30 ", shown(w));
        other(at("15:00"));
        w.follow();
        assertEquals("과제 기타 18 15:00 30 ", shown(w));
        w.form.period.doClick(0);
        w.form.period.doClick(0);
        assertEquals("과제 기타 18 15:00 30 ", shown(w));
        w.save.doClick();
        assertEquals("과제 기타 18 15:00 30 ", saved());
    }

    /** 기간을 켠 창에는 놓인 시각이 보이지 않는다. 따라간 뒤 기간을 끄면 다른 앱이 놓은 시각은 남는다(S303). 시각을 새로 정하면 덮은 글이 있다. */
    @Test
    void T_LIVE_103_placedStays() throws Exception {
        for (boolean first : new boolean[] {true, false}) {
            for (boolean time : new boolean[] {false, true}) {
                TaskDialog w = open(first ? task("과제", d(18)).period(d(18), d(22)) : at("14:00"));
                other(task("과제", d(20)).period(d(18), d(22)).at("10:00"));
                w.follow();
                assertEquals("과제 기타 18~22 없음 30 ", shown(w));
                w.form.period.doClick(0);
                if (time) {
                    w.form.timed.doClick(0);
                    w.form.start.setValue("16:00");
                }
                w.save.doClick();
                assertEquals(time ? "과제 기타 18 16:00 30 " : "과제 기타 20 10:00 30 ", saved());
                assertEquals(time ? 1 : 0, covered.size());
            }
        }
    }

    /** 자리를 건드렸으면 기간을 켠 것과 걸리는 시간은 그대로이고, 저장하면 지금처럼 막힌다(S468). 막힌 창도 따라가지 않는다. */
    @Test
    void T_LIVE_68_blocked() throws Exception {
        TaskDialog w = open(at("20:00").minutes(60));
        w.form.start.setValue("22:00");
        other(task("과제", d(18)).period(d(18), d(22)).minutes(480).memo("초안"));
        w.follow();
        assertEquals("과제 기타 18 22:00 60 초안", shown(w));
        w.save.doClick();
        assertEquals(List.of("다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.form.error("시작 시각"), closed));
        String blocked = shown(w);
        other(task("과제", d(19)).period(d(19), d(23)).minutes(300).memo("나"));
        w.follow();
        assertEquals(blocked.replace("초안", "나"), shown(w));
    }

    /** 다른 앱이 끝낸 일은 새 마감이 오늘 전이어도 저장된다(D-99). 건드리지 않은 칸이 막지 않는다. */
    @Test
    void T_LIVE_104_doneByOther() throws Exception {
        TaskDialog w = open(task("과제", d(10)).period(d(10), d(20)));
        w.form.title.setText("리포트");
        Run a = new Run();
        new RewardController(a.data, new AppController(a.data, a.store, e -> { })).complete(a.task);
        other(task("과제", d(10)).period(d(10), d(15)));
        w.follow();
        w.save.doClick();
        assertEquals(List.of("리포트 기타 10~15 null 30 ", List.of("닫음")), List.of(saved(), closed));
    }

    /** 자리를 쳐 넣는 중에 다른 앱이 기간을 켜면 걸리는 시간도 그대로다. */
    @Test
    void T_LIVE_105_typingWhenToggled() throws Exception {
        TaskDialog w = open(at("20:00").minutes(60));
        field(w.form.start).setText("22");
        other(task("과제", d(18)).period(d(18), d(22)).minutes(480));
        w.follow();
        assertEquals("과제 기타 18 20:00 60 ", shown(w));
    }

    /** 지운 일이면 그대로다. 지운 앱의 값은 없다. */
    @Test
    void T_LIVE_69_deleted() throws Exception {
        TaskDialog w = open(at("14:00"));
        Run a = new Run();
        a.tasks.delete(a.task, DeleteScope.ONLY_THIS);
        w.follow();
        assertEquals("과제 기타 18 14:00 30 ", shown(w));
    }

    /** 띄운 동안만 0.5초마다 따라간다. 누르고 있거나 목록을 펼쳤거나 저장, 삭제가 묻는 동안은 읽지 않고 다음에 읽는다. */
    @Test
    void T_LIVE_100_whileShown() throws Exception {
        TaskDialog w = open(at("14:00"), study());
        AtomicBoolean busy = new AtomicBoolean(true);
        w.ask = o -> {
            tick(w);
            assertEquals("과제 기타 18 15:45 30 ", shown(w));
            return false;
        };
        w.confirm = pane -> {
            tick(w);
            assertEquals("보고서 기타 18 15:45 30 초안", shown(w));
            return 1;
        };
        w.during(busy::get, () -> {
            assertEquals(List.of(500, true), List.of(w.live.getDelay(), w.live.isRunning()));
            other(task("보고서", d(18)).id("과제").at("14:00").memo("초안"));
            tick(w);
            assertEquals("과제 기타 18 14:00 30 ", shown(w));
            busy.set(false);
            w.form.start.setValue("15:45");
            w.save.doClick();
            tick(w);
            assertEquals("보고서 기타 18 15:45 30 초안", shown(w));
            other(task("보고서", d(18)).id("과제").at("14:00").memo("메모"));
            w.delete.doClick();
            tick(w);
            assertEquals("보고서 기타 18 15:45 30 메모", shown(w));
        });
        assertEquals(false, w.live.isRunning());
    }

    private static void tick(TaskDialog w) {
        w.live.getActionListeners()[0].actionPerformed(null);
    }

    /** 추가 창은 따라갈 값이 없어 읽지 않는다. */
    @Test
    void T_LIVE_101_addWindow() throws Exception {
        open(at("14:00"));
        TaskDialog w = new TaskDialog(b.data, Apps.clock(NOW), b.tasks, null, d(18));
        w.during(() -> false, () -> assertEquals(null, w.live));
    }
}
