package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;
import static planningpet.schedule.view.TypedFieldTest.field;
import static planningpet.schedule.view.TypedFieldTest.leave;

import java.awt.HeadlessException;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.PaneText;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 일정 입력 창의 몸과 저장, 삭제 단추. 번호는 docs/porting/task-dialog.md S4l 2절. 지금은 11-16 10:00이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class TaskDialogTest {
    private static final String NOW = "2026-11-16T10:00";
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private AppData data;
    private final List<String> asked = new ArrayList<>();
    private int closed;
    private boolean insert;
    private EditScope scope;
    /** 삭제 확인에서 고른 단추의 번호. -1은 창 닫기다. */
    private int answer = -1;

    /** 일정 have가 있는 앱에서 editing의 창(null이면 11-16 추가 창)을 연다. 물음은 asked에 적고 insert, scope, answer로 답한다. */
    private TaskDialog open(Task editing, Task... have) {
        data = Apps.data(NOW, have);
        return dialog(editing);
    }

    private TaskDialog dialog(Task editing) {
        TaskController tasks = new TaskController(data, new AppController(data, store, errors::add));
        TaskDialog dialog = new TaskDialog(data, Apps.clock(NOW), tasks, editing, d(16));
        dialog.close = () -> closed++;
        dialog.ask = o -> asked.add(o.question()) && insert;
        dialog.scope = () -> asked.add("범위") ? scope : null;
        dialog.confirm = pane -> asked.add("삭제") ? answer : -1;
        return dialog;
    }

    /** "대학수학" 11-16(월)부터 12-28까지 월요일 10:30, 75분의 사본 7개를 넣고 day 사본을 돌려준다. */
    private Task weekly(int month, int day) {
        data = Apps.data(NOW);
        data.getBook().add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75)
                .series(null, Repeat.weekly(DayOfWeek.MONDAY)).until(d(12, 28)).draft());
        return data.getBook().getTasks().stream().filter(t -> t.getDate().equals(d(month, day))).findFirst().orElseThrow();
    }

    private List<String> titles() {
        return data.getBook().getTasks().stream().map(Task::getTitle).toList();
    }

    /** 칸이 받는 키 바인딩을 부른다. 칸이 먹었으면 참이고, 거짓이면 창의 기본 단추와 Esc 닫기로 간다. */
    private static boolean press(JComponent c, int key) {
        KeyStroke ks = KeyStroke.getKeyStroke(key, 0);
        Object name = c.getInputMap(JComponent.WHEN_FOCUSED).get(ks);
        KeyEvent e = new KeyEvent(c, KeyEvent.KEY_PRESSED, 0, 0, key, KeyEvent.CHAR_UNDEFINED);
        return name != null && SwingUtilities.notifyAction(c.getActionMap().get(name), ks, e, c, 0);
    }

    /** 칸이 초점을 받았다고 알린다. 글 칸의 동작은 마지막으로 초점을 받은 칸을 본다. */
    private static void focus(JComponent c) {
        for (FocusListener l : c.getFocusListeners()) {
            l.focusGained(new FocusEvent(c, FocusEvent.FOCUS_GAINED));
        }
    }

    @Test
    void eTdlg1TitleAndWindow() {
        TaskDialog add = open(null);
        assertEquals(List.of("일정 추가", "일정 수정"), List.of(TaskDialog.title(null), TaskDialog.title(task("과제", d(16)).task())));
        assertThrows(HeadlessException.class, () -> add.dialog(new JPanel()));
    }

    /** 창을 연 뒤 바뀐 칸은 건드리지 않았으면 남는다(D-131). */
    @Test
    void savesOnlyTouchedFields() {
        Task t = task("과제", d(16)).task();
        TaskDialog dialog = open(t, t);
        data.getBook().update(t, task("보고서", d(20)).draft(), EditScope.ONLY_THIS);
        dialog.form.memo.setText("초안");
        dialog.save.doClick(0);
        assertEquals(List.of("보고서", d(20), "초안"), List.of(t.getTitle(), t.getDate(), t.getMemo()));
    }

    /** 23:00, 600분으로 놓인 기간 할 일도 다른 앱이 바꾼 제목이 남는다(D-131). */
    @Test
    void keepsTitleOfLatePlacedPeriod() {
        Tasks.Spec spec = task("과제", d(17)).at("23:00").minutes(600).period(d(16), d(20));
        Task t = spec.task();
        TaskDialog dialog = open(t, t);
        data.getBook().update(t, task("보고서", d(16)).minutes(600).period(d(16), d(20)).draft(), EditScope.ONLY_THIS);
        dialog.form.memo.setText("초안");
        dialog.save.doClick(0);
        assertEquals(List.of("보고서", "초안", d(17), LocalTime.of(23, 0), 600, 1),
                List.of(t.getTitle(), t.getMemo(), t.getDate(), t.getStartTime(), t.getDurationMinutes(), closed));
    }

    /** 창을 열 때 놓여 있던 기간 할 일에서 기간을 끄면, 다른 앱이 자리를 옮겼어도 앱 하나일 때처럼 시각이 빠진다(S303). */
    @Test
    void periodOffDropsPlacedTime() {
        Tasks.Spec spec = task("과제", d(17)).at("16:00").period(d(16), d(20));
        for (String moved : new String[] {"16:00", "18:00"}) {
            Task t = spec.task();
            TaskDialog dialog = open(t, t);
            data.getBook().placeAt(t, d(17), 60 * Integer.parseInt(moved.substring(0, 2)), EditScope.ONLY_THIS);
            dialog.form.period.doClick(0);
            dialog.save.doClick(0);
            assertEquals(Arrays.asList(d(16), null, false), Arrays.asList(t.getDate(), t.getStartTime(), t.period()));
        }
    }

    /** 합친 자리의 겹침에서 취소하면 창이 합친 날을 보이고 고친 시각은 그대로다. 이어서 넣으면 그날에 들어간다(S304). */
    @Test
    void cancelShowsMergedDay() {
        Task t = task("과제", d(17)).task();
        TaskDialog dialog = open(t, t, task("스터디", d(18)).at("16:00").task());
        dialog.form.timed.doClick(0);
        dialog.form.start.setValue("16:00");
        data.getBook().update(t, task("과제", d(18)).draft(), EditScope.ONLY_THIS);
        dialog.save.doClick(0);
        assertEquals(List.of(d(18), "16:00", 0), List.of(Ui.dateOf(dialog.form.date), dialog.form.start.getValue(), closed));
        insert = true;
        dialog.save.doClick(0);
        assertEquals(List.of(d(18), LocalTime.of(16, 0), 1), List.of(t.getDate(), t.getStartTime(), closed));
        assertEquals(List.of("11/18(수) 16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?",
                "16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** 저장에 실패하면 창의 날을 옮기지 않는다. 다른 앱이 기간을, 기간을 끄고 날을, 놓인 날을 옮겼어도 다시 저장하면 두 앱의 칸이 모두 들어간다. */
    @Test
    void failedSaveKeepsWindowDay() {
        Tasks.Spec period = task("과제", d(16)).period(d(16), d(20));
        Tasks.Spec placed = task("과제", d(17)).at("16:00").period(d(16), d(20));
        Tasks.Spec[][] cases = {{period, task("과제", d(25)).period(d(25), d(30))}, {period, task("과제", d(25)).at("16:00")},
            {placed, task("과제", d(19)).at("16:00").period(d(18), d(20))}};
        List<String> saved = new ArrayList<>();
        for (Tasks.Spec[] c : cases) {
            Task t = c[0].task();
            TaskDialog dialog = open(t, t, task("스터디", d(25)).at("16:00").task());
            dialog.form.title.setText("보고서");
            Task other = c[1].task();
            data.getBook().update(t, TaskDraft.of(other, d(16)), EditScope.ONLY_THIS);
            store.failing = true;
            dialog.save.doClick(0);
            assertEquals(d(16), Ui.dateOf(dialog.form.date));
            store.failing = false;
            dialog.save.doClick(0);
            saved.add(t.getTitle() + " " + t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getStartDay() + " " + t.getDueDate());
        }
        assertEquals(List.of("보고서 25 null 2026-11-25 2026-11-30", "보고서 25 16:00 null null", "보고서 19 16:00 2026-11-18 2026-11-20"), saved);
        assertEquals(List.of(List.of(), 3), List.of(asked, closed));
    }

    /** 다른 앱이 기간을 정한 일은 물은 날이 창의 날이라 취소해도 옮기지 않고, 다시 저장하면 그날로 다시 묻는다(S297, S304). */
    @Test
    void cancelKeepsAskedDayOfPeriod() {
        Task t = task("과제", d(18)).task();
        TaskDialog dialog = open(t, t, task("스터디", d(18)).at("16:00").task());
        dialog.form.timed.doClick(0);
        dialog.form.start.setValue("16:00");
        data.getBook().update(t, task("과제", d(17)).period(d(17), d(20)).draft(), EditScope.ONLY_THIS);
        dialog.save.doClick(0);
        assertEquals(d(18), Ui.dateOf(dialog.form.date));
        insert = true;
        dialog.save.doClick(0);
        assertEquals(List.of(d(18), LocalTime.of(16, 0), d(17), 2), List.of(t.getDate(), t.getStartTime(), t.getStartDay(), asked.size()));
    }

    /** 범위 물음에서 취소하면 다른 앱이 옮긴 날로 창을 옮기지 않는다. */
    @Test
    void scopeCancelKeepsWindowDay() {
        Task t = weekly(11, 23);
        TaskDialog dialog = dialog(t);
        dialog.form.title.setText("보강");
        data.getBook().update(t, task("대학수학", d(24)).kind(Kind.FIXED).at("10:30").minutes(75).draft(), EditScope.ONLY_THIS);
        scope = null;
        dialog.save.doClick(0);
        assertEquals(List.of(d(23), List.of("범위")), List.of(Ui.dateOf(dialog.form.date), asked));
    }

    /** 취소한 창은 고치지 않은 처음 시각도 그대로 두고, 다른 앱이 날짜를 또 바꾸면 그 날짜가 들어간다. */
    @Test
    void cancelKeepsStartAndFollowsAgain() {
        Task t = task("과제", d(16)).task();
        TaskDialog dialog = open(t, t, task("스터디", d(18)).at("10:00").task());
        dialog.form.timed.doClick(0);
        data.getBook().update(t, task("과제", d(18)).draft(), EditScope.ONLY_THIS);
        dialog.save.doClick(0);
        assertEquals(List.of(d(18), "10:00"), List.of(Ui.dateOf(dialog.form.date), dialog.form.start.getValue()));
        data.getBook().update(t, task("과제", d(20)).draft(), EditScope.ONLY_THIS);
        dialog.save.doClick(0);
        assertEquals(List.of(d(20), LocalTime.of(10, 0)), List.of(t.getDate(), t.getStartTime()));
    }

    /** 제목만 고쳐도 창이 보이는 자리가 저장될 자리면 묻고(앱 하나), 다른 앱이 걸리는 시간을 바꿨으면 묻지 않는다(S355). */
    @Test
    void titleOnlyAsksShownPlace() {
        for (int minutes : new int[] {30, 120}) {
            Task t = task("과제", d(18)).at(minutes == 30 ? "16:00" : "15:00").task();
            TaskDialog dialog = open(t, t, task("스터디", d(18)).at("16:00").minutes(60).task());
            data.getBook().update(t, task("과제", d(18)).at(t.getStartTime()).minutes(minutes).draft(), EditScope.ONLY_THIS);
            dialog.form.title.setText("보고서");
            dialog.save.doClick(0);
        }
        assertEquals(List.of("16:00~17:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(1, closed);
    }

    /** 날짜만 옮기거나 기간만 꺼도 다른 앱이 정한 시각이 그 자리에서 겹치면 묻는다. 넣기를 고르고 저장에 실패하면 창은 그대로다. */
    @Test
    void movedWindowAsksForOtherTime() {
        Task t = task("과제", d(16)).task();
        Task study = task("스터디", d(18)).at("16:00").task();
        TaskDialog dialog = open(t, t, study);
        data.getBook().update(t, task("과제", d(16)).at("16:00").draft(), EditScope.ONLY_THIS);
        Ui.setDate(dialog.form.date, d(18));
        dialog.save.doClick(0);
        t = task("과제", d(16)).period(d(16), d(20)).task();
        dialog = open(t, t, study);
        data.getBook().placeAt(t, d(18), 960, EditScope.ONLY_THIS);
        dialog.form.period.doClick(0);
        insert = true;
        store.failing = true;
        dialog.save.doClick(0);
        assertEquals(d(16), Ui.dateOf(dialog.form.date));
        assertEquals(List.of("16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?",
                "11/18(수) 16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** 16:00의 겹침을 묻는 날(11-19)이 이 창이 고른 날이면 취소해도 고른 날이다. 다른 앱이 메모를 고쳤거나 일을 지웠어도 그날로 들어간다. */
    @Test
    void cancelKeepsOwnDay() {
        List<String> saved = new ArrayList<>();
        for (boolean delete : new boolean[] {false, true}) {
            Task t = task("과제", d(18)).task();
            insert = false;
            TaskDialog dialog = open(t, t, task("스터디", d(19)).at("16:00").task());
            dialog.form.timed.doClick(0);
            dialog.form.start.setValue("16:00");
            Ui.setDate(dialog.form.date, d(19));
            if (delete) {
                data.getBook().delete(t, DeleteScope.ONLY_THIS);
            } else {
                data.getBook().update(t, task("과제", d(18)).memo("A").draft(), EditScope.ONLY_THIS);
            }
            dialog.save.doClick(0);
            assertEquals(d(19), Ui.dateOf(dialog.form.date));
            dialog.form.start.setValue("10:00");
            insert = true;
            dialog.save.doClick(0);
            Task now = data.getBook().getTasks().stream().filter(x -> x.getTitle().equals("과제")).findFirst().orElseThrow();
            saved.add(now.getDate().getDayOfMonth() + " " + now.getStartTime() + " " + now.getMemo());
        }
        assertEquals(List.of("19 10:00 A", "19 10:00 "), saved);
        assertEquals(List.of("16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?", "16:00~16:30 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** 창 몸을 좋은 크기에 놓은 뒤 t.panel 좌표로 부품 자리를 돌려준다. */
    private static Rectangle boundsOf(TaskDialog t, JComponent c) {
        return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), t.panel);
    }

    @Test
    void eTdlg7Body() {
        TaskDialog add = open(null);
        Snap.layOut(add.panel, add.panel.getPreferredSize().width, add.panel.getPreferredSize().height);
        Rectangle addForm = boundsOf(add, add.form.panel);
        Rectangle addCancel = boundsOf(add, add.cancel);
        Rectangle addSave = boundsOf(add, add.save);
        assertEquals(new Rectangle(0, 0, add.panel.getWidth(), addForm.height), addForm);
        assertEquals(List.of(34, 34, 48, 48), List.of(addCancel.height, addSave.height, addCancel.width, addSave.width));
        assertEquals(List.of(addForm.height + 5, addForm.height + 5, addCancel.x + addCancel.width + 5, add.panel.getWidth() - 5),
                List.of(addCancel.y, addSave.y, addSave.x, addSave.x + addSave.width));
        assertEquals(addForm.height + addSave.height + 10, add.panel.getHeight());
        assertNull(add.delete);

        Task t = task("보고서", d(16)).task();
        TaskDialog edit = open(t, t);
        Snap.layOut(edit.panel, edit.panel.getPreferredSize().width, edit.panel.getPreferredSize().height);
        Rectangle editForm = boundsOf(edit, edit.form.panel);
        Rectangle editCancel = boundsOf(edit, edit.cancel);
        Rectangle editSave = boundsOf(edit, edit.save);
        Rectangle editDel = boundsOf(edit, edit.delete);
        assertEquals(new Rectangle(0, 0, edit.panel.getWidth(), editForm.height), editForm);
        assertEquals(new Rectangle(4, editForm.height, 48, 34), editDel);
        assertEquals(List.of(editForm.height + 5, editForm.height + 5, editCancel.x + editCancel.width + 5, edit.panel.getWidth() - 5),
                List.of(editCancel.y, editSave.y, editSave.x, editSave.x + editSave.width));
        assertEquals(editForm.height + editSave.height + 10, edit.panel.getHeight());
        assertEquals(add.panel.getWidth(), edit.panel.getWidth());
        assertEquals(add.panel.getHeight() - 15, edit.panel.getHeight());
        assertSame(add.panel, add.content());
    }

    @Test
    void eTdlg2Buttons() {
        assertNull(open(null).delete);
        Task t = task("과제", d(16)).task();
        TaskDialog edit = open(t, t);
        Snap.layOut(edit.panel, 700, 600);
        int del = SwingUtilities.convertPoint(edit.delete, 0, 0, edit.panel).x;
        assertEquals(List.of(true, true, "삭제"), List.of(del < 20, del + edit.delete.getWidth() < 300, edit.delete.getText()));
        int cancel = SwingUtilities.convertPoint(edit.cancel, 0, 0, edit.panel).x;
        int save = SwingUtilities.convertPoint(edit.save, 0, 0, edit.panel).x;
        assertEquals(List.of(true, true), List.of(cancel + edit.cancel.getWidth() < save, save + edit.save.getWidth() > 680));
        assertEquals(List.of("취소", "저장"), List.of(edit.cancel.getText(), edit.save.getText()));
        edit.cancel.doClick();
        assertEquals(1, closed);
    }

    @Test
    void eTdlg3EnterAndEsc() {
        TaskDialog add = open(null);
        JRootPane root = new JRootPane();
        add.into(root);
        assertEquals(List.of(true, true), List.of(root.getContentPane() == add.panel, root.getDefaultButton() == add.save));
        root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
        assertEquals(1, closed);
        focus(add.form.title);
        assertEquals(List.of(false, false, true), List.of(press(add.form.title, KeyEvent.VK_ENTER),
                press(add.form.title, KeyEvent.VK_ESCAPE), press(add.form.memo, KeyEvent.VK_ENTER)));
        assertEquals("\n", add.form.memo.getText());
    }

    @Test
    void eTdlg9EditedFieldTakesKeys() {
        TaskForm f = open(null).form;
        JFormattedTextField date = field(f.date);
        focus(date);
        assertEquals(List.of(false, false), List.of(press(date, KeyEvent.VK_ENTER), press(date, KeyEvent.VK_ESCAPE)));
        date.setText("2026-11-20 (금)");
        assertEquals(List.of(true, d(20)), List.of(press(date, KeyEvent.VK_ENTER), Ui.dateOf(f.date)));
        date.setText("2026-11-21 (토)");
        assertEquals(List.of(true, "2026-11-20 (금)"), List.of(press(date, KeyEvent.VK_ESCAPE), date.getText()));
    }

    @Test
    void tDef23AppForm() {
        TaskForm f = TaskDialog.form(Apps.data(NOW), Apps.clock("2026-11-17T14:12"), null, d(17));
        assertEquals(List.of(LocalDateTime.of(2026, 11, 17, 14, 12), "14:15"), List.of(f.clock.get(), f.start.getValue()));
    }

    @Test
    void eTdlg10SeriesCopy() {
        Task copy = weekly(11, 23);
        TaskForm f = TaskDialog.form(data, Apps.clock(NOW), copy, null);
        assertEquals(List.of("요일", d(12, 28), false), List.of(f.repeat.getSelectedItem(), Ui.dateOf(f.repeatEnd), f.repeat.isEnabled()));
    }

    @Test
    void tOvl1Window() {
        TaskDialog add = open(null, task("자소서 초안", d(16)).at("14:00").minutes(60).task());
        add.form.title.setText("면접 준비");
        add.form.timed.doClick();
        add.form.start.setValue("14:30");
        add.form.minutes.setValue(60);
        add.save.doClick();
        assertEquals(List.of(0, 1), List.of(closed, data.getBook().getTasks().size()));
        insert = true;
        add.save.doClick();
        assertEquals(List.of(1, 2), List.of(closed, data.getBook().getTasks().size()));
        assertEquals(List.of("14:00~15:00 '자소서 초안'과 30분 겹쳐요. 그래도 넣을까요?"), asked.subList(0, 1));
    }

    @Test
    void tSave3Window() {
        TaskDialog add = open(null);
        store.failing = true;
        add.form.title.setText("과제");
        add.save.doClick();
        assertEquals(List.of(0, 0, "과제"), List.of(closed, data.getBook().getTasks().size(), add.form.title.getText()));
        assertEquals(List.of("일정 추가 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        store.failing = false;
        add.save.doClick();
        assertEquals(List.of(1, List.of("과제")), List.of(closed, titles()));
    }

    @Test
    void eTdlg4InvalidStays() {
        TaskDialog add = open(null, task("자소서 초안", d(16)).at("14:00").minutes(60).task());
        add.form.timed.doClick();
        add.form.start.setValue("14:30");
        add.save.doClick();
        assertEquals(List.of(0, 0, "제목을 써 주세요"), List.of(closed, asked.size(), add.form.error("제목")));
        assertEquals(List.of(0, 1), List.of(store.saves, data.getBook().getTasks().size()));
    }

    @Test
    void tType13And14SaveButton() {
        TaskDialog add = open(null);
        add.form.title.setText("과제");
        try (Input.Focus focus = Input.focus()) {
            field(add.form.minutes).setText("30abc");
            for (int i = 0; i < 2; i++) {
                add.save.getModel().setArmed(true);
                add.save.getModel().setPressed(true);
                leave(focus, add.form.minutes, add.save);
                add.save.getModel().setPressed(false);
                assertEquals(i, closed);
            }
        }
        assertEquals(30, data.getBook().getTasks().get(0).getDurationMinutes());
    }

    @Test
    void eTdlg5ScopeCancelStays() {
        Task copy = weekly(11, 23);
        TaskDialog edit = dialog(copy);
        edit.form.title.setText("보강");
        edit.save.doClick();
        assertEquals(List.of(0, List.of("범위"), 0), List.of(closed, asked, store.saves));
        scope = EditScope.ONLY_THIS;
        edit.save.doClick();
        assertEquals(1, closed);
        assertEquals(List.of("대학수학", "보강", "대학수학"), titles().subList(0, 3));
    }

    @Test
    void eTdlg6DeleteButton() {
        Task t = task("과제", d(16)).task();
        TaskDialog edit = open(t, t);
        edit.delete.doClick();
        assertEquals(List.of(0, List.of("삭제"), 1), List.of(closed, asked, data.getBook().getTasks().size()));
        answer = 0;
        edit.delete.doClick();
        assertEquals(List.of(1, 0), List.of(closed, data.getBook().getTasks().size()));
        Task copy = weekly(12, 7);
        answer = 1;
        dialog(copy).delete.doClick();
        assertEquals(List.of(2, 3), List.of(closed, data.getBook().getTasks().size()));
    }

    /** 수정 창의 확인도 다른 앱이 끝낸 것을 본다(D-145). */
    @Test
    void eTdlg6DeleteSeesLatest() {
        Task t = task("과제", d(16)).task();
        TaskDialog edit = open(t, t);
        store.other = () -> t.finish(d(16), 0, 0, null);
        edit.confirm = pane -> {
            asked.add(PaneText.changed(pane));
            return -1;
        };
        edit.delete.doClick();
        assertEquals(List.of("'과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요?"), asked);
    }

    @Test
    void eTdlg8DeleteFailStays() {
        Task t = task("과제", d(16)).task();
        TaskDialog edit = open(t, t);
        store.failing = true;
        answer = 0;
        edit.delete.doClick();
        assertEquals(List.of(0, List.of("과제")), List.of(closed, titles()));
        assertEquals(List.of("일정 삭제 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        store.failing = false;
        edit.form.title.setText("보고서");
        edit.save.doClick();
        assertEquals(List.of(1, List.of("보고서")), List.of(closed, titles()));
    }
}
