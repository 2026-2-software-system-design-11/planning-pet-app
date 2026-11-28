package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.SpinnerListModel;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Typed;

/** 칸 아래 글. 번호는 docs/porting/typed.md C1c 2절. 칸은 걸리는 시간 30분과 시작 시각 00:00, 고른 날은 11-18이다. */
class TypedFieldTest {
    private final JSpinner minutes = Ui.minutes(30);
    private final JSpinner start = new JSpinner(new SpinnerListModel(Times.values()));
    private int layouts;
    private final TypedField typedMinutes = new TypedField(minutes, Typed::minutes, m -> m, () -> layouts++);
    private final TypedField typedStart = new TypedField(start, x -> Typed.start(x, LocalDate.of(2026, 11, 18), null),
            Times::value, () -> layouts++);

    /** 칸 글을 바꾸고 칸을 벗어날 때처럼 확정한다. 받지 않으면 false다. */
    private static boolean type(JSpinner s, String text) {
        JFormattedTextField f = ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
        f.setText(text);
        try {
            f.commitEdit();
            return true;
        } catch (ParseException e) {
            return false;
        }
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
        ((JSpinner.DefaultEditor) minutes.getEditor()).getTextField().setText("2");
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
}
