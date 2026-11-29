package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.SpinnerListModel;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Input;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Typed;

/**
 * 칸 아래 글, 채워 보이기, 친 채 저장 막기. 번호는 docs/porting/typed.md C1c, C1d 2절. 칸은 걸리는 시간 30분과
 * 시작 시각 00:00, 고른 날은 11-18이다. 저장 단추는 빈 단추이고 누르면 두 칸의 blocks()를 적는다.
 */
class TypedFieldTest {
    private final List<JSpinner> asked = new ArrayList<>(); // 커서를 달라고 한 칸
    private final JSpinner minutes = spied(Ui.minutes(30));
    private final JSpinner start = spied(new JSpinner(new SpinnerListModel(Times.values())));
    private int layouts;
    private final TypedField typedMinutes = new TypedField(minutes, Typed::minutes, m -> m, () -> layouts++);
    private final TypedField typedStart = new TypedField(start, x -> Typed.start(x, LocalDate.of(2026, 11, 18), null),
            Times::value, () -> layouts++);
    private final JButton save = new JButton();
    private final List<List<Boolean>> saves = new ArrayList<>();

    {
        typedMinutes.saveWith(save);
        typedStart.saveWith(save);
        save.addActionListener(e -> saves.add(List.of(typedMinutes.blocks(), typedStart.blocks())));
    }

    /** 커서를 달라고 하면 asked에 적는 편집기 칸으로 바꾼다. 창이 없으면 requestFocusInWindow가 듣지 않는다. */
    private JSpinner spied(JSpinner s) {
        JSpinner.DefaultEditor e = new JSpinner.DefaultEditor(s);
        JFormattedTextField f = new JFormattedTextField(s.getValue()) {
            @Override
            public boolean requestFocusInWindow() {
                asked.add(s);
                return false;
            }
        };
        f.addPropertyChangeListener(e);
        e.remove(0);
        e.add(f);
        s.setEditor(e);
        return s;
    }

    /** 저장 단추를 누르고 뗀다. from이 있으면 누르는 동안 초점이 그 칸에서 단추로 옮겨 간다. inside가 거짓이면 단추 밖에서 뗀다. */
    private void press(Input.Focus focus, JSpinner from, boolean inside) {
        save.getModel().setArmed(true);
        save.getModel().setPressed(true);
        if (from != null) {
            leave(focus, from, save);
        }
        save.getModel().setArmed(inside);
        save.getModel().setPressed(false);
    }

    /** 초점을 칸에서 to로 옮긴다. 칸은 듣는 이를 부른 뒤 글을 확정하고, 받지 않으면 이전 값으로 되돌린다. */
    private static void leave(Input.Focus focus, JSpinner from, Component to) {
        focus.own(field(from));
        field(from).dispatchEvent(new FocusEvent(field(from), FocusEvent.FOCUS_LOST, false, to));
    }

    /** 칸 글을 바꾸고 칸을 벗어날 때처럼 확정한다. 받지 않으면 false다. */
    private static boolean type(JSpinner s, String text) {
        field(s).setText(text);
        return commit(s);
    }

    private static JFormattedTextField field(JSpinner s) {
        return ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
    }

    /** 칸 글을 칸을 벗어날 때처럼 확정한다. 받지 않으면 false다. */
    private static boolean commit(JSpinner s) {
        try {
            field(s).commitEdit();
            return true;
        } catch (ParseException e) {
            return false;
        }
    }

    /** 칸 글을 모두 고르고 글자를 하나씩 친다. '\b'는 Backspace, '\u007f'는 Delete다. 커서는 이벤트 스레드에서만 글을 따라간다. */
    private static JFormattedTextField keys(JSpinner s, String keys) throws Exception {
        JFormattedTextField f = field(s);
        SwingUtilities.invokeAndWait(() -> {
            f.selectAll();
            for (char c : keys.toCharArray()) {
                String delete = c == '\b' ? DefaultEditorKit.deletePrevCharAction : DefaultEditorKit.deleteNextCharAction;
                if (c == '\b' || c == '\u007f') {
                    f.getActionMap().get(delete).actionPerformed(new ActionEvent(f, ActionEvent.ACTION_PERFORMED, null));
                } else {
                    f.replaceSelection(String.valueOf(c));
                }
            }
        });
        return f;
    }

    /** 칸 글과 골라 둔 자리. */
    private static List<Object> looks(JFormattedTextField f) {
        return List.of(f.getText(), f.getSelectionStart(), f.getSelectionEnd());
    }

