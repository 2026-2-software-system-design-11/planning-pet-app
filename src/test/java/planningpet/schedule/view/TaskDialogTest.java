package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;
import static planningpet.schedule.view.TypedFieldTest.field;

import java.awt.HeadlessException;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;

/** 일정 입력 창의 몸과 저장, 삭제 단추. 번호는 docs/porting/task-dialog.md S4l 2절. 지금은 11-16 10:00이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class TaskDialogTest {
    private static final String NOW = "2026-11-16T10:00";
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private AppData data;
    private int closed;

    /** 일정 have가 있는 앱에서 editing의 창(null이면 11-16 추가 창)을 연다. */
    private TaskDialog open(Task editing, Task... have) {
        data = Apps.data(NOW, have);
        return dialog(editing);
    }

    private TaskDialog dialog(Task editing) {
        TaskController tasks = new TaskController(data, new AppController(data, store, errors::add));
        TaskDialog dialog = new TaskDialog(data, Apps.clock(NOW), tasks, editing, d(16));
        dialog.close = () -> closed++;
        return dialog;
    }

    /** "대학수학" 11-16(월)부터 12-28까지 월요일 10:30, 75분의 사본 7개를 넣고 day 사본을 돌려준다. */
    private Task weekly(int month, int day) {
        data = Apps.data(NOW);
        data.getBook().add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75)
                .series(null, Repeat.weekly(DayOfWeek.MONDAY)).until(d(12, 28)).draft());
        return data.getBook().getTasks().stream().filter(t -> t.getDate().equals(d(month, day))).findFirst().orElseThrow();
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
        assertThrows(HeadlessException.class, () -> add.dialog(null));
    }

    @Test
    void eTdlg2Buttons() {
        TaskDialog add = open(null);
        Snap.layOut(add.panel, 700, 600);
        int cancel = SwingUtilities.convertPoint(add.cancel, 0, 0, add.panel).x;
        int save = SwingUtilities.convertPoint(add.save, 0, 0, add.panel).x;
        assertEquals(List.of(true, true), List.of(cancel + add.cancel.getWidth() < save, save + add.save.getWidth() > 680));
        assertEquals(List.of("취소", "저장"), List.of(add.cancel.getText(), add.save.getText()));
        add.cancel.doClick();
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
}
