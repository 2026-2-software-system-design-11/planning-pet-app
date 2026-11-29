package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.view.TypedFieldTest.field;
import static planningpet.schedule.view.TypedFieldTest.leave;
import static planningpet.schedule.view.TypedFieldTest.type;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.common.view.Input;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.model.Typed;

/**
 * 일정 입력 창의 쳐 넣기: "밤 4시"로 날짜 칸 옮기기와 되돌리기, 30분 안내 숨기기, 친 채 저장 막기, 칸 아래 글의 폭. 번호는
 * docs/porting/typed.md C1e 2절. 앱의 오늘은 11-17(화) 10:07이고 글꼴은 Pretendard다.
 */
@ExtendWith(ThemeOn.class)
class TaskFormTypedTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 17, 10, 7);

    /** 11-17 추가 창. timed면 시작 시각 "정하기"를 켠다. */
    private static TaskForm form(boolean timed) {
        TaskForm f = new TaskForm(d(17), NOW, DayOfWeek.MONDAY);
        if (timed) {
            f.timed.doClick();
        }
        return f;
    }

    /** 보이는 칸 아래 글. 숨었으면 null이다. */
    private static String shown(JLabel notice) {
        return notice.isVisible() ? notice.getText() : null;
    }

    /** 창에 놓인 것처럼 판을 선호 크기로 배치한다. */
    private static void layOut(TaskForm f) {
        f.panel.setSize(f.panel.getPreferredSize());
        f.panel.doLayout();
    }

    @Test
    void eForm17NightMovesDate() {
        TaskForm f = form(true);
        assertTrue(type(f.start, "밤 4시"));
        assertEquals(List.of("04:00", d(18)), List.of(f.start.getValue(), Ui.dateOf(f.date)));
        assertEquals("18일(수) 04:00으로 읽었어요", shown(f.startNotice));
        assertEquals(Theme.INK_DIM, f.startNotice.getForeground());
        assertEquals(List.of(d(18), false), List.of(f.draft().date(), f.draft().nextDay()));
    }

    @Test
    void eForm18RetypeKeepsFirstMove() {
        TaskForm f = form(true);
        assertTrue(type(f.start, "밤 4시"));
        assertTrue(type(f.start, "밤 5시"));
        assertEquals(List.of("05:00", d(18)), List.of(f.start.getValue(), Ui.dateOf(f.date)));
        assertEquals("18일(수) 05:00으로 읽었어요", shown(f.startNotice));
    }

    @Test
    void eForm19OtherStartGoesBack() {
        TaskForm f = form(true);
        assertTrue(type(f.start, "밤 4시"));
        assertTrue(type(f.start, "09:00"));
        assertEquals(List.of("09:00", d(17)), List.of(f.start.getValue(), Ui.dateOf(f.date)));
        assertNull(shown(f.startNotice));
        assertTrue(type(f.start, "밤 4시"));
        f.start.setValue("04:05");
        assertEquals(d(17), Ui.dateOf(f.date));
        assertNull(shown(f.startNotice));
    }

    @Test
    void eForm20TimedOffGoesBack() {
        TaskForm f = form(true);
        assertTrue(type(f.start, "밤 4시"));
        f.timed.doClick();
        assertEquals(d(17), Ui.dateOf(f.date));
        assertNull(shown(f.startNotice));
        f.timed.doClick();
        assertTrue(type(f.start, "밤 4시"));
        f.period.doClick();
        assertEquals(List.of(false, d(17)), List.of(f.timed.isSelected(), Ui.dateOf(f.date)));
        assertNull(shown(f.startNotice));
    }

    @Test
    void eForm21HandPickedDateStays() {
        TaskForm f = form(true);
        assertTrue(type(f.start, "밤 4시"));
        Ui.setDate(f.date, d(19));
        Ui.setDate(f.date, d(18));
        f.timed.doClick();
        assertEquals(d(18), Ui.dateOf(f.date));
        f.timed.doClick();
        f.start.setValue("09:00");
        assertEquals(d(18), Ui.dateOf(f.date));
    }

    @Test
    void eForm22ThirtyHintHidesAfterTyping() {
        TaskForm f = form(false);
        assertTrue(type(f.minutes, "30"));
        assertTrue(f.minutesHint.isVisible());
        assertTrue(type(f.minutes, "27"));
        assertTrue(type(f.minutes, "30"));
        assertEquals(30, f.minutes.getValue());
        assertFalse(f.minutesHint.isVisible());
    }

    @Test
    void eForm23PeriodEditStartIsNotRead() {
        TaskForm f = new TaskForm(Tasks.task("과제", d(17)).period(d(17), d(20)).task(), NOW, DayOfWeek.MONDAY);
        assertEquals(List.of(false, false, false), List.of(f.timed.isSelected(), f.start.isEnabled(), field(f.start).isEnabled()));
        field(f.start).setText("abc");
        assertFalse(f.blocked());
        assertNull(shown(f.startNotice));
    }

    @Test
    void tType13FormChecksFieldsInOrder() {
        TaskForm f = form(true);
        field(f.start).setText("25:00");
        field(f.minutes).setText("30abc");
        assertTrue(f.blocked());
        assertEquals(List.of(Typed.START_BAD, Theme.SUNDAY), List.of(shown(f.startNotice), f.startNotice.getForeground()));
        assertNull(shown(f.minutesNotice));
        f.timed.doClick();
        assertTrue(f.blocked());
        assertEquals(Typed.MINUTES_BAD, shown(f.minutesNotice));
        field(f.minutes).setText("");
        assertFalse(f.blocked());
        assertEquals(30, f.draft().durationMinutes());
    }

    @Test
    void tType13And14SaveButton() {
        TaskForm f = form(false);
        JButton save = new JButton();
        f.saveWith(save);
        List<Boolean> saves = new ArrayList<>();
        save.addActionListener(e -> saves.add(f.blocked()));
        try (Input.Focus focus = Input.focus()) {
            for (int i = 0; i < 2; i++) {
                if (i == 0) {
                    field(f.minutes).setText("30abc");
                }
                save.getModel().setArmed(true);
                save.getModel().setPressed(true);
                leave(focus, f.minutes, save);
                save.getModel().setPressed(false);
            }
            field(f.minutes).setText("30abc");
            leave(focus, f.minutes, f.title);
            assertEquals(Typed.MINUTES_BAD, shown(f.minutesNotice));
            assertFalse(f.blocked());
        }
        assertEquals(List.of(true, false), saves);
        assertEquals(List.of(30, "30"), List.of(f.minutes.getValue(), field(f.minutes).getText()));
    }

    @Test
    void tType15RedNoticeOneLineInTitleWidth() {
        for (String[] c : new String[][] {{"25:00", Typed.START_BAD}, {"30abc", Typed.MINUTES_BAD}}) {
            TaskForm f = form(true);
            layOut(f);
            int wide = f.panel.getPreferredSize().width;
            JSpinner s = c[0].equals("25:00") ? f.start : f.minutes;
            JLabel n = s == f.start ? f.startNotice : f.minutesNotice;
            assertFalse(type(s, c[0]));
            assertEquals(c[1], n.getText());
            assertTrue(n.getFontMetrics(n.getFont()).stringWidth(c[1]) <= f.title.getWidth(), c[1]);
            assertEquals(wide, f.panel.getPreferredSize().width);
        }
    }

    @Test
    void eForm24LongDimNoticeKeepsWidth() {
        for (String[] c : new String[][] {{"04:10(다음 날)", "하루는 새벽 4시에 끝나서 03:55(다음 날)로 맞췄어요"},
            {"오전 12시", "오전 12시는 밤 자정, 00:00(다음 날)로 읽었어요"}}) {
            TaskForm f = form(true);
            layOut(f);
            int wide = f.panel.getPreferredSize().width;
            assertTrue(type(f.start, c[0]));
            assertEquals(c[1], f.startNotice.getText());
            assertTrue(f.startNotice.getFontMetrics(f.startNotice.getFont()).stringWidth(c[1]) <= f.title.getPreferredSize().width);
            assertEquals(wide, f.panel.getPreferredSize().width);
        }
    }
}