    /** 보이는 칸 아래 글. 숨었으면 null이다. */
    private static String shown(TypedField t) {
        return t.notice.isVisible() ? t.notice.getText() : null;
    }

    private static void assertNotice(TypedField t, String text, Color color) {
        assertEquals(text, shown(t));
        assertEquals(color, t.notice.getForeground());
    }

    @Test
    void eTfld1SameTextIsNotRead() {
        JLabel n = typedMinutes.notice;
        assertEquals(List.of(12, JLabel.TOP, false), List.of(n.getFont().getSize(), n.getVerticalAlignment(), n.isVisible()));
        assertTrue(type(minutes, "30"));
        assertTrue(type(start, "00:00"));
        assertFalse(typedMinutes.typed);
        assertFalse(typedStart.typed);
        assertEquals(null, shown(typedMinutes));
        assertEquals(0, layouts);
    }

    @Test
    void eTfld2Accepted() {
        assertTrue(type(minutes, "27"));
        assertEquals(25, minutes.getValue());
        assertNotice(typedMinutes, "5분 단위로 맞췄어요(25분)", Theme.INK_DIM);
        assertTrue(typedMinutes.typed);
        assertTrue(type(start, "09:03"));
        assertEquals("09:05", start.getValue());
        assertNotice(typedStart, "5분 단위로 맞췄어요(09:05)", Theme.INK_DIM);
        assertTrue(type(minutes, "75"));
        assertEquals(75, minutes.getValue());
        assertEquals(null, shown(typedMinutes));
    }

    @Test
    void eTfld3Rejected() {
        assertFalse(type(minutes, "30abc"));
        assertEquals(30, minutes.getValue());
        assertNotice(typedMinutes, Typed.MINUTES_BAD, Theme.SUNDAY);
        assertTrue(typedMinutes.typed);
        assertFalse(type(start, "25:00"));
        assertEquals("00:00", start.getValue());
        assertNotice(typedStart, Typed.START_BAD, Theme.SUNDAY);
    }

    @Test
    void eTfld4BlankGoesBack() {
        assertTrue(type(minutes, ""));
        assertEquals(30, minutes.getValue());
        assertEquals(null, shown(typedMinutes));
        assertTrue(type(minutes, "27"));
        assertTrue(type(minutes, ""));
        assertEquals(25, minutes.getValue());
        assertNotice(typedMinutes, "5분 단위로 맞췄어요(25분)", Theme.INK_DIM);
        assertTrue(type(start, "밤 4시"));
        assertTrue(type(start, " "));
        assertEquals("04:00", start.getValue());
        assertNotice(typedStart, "19일(목) 04:00으로 읽었어요", Theme.INK_DIM);
        assertEquals(1, typedStart.days("04:00"));
        assertFalse(type(minutes, "30abc"));
        assertTrue(type(minutes, ""));
        assertEquals(25, minutes.getValue());
        assertEquals(null, shown(typedMinutes));
        assertFalse(type(start, "abc"));
        assertTrue(type(start, ""));
        assertEquals(List.of("04:00", 0), List.of(start.getValue(), typedStart.days("04:00")));
        assertEquals(null, shown(typedStart));
    }

    @Test
    void eTfld5NoticeGoes() {
        assertTrue(type(minutes, "27"));
        assertTrue(type(start, "09:03"));
        assertNotice(typedMinutes, "5분 단위로 맞췄어요(25분)", Theme.INK_DIM);
        field(minutes).setText("2");
        assertEquals(null, shown(typedMinutes));
        assertTrue(type(minutes, "27"));
        minutes.setValue(30);
        assertEquals(null, shown(typedMinutes));
        assertTrue(type(minutes, ""));
        assertEquals(null, shown(typedMinutes));
        assertNotice(typedStart, "5분 단위로 맞췄어요(09:05)", Theme.INK_DIM);
        typedStart.clear();
        assertEquals(null, shown(typedStart));
        assertTrue(type(start, ""));
        assertEquals(null, shown(typedStart));
    }

    @Test
    void eTfld6DaysOnlyForLastRead() {
        assertTrue(type(start, "밤 4시"));
        assertEquals(List.of(1, 0), List.of(typedStart.days("04:00"), typedStart.days("05:00")));
        start.setValue("04:05");
        start.setValue("04:00");
        assertEquals(0, typedStart.days("04:00"));
        assertTrue(type(start, "밤 4시"));
        typedStart.clear();
        assertEquals(0, typedStart.days("04:00"));
        assertTrue(type(start, "밤 4시"));
        assertTrue(type(start, "09:00"));
        assertEquals(0, typedStart.days("04:00"));
    }

