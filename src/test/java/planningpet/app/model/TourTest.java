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
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.controller.TourController;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.shop.model.ItemId;
import planningpet.usage.MemoryUsageLog;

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
        assertEquals(Change.none(), tasks.clearSamples(q -> false));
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

    /** 예시로 둘러보기를 시작해 새 할 일 "빵 사기"를 끝낸 상태. 그날 보상을 상한까지 받았다. */
    private Task breadDone() {
        choose(true);
        Task bread = data.getBook().add(task("빵 사기", d(18)).draft()).get(0);
        new RewardController(data, app).complete(bread);
        data.setRewardCount(d(18), 20);
        return bread;
    }

    private boolean startOver() {
        return new TourController(data, app).startOver();
    }

    /** 새로 넣고 끝낸 일정은 끝낸 채 남고, 체크를 풀고 다시 체크하면 10P를 받는다(S498). */
    @Test
    void T_TOUR_5_doneTaskPaysAgain() {
        Task bread = breadDone();
        Task edited = Examples.samples(data).stream().filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow();
        data.getBook().update(edited, task("내 자소서", d(18)).draft(), EditScope.ONLY_THIS);
        assertTrue(Examples.edited(data, edited));
        assertTrue(startOver());
        assertEquals(List.of(bread), data.getBook().getTasks());
        assertEquals(List.of(true, 0, List.of(), List.of()),
                List.of(bread.isDone(), data.getPoints(), data.getBook().rewardHistory(), data.getPets()));
        choose(false);
        RewardController reward = new RewardController(data, app);
        reward.uncomplete(bread);
        assertEquals(0, data.getPoints());
        reward.complete(bread);
        assertEquals(List.of(10, 10), List.of(data.getPoints(), data.activePet().getExp()));
    }

    /** 저장에 실패하면 둘러보던 값 그대로이고 글 하나를 알린다(S521). */
    @Test
    void T_TOUR_6_saveFails() {
        breadDone();
        List<Object> before = Filled.values(data);
        failing = true;
        assertFalse(startOver());
        assertEquals(before, Filled.values(data));
        assertEquals(List.of("처음부터 시작하기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** 물음 창이 떠 있는 사이 날이 바뀌어도 처음부터 시작한다(S523). */
    @Test
    void E_TOUR_3_dayChangedWhileAsked() {
        breadDone();
        clock.now = LocalDateTime.parse("2026-11-19T04:01");
        assertTrue(startOver());
        assertEquals(List.of(), data.getPets());
    }

    /** 다른 앱이 예시를 지웠거나(S536) 먼저 처음부터 시작했으면 아무것도 바꾸지 않는다. */
    @Test
    void E_TOUR_4_nothingToEnd() {
        breadDone();
        new TaskController(data, app).clearSamples(q -> true);
        List<Object> cleared = Filled.values(data);
        assertFalse(startOver());
        assertEquals(cleared, Filled.values(data));
        data.setTourDay(d(18));
        assertTrue(startOver());
        List<Object> over = Filled.values(data);
        assertFalse(startOver());
        assertEquals(over, Filled.values(data));
    }

    private String question() {
        return Tour.question(data);
    }

    /** 창의 글(S494, S508, S509, S510, S512, S513). 예시는 "보리"라는 고양이로 시작했다. */
    @Test
    void T_TOUR_10_question() {
        choose(true);
        assertEquals("처음부터 시작하면 예시와 보리가 사라져요.", question());
        Task essay = data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow();
        data.getBook().update(essay, task("내 자소서", d(18)).draft(), EditScope.ONLY_THIS);
        data.getBook().add(task("빵 사기", d(18)).draft());
        data.getBook().add(task("우유 사기", d(18)).draft());
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리가 사라져요. 새로 넣은 일정 2개는 그대로 남아요.", question());
        data.setPoints(-10);
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리가 사라져요. 새로 넣은 일정 2개는 그대로 남아요.", question());
        data.setPoints(20);
        data.addPet(new PetState(PetKind.DOG, "콩"));
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리, 콩, 20P가 사라져요. 새로 넣은 일정 2개는 그대로 남아요.", question());
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리, 콩, 20P, 산 물건 1개가 사라져요. 새로 넣은 일정 2개는 그대로 남아요.",
                question());
        data.setPoints(0);
        data.setOwnedItems(Set.of());
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리, 콩이 사라져요. 새로 넣은 일정 2개는 그대로 남아요.", question());
    }

    /** 반복 일정은 하나로 센다(S514). 고친 예시도 같다. */
    @Test
    void T_TOUR_10_seriesIsOne() {
        choose(true);
        data.getBook().add(task("운동", d(18)).series(null, Repeat.DAILY).until(d(29)).draft());
        assertEquals(21 + 12, data.getBook().getTasks().size());
        Task lecture = data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("자료구조")).findFirst().orElseThrow();
        data.getBook().update(lecture, task("내 수업", lecture.getDate()).kind(Kind.FIXED).at("09:00").minutes(75).draft(),
                EditScope.THIS_AND_AFTER);
        assertEquals("처음부터 시작하면 예시와 고친 예시 1개, 보리가 사라져요. 새로 넣은 일정 1개는 그대로 남아요.", question());
    }

    @Test
    void T_TOUR_10_keepButton() {
        new PetController(data, app).choose(PetKind.DOG, "콩", true);
        assertEquals("예시만 지우고 콩과 계속하기", Tour.keep(data));
        data.addPet(new PetState(PetKind.CAT, "초코"));
        assertEquals("예시만 지우고 계속하기", Tour.keep(data));
    }

    /** 물은 글과 부른 예시 지우기. 답은 answer다. */
    private List<String> end(int answer) {
        List<String> got = new ArrayList<>();
        new TourController(data, app).end((question, keep) -> {
            got.add(question + " / " + keep);
            return answer;
        }, () -> got.add("예시만 지우기"));
        return got;
    }

    /** 창의 답과, 저장된 처음부터 시작하기에서 사라진 것의 수를 기록한다(#790). */
    @Test
    void eventsOfEnd() {
        breadDone();
        data.setOwnedItems(Set.of(ItemId.values()[0]));
        data.setAttendDays(Set.of(d(17), d(18)));
        MemoryUsageLog log = MemoryUsageLog.on(data, clock);
        for (int button : new int[] {2, -1, 1}) {
            end(button);
        }
        failing = true;
        end(0);
        assertEquals(List.of(), log.all("started_over"));
        failing = false;
        clock.now = LocalDateTime.parse("2026-11-19T04:01");
        assertEquals(Stream.of("cancel", "closed", "clear_samples", "start_over").map(a -> Map.<String, Object>of("answer", a)).toList(),
                log.without("seconds", "tour_end_answered"));
        assertTrue(startOver());
        assertFalse(startOver());
        assertEquals(Map.of("points_lost", 10L, "tasks_cleared", 21L, "items_lost", 1L, "attend_days_lost", 2L, "tour_days", 1L),
                log.only("started_over"));
    }

    @Test
    void T_TOUR_11_answers() {
        choose(true);
        String asked = "처음부터 시작하면 예시와 보리가 사라져요. / 예시만 지우고 보리와 계속하기";
        List<Object> before = Filled.values(data);
        for (int cancel : new int[] {2, -1}) {
            assertEquals(List.of(asked), end(cancel));
            assertEquals(before, Filled.values(data));
        }
        assertEquals(List.of(asked, "예시만 지우기"), end(1));
        assertEquals(before, Filled.values(data));
        assertEquals(List.of(asked), end(0));
        assertEquals(List.of(), data.getPets());
        assertEquals(List.of(), end(0));
    }

    /** 다음 날이 되었으면 묻지 않는다. */
    @Test
    void T_TOUR_11_notTouring() {
        choose(true);
        clock.now = LocalDateTime.parse("2026-11-19T04:00");
        assertEquals(List.of(), end(0));
        assertEquals(1, data.getPets().size());
    }
}
