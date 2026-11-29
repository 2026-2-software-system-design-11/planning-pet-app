package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.view.TypedFieldTest.field;
import static planningpet.schedule.view.TypedFieldTest.type;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
}
