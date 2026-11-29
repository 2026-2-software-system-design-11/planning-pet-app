package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 06 3번, 22번의 controller 몫과 docs/porting/task-dialog.md S4d 2절의 경계. 지금은 11-16 10:00이다. */
class TaskControllerTest {
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final List<String> asked = new ArrayList<>();
    private AppData data;
    private AppController app;
    private TaskController tasks;
    private int heard;

    /** 일정 have가 있는 앱을 연다. */
    private void open(Task... have) {
        data = Apps.data("2026-11-16T10:00", have);
        app = new AppController(data, store, errors::add);
        tasks = new TaskController(data, app);
        data.onChange(() -> heard++);
    }

    /** 겹침 물음 글을 적고 insert로 답한다(넣기면 참). */
    private Predicate<Overlap> answer(boolean insert) {
        return o -> {
            asked.add(o.question());
            return insert;
        };
    }

    /** "면접 준비" 11-16 at, 60분. */
    private static TaskDraft interview(String at) {
        return task("면접 준비", d(16)).at(at).minutes(60).draft();
    }

    @Test
    void T_OVL_1_asksThenCancelsOrAdds() {
        open(task("자소서 초안", d(16)).at("14:00").minutes(60).task());
        assertFalse(tasks.add(interview("14:30"), answer(false)));
        assertEquals(List.of("14:00~15:00 '자소서 초안'과 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(1, data.getBook().getTasks().size());
        assertEquals(0, store.saves);
        assertEquals(0, heard);
        assertTrue(tasks.add(interview("14:30"), answer(true)));
        assertEquals(2, asked.size());
        assertEquals(2, data.getBook().getTasks().size());
    }
}
