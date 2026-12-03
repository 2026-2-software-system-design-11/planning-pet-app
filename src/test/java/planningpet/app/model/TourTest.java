package planningpet.app.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;

/** 06 31번 T-TOUR의 날짜 몫(D-153). 첫 실행이고 11-18 10:00에 시작한다. */
class TourTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final AppData data = new AppData(clock);
    private final List<String> errors = new ArrayList<>();
    private boolean failing;
    private final AppController app = new AppController(data, new DataStore() {
        public LoadResult load() { return LoadResult.firstRun(); }
        public void save(AppData d) throws IOException {
            if (failing) {
                throw new IOException("디스크가 찼다");
            }
        }
    }, errors::add);

    private void choose(boolean examples) {
        new PetController(data, app).choose(PetKind.CAT, "보리", examples);
    }

    private boolean onAt(String now) {
        clock.now = LocalDateTime.parse(now);
        return Tour.on(data);
    }

    @Test
    void T_TOUR_1_onTheStartDay() {
        assertFalse(Tour.on(data));
        choose(true);
        assertEquals(LocalDate.of(2026, 11, 18), data.getTourDay());
        assertTrue(onAt("2026-11-18T23:59"));
        assertTrue(onAt("2026-11-19T03:59"));
        assertFalse(onAt("2026-11-19T04:00"));
    }

    /** 자정 뒤 04:00 전에 시작하면 앱 날짜는 전날이고 04:00에 끝난다(D-15). */
    @Test
    void E_TOUR_1_startedBeforeFour() {
        clock.now = LocalDateTime.parse("2026-11-19T03:59");
        choose(true);
        assertTrue(Tour.on(data));
        assertFalse(onAt("2026-11-19T04:00"));
    }

    @Test
    void T_TOUR_1_notWithoutExamples() {
        choose(false);
        assertNull(data.getTourDay());
        assertFalse(Tour.on(data));
    }

    @Test
    void T_TOUR_1_notAfterClear() {
        choose(true);
        TaskController tasks = new TaskController(data, app);
        assertEquals(0, tasks.clearSamples(q -> false));
        assertTrue(Tour.on(data));
        tasks.clearSamples(q -> true);
        assertNull(data.getTourDay());
        assertFalse(Tour.on(data));
    }

    /** 예시를 하나씩 다 지우거나 남은 것을 다 고치면 둘러보는 중이 아니다(S515, S516). */
    @Test
    void T_TOUR_4_noUneditedSample() {
        choose(true);
        TaskBook book = data.getBook();
        Task last = book.getTasks().stream().filter(t -> t.getTitle().equals("토익 단어")).findFirst().orElseThrow();
        List.copyOf(book.getTasks()).stream().filter(t -> t != last)
                .forEach(t -> book.delete(t, DeleteScope.ONLY_THIS));
        assertTrue(Tour.on(data));
        book.update(last, task("내 단어", d(18)).minutes(30).draft(), EditScope.ONLY_THIS);
        assertFalse(Tour.on(data));
        book.delete(last, DeleteScope.ONLY_THIS);
        assertFalse(Tour.on(data));
    }

    /** 저장에 실패하면 시작한 날도 함께 되돌아간다(06 22번). */
    @Test
    void E_TOUR_2_saveFails() {
        failing = true;
        choose(true);
        assertNull(data.getTourDay());
        failing = false;
        choose(true);
        failing = true;
        new TaskController(data, app).clearSamples(q -> true);
        assertTrue(Tour.on(data));
        assertEquals(2, errors.size());
    }
}
