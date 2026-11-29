package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 06 3번, 4번, 22번의 controller 몫과 docs/porting/task-dialog.md S4d, S4e 2절의 경계. 지금은 11-16 10:00이다. */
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

    /** 범위 물음을 "범위"로 적고 scope로 답한다(null은 취소). */
    private Supplier<EditScope> scope(EditScope scope) {
        return () -> {
            asked.add("범위");
            return scope;
        };
    }

    /** 날짜가 date인 첫 일정. */
    private Task at(LocalDate date) {
        return data.getBook().getTasks().stream().filter(t -> t.getDate().equals(date)).findFirst().orElseThrow();
    }

    /** "면접 준비" 11-16 at, 60분. */
    private static TaskDraft interview(String at) {
        return task("면접 준비", d(16)).at(at).minutes(60).draft();
    }

    /** "자소서 초안" 11-16 14:00, 60분이 있는 앱(T-OVL-1의 처음 상태). */
    private void draftOpen() {
        open(task("자소서 초안", d(16)).at("14:00").minutes(60).task());
    }

    @Test
    void T_OVL_1_asksThenCancelsOrAdds() {
        draftOpen();
        assertFalse(tasks.add(interview("14:30"), answer(false)));
        assertEquals(List.of("14:00~15:00 '자소서 초안'과 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(1, data.getBook().getTasks().size());
        assertEquals(0, store.saves);
        assertEquals(0, heard);
        assertTrue(tasks.add(interview("14:30"), answer(true)));
        assertEquals(2, asked.size());
        assertEquals(2, data.getBook().getTasks().size());
    }

    @Test
    void T_OVL_2_noOverlapNoQuestion() {
        draftOpen();
        assertTrue(tasks.add(task("면접 준비", d(16)).at("15:00").draft(), answer(false)));
        assertTrue(tasks.add(interview("13:00"), answer(false)));
        assertTrue(tasks.add(task("면접 준비", d(16)).minutes(60).draft(), answer(false)));
        assertEquals(List.of(), asked);
        assertEquals(4, data.getBook().getTasks().size());
    }

    @Test
    void T_OVL_4_repeatAsksEarliestDay() {
        open(task("과제", d(17)).at("18:30").minutes(60).task());
        TaskDraft shift = task("알바", d(16)).kind(Kind.FIXED).at("18:00").minutes(240)
                .series(null, Repeat.weekly(DayOfWeek.TUESDAY)).until(d(30)).draft();
        assertTrue(tasks.add(shift, answer(true)));
        assertEquals(List.of("18:30~19:30 '과제'와 60분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(3, data.getBook().getTasks().size());
    }

    @Test
    void E_TCTL_1_invalidChangesNothing() {
        draftOpen();
        assertFalse(tasks.add(task("", d(16)).at("14:30").minutes(60).draft(), answer(true)));
        assertEquals(List.of(), asked);
        assertEquals(1, data.getBook().getTasks().size());
        assertEquals(0, store.saves);
        assertEquals(0, heard);
        assertEquals(List.of(), errors);
        assertEquals("", app.getBubble().getLine());
    }

    @Test
    void T_SAVE_3_failedSaveReturnsFalse() {
        open();
        store.failing = true;
        assertFalse(tasks.add(task("과제", d(16)).draft(), answer(true)));
        assertEquals(List.of(), data.getBook().getTasks());
        assertEquals(1, data.getNextSeq());
        assertEquals(List.of("일정 추가 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals("", app.getBubble().getLine());
    }

    @Test
    void E_TCTL_4_savesAndTellsOnce() {
        open();
        assertTrue(tasks.add(task("과제", d(16)).draft(), answer(true)));
        assertEquals(1, store.saves);
        assertEquals(1, heard);
        assertEquals(List.of(), errors);
    }

    @Test
    void T_TALK_21_weeklyAdded() {
        open();
        assertTrue(tasks.add(task("편의점 알바", d(16)).kind(Kind.FIXED).at("18:00").minutes(240)
                .series(null, Repeat.weekly(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)).until(d(26)).draft(), answer(true)));
        assertEquals("17일(화)부터 화, 목마다 넣었어요", app.getBubble().getLine());
    }

    @Test
    void T_TALK_23_addedTodayAndOtherDay() {
        open(task("과제", d(16)).task());
        tasks.add(task("통계 레포트", d(16)).draft(), answer(true));
        assertEquals("'통계 레포트' 넣었구나! 오늘 남은 일 2개야.", app.getBubble().getLine());
        tasks.add(task("은행 서류", d(20)).draft(), answer(true));
        assertEquals("'은행 서류' 11/20에 넣었어.", app.getBubble().getLine());
    }

    @Test
    void E_TALK_25_dailySaysFirstCopy() {
        open();
        tasks.add(task("물 마시기", d(16)).series(null, Repeat.DAILY).until(d(20)).draft(), answer(true));
        assertEquals("'물 마시기' 넣었구나! 오늘 남은 일 1개야.", app.getBubble().getLine());
    }

    @Test
    void E_TCTL_2_todayAddedRecountsToUsual() {
        open(task("과제", d(16)).task());
        app.setHomeDay(() -> d(20));
        tasks.add(task("통계 레포트", d(16)).draft(), answer(true));
        app.change("숙제", () -> data.getBook().add(task("숙제", d(16)).draft()));
        assertEquals("오늘 할 일 3개 남았어.", app.getBubble().getLine());
    }

    @Test
    void E_TCTL_3_otherDayAndPeriodKeepLine() {
        open();
        app.setHomeDay(() -> d(20));
        tasks.add(task("은행 서류", d(20)).draft(), answer(true));
        app.change("숙제", () -> data.getBook().add(task("숙제", d(16)).draft()));
        assertEquals("'은행 서류' 11/20에 넣었어.", app.getBubble().getLine());
        tasks.add(task("E사 지원서", d(16)).period(d(16), d(22)).draft(), answer(true));
        app.change("숙제", () -> data.getBook().add(task("숙제2", d(16)).draft()));
        assertEquals("'E사 지원서' 넣었구나! 22일까지야.", app.getBubble().getLine());
    }

    @Test
    void T_OVL_4_editSkipsSelf() {
        open(task("보고서", d(16)).at("10:00").task());
        assertTrue(tasks.update(at(d(16)), task("보고서", d(16)).at("10:15").draft(), answer(false), scope(null)));
        assertEquals(List.of(), asked);
        assertEquals("10:15", at(d(16)).getStartTime().toString());
    }

    @Test
    void E_TCTL_5_notCopyNoScope() {
        open(task("과제", d(16)).task());
        assertTrue(tasks.update(at(d(16)), task("보고서", d(16)).draft(), answer(true), scope(null)));
        assertEquals(List.of(), asked);
        assertEquals("보고서", at(d(16)).getTitle());
    }

    @Test
    void E_TCTL_8_invalidUpdateChangesNothing() {
        open(task("과제", d(16)).task());
        assertFalse(tasks.update(at(d(16)), task("", d(16)).draft(), answer(true), scope(EditScope.ONLY_THIS)));
        assertEquals(List.of(), asked);
        assertEquals("과제", at(d(16)).getTitle());
        assertEquals(List.of(0, 0), List.of(store.saves, heard));
        assertEquals(List.of(), errors);
    }

    @Test
    void E_TCTL_9_updateSaveFails() {
        open(task("과제", d(16)).task());
        store.failing = true;
        assertFalse(tasks.update(at(d(16)), task("보고서", d(16)).draft(), answer(true), scope(null)));
        assertEquals("과제", at(d(16)).getTitle());
        assertEquals(List.of("일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }
}