    @Test
    void eTfld7Wrap() {
        String plain = "하루는 새벽 4시에 끝나서 03:55(다음 날)로 맞췄어요";
        assertTrue(type(start, "04:10(다음 날)"));
        assertEquals(plain, typedStart.notice.getText());
        assertEquals(1, layouts);
        typedStart.wrap = () -> 120;
        typedStart.refold();
        assertEquals(Ui.wrap(plain, typedStart.notice, 120), typedStart.notice.getText());
        assertTrue(typedStart.notice.getText().contains("<br>"));
        assertEquals(2, layouts);
    }

    @Test
    void eTfld8Fill() throws Exception {
        assertEquals(List.of("14:00", 2, 5), looks(keys(start, "14")));
        assertEquals(List.of("13:00", 1, 5), looks(keys(start, "1")));
        assertTrue(commit(start));
        assertEquals("13:00", start.getValue());
    }

    @Test
    void eTfld9NextKeyFollowsTyped() throws Exception {
        assertEquals(List.of("14:00", 1, 5), looks(keys(start, "2")));
        assertEquals(List.of("21:00", 2, 5), looks(keys(start, "21")));
        assertTrue(commit(start));
        assertEquals("21:00", start.getValue());
    }

    @Test
    void eTfld10Delete() throws Exception {
        assertEquals(List.of("17:00", 1, 5), looks(keys(start, "2\b5")));
        assertTrue(commit(start));
        assertEquals("17:00", start.getValue());
        assertEquals(List.of("13:00", 1, 5), looks(keys(start, "14\b")));
        assertEquals(List.of("13:00", 1, 5), looks(keys(start, "14\u007f")));
        assertEquals(List.of("", 0, 0), looks(keys(start, "0\b")));
    }

    @Test
    void eTfld11MinutesDoNotFill() throws Exception {
        assertEquals(List.of("4", 1, 1), looks(keys(minutes, "4")));
        assertEquals(List.of("45", 2, 2), looks(keys(minutes, "45")));
        assertTrue(commit(minutes));
        assertEquals(45, minutes.getValue());
    }

    @Test
    void tType13TypedSaveIsBlocked() {
        try (Input.Focus focus = Input.focus()) {
            field(minutes).setText("30abc");
            press(focus, null, true);
            assertEquals(List.of(List.of(true, false)), saves);
            assertNotice(typedMinutes, Typed.MINUTES_BAD, Theme.SUNDAY);
            field(minutes).setText("30");
            field(start).setText("25:00");
            press(focus, start, true);
            assertEquals("00:00", field(start).getText());
            field(start).setText("abc");
            press(focus, null, true);
            assertEquals(List.of(List.of(false, true), List.of(false, true)), saves.subList(1, 3));
            assertNotice(typedStart, Typed.START_BAD, Theme.SUNDAY);
            assertEquals(List.of(minutes, start, start), asked);
            field(minutes).setText("");
            field(start).setText(" ");
            press(focus, minutes, true);
            assertEquals(List.of(false, false), saves.get(3));
            assertEquals(List.of(30, "00:00"), List.of(minutes.getValue(), start.getValue()));
        }
    }

    @Test
    void tType14SaveAfterRedNotice() {
        try (Input.Focus focus = Input.focus()) {
            field(minutes).setText("30abc");
            leave(focus, minutes, new JCheckBox());
            assertNotice(typedMinutes, Typed.MINUTES_BAD, Theme.SUNDAY);
            press(focus, null, true);
            field(minutes).setText("30abc");
            leave(focus, minutes, save);
            press(focus, null, true);
            field(minutes).setText("30abc");
            press(focus, minutes, false);
            press(focus, null, true);
            assertEquals(List.of(List.of(false, false), List.of(false, false), List.of(false, false)), saves);
            field(minutes).setText("30abc");
            press(focus, minutes, true);
            press(focus, minutes, true);
            assertEquals(List.of(List.of(true, false), List.of(false, false)), saves.subList(3, 5));
            assertEquals(List.of(minutes), asked);
            assertEquals(List.of(30, "30"), List.of(minutes.getValue(), field(minutes).getText()));
        }
    }
}
