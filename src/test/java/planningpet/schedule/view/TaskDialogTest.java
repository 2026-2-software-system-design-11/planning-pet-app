package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;

/** 일정 입력 창의 몸과 저장, 삭제 단추. 번호는 docs/porting/task-dialog.md S4l 2절. 지금은 11-16 10:00이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class TaskDialogTest {
    private static final String NOW = "2026-11-16T10:00";
    private AppData data;

    /** "대학수학" 11-16(월)부터 12-28까지 월요일 10:30, 75분의 사본 7개를 넣고 day 사본을 돌려준다. */
    private Task weekly(int month, int day) {
        data = Apps.data(NOW);
        data.getBook().add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75)
                .series(null, Repeat.weekly(DayOfWeek.MONDAY)).until(d(12, 28)).draft());
        return data.getBook().getTasks().stream().filter(t -> t.getDate().equals(d(month, day))).findFirst().orElseThrow();
    }

    @Test
    void eTdlg1Title() {
        assertEquals(List.of("일정 추가", "일정 수정"), List.of(TaskDialog.title(null), TaskDialog.title(task("과제", d(16)).task())));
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
