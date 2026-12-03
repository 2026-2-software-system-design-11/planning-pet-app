package planningpet.schedule.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.app.model.MemoryStore;
import planningpet.pet.model.PetKind;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 06 3~5번, 22번의 controller 몫과 docs/porting/task-dialog.md S4d, S4e 2절의 경계. 따로 적지 않으면 지금은 11-16 10:00이다. */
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
        open("2026-11-16T10:00", have);
    }

    /** now에 일정 have가 있는 앱을 연다. */
    private void open(String now, Task... have) {
        data = Apps.data(now, have);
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

    /** T-ADD-3의 사본 7개: 고정 일정 "대학수학" 11-16(월)부터 12-28까지 월요일 10:30, 75분. */
    private void weekly() {
        open();
        data.getBook().add(task("대학수학", d(16)).kind(Kind.FIXED).at("10:30").minutes(75)
                .series(null, Repeat.weekly(DayOfWeek.MONDAY)).until(d(12, 28)).draft());
    }

    /** T-EDIT-43의 처음 상태: "영어 단어" 11-16~11-20 21:00, 30분, 매일. 11-18 사본은 끝내 10P를 받았다. 오늘은 11-18이다. */
    private void english() {
        Task[] copies = new Task[5];
        for (int n = 16; n <= 20; n++) {
            Tasks.Spec copy = task("영어 단어", d(n)).id("e" + n).seq(n).at("21:00").series("S", Repeat.DAILY);
            copies[n - 16] = (n == 18 ? copy.done(d(18)).reward(10, 10, d(18), PetKind.CAT) : copy).task();
        }
        open("2026-11-18T10:00", copies);
    }

    /** 날짜가 date인 첫 일정. */
    private Task at(LocalDate date) {
        return data.getBook().getTasks().stream().filter(t -> t.getDate().equals(date)).findFirst().orElseThrow();
    }

    /** 일정마다 날짜. 넣은 순서다. */
    private List<LocalDate> dates() {
        return data.getBook().getTasks().stream().map(Task::getDate).toList();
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
        assertFalse(tasks.add(interview("14:30"), answer(false)).done());
        assertEquals(List.of("14:00~15:00 '자소서 초안'과 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(1, data.getBook().getTasks().size());
        assertEquals(0, store.saves);
        assertEquals(0, heard);
        assertTrue(tasks.add(interview("14:30"), answer(true)).done());
        assertEquals(2, asked.size());
        assertEquals(2, data.getBook().getTasks().size());
    }

    @Test
    void T_OVL_2_noOverlapNoQuestion() {
        draftOpen();
        assertTrue(tasks.add(task("면접 준비", d(16)).at("15:00").draft(), answer(false)).done());
        assertTrue(tasks.add(interview("13:00"), answer(false)).done());
        assertTrue(tasks.add(task("면접 준비", d(16)).minutes(60).draft(), answer(false)).done());
        assertEquals(List.of(), asked);
        assertEquals(4, data.getBook().getTasks().size());
    }

    @Test
    void T_OVL_4_repeatAsksEarliestDay() {
        open(task("과제", d(17)).at("18:30").minutes(60).task());
        TaskDraft shift = task("알바", d(16)).kind(Kind.FIXED).at("18:00").minutes(240)
                .series(null, Repeat.weekly(DayOfWeek.TUESDAY)).until(d(30)).draft();
        assertTrue(tasks.add(shift, answer(true)).done());
        assertEquals(List.of("18:30~19:30 '과제'와 60분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(3, data.getBook().getTasks().size());
    }

    @Test
    void E_TCTL_1_invalidChangesNothing() {
        draftOpen();
        assertFalse(tasks.add(task("", d(16)).at("14:30").minutes(60).draft(), answer(true)).done());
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
        assertFalse(tasks.add(task("과제", d(16)).draft(), answer(true)).done());
        assertEquals(List.of(), data.getBook().getTasks());
        assertEquals(1, data.getNextSeq());
        assertEquals(List.of("일정 추가 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals("", app.getBubble().getLine());
    }

    @Test
    void E_TCTL_4_savesAndTellsOnce() {
        open();
        assertTrue(tasks.add(task("과제", d(16)).draft(), answer(true)).done());
        assertEquals(1, store.saves);
        assertEquals(1, heard);
        assertEquals(List.of(), errors);
    }

    @Test
    void T_TALK_21_weeklyAdded() {
        open();
        assertTrue(tasks.add(task("편의점 알바", d(16)).kind(Kind.FIXED).at("18:00").minutes(240)
                .series(null, Repeat.weekly(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)).until(d(26)).draft(), answer(true)).done());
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

    /** 일정관리에서 넣은 ADDED는 홈 말풍선에만 다시 쓴 말이라 새 말 수가 그대로다(06 16번 다시 세기 3, schedule.md S5g). */
    @Test
    void T_TALK_23_scheduleAddRetells() {
        open(task("과제", d(16)).task());
        tasks.setFromHome(() -> false);
        tasks.add(task("운동", d(17)).draft(), answer(true));
        assertEquals("'운동' 11/17에 넣었어. 0", app.getBubble().getLine() + " " + app.getBubble().getNewLines());
    }

    /** 오늘 넣은 다시 쓴 말은 같은 변경의 다시 세기가 덮지 않고, 다음 변경에서 USUAL로 다시 센다(S5g E-TCTL-13). */
    @Test
    void E_TCTL_13_scheduleTodayRecountsLater() {
        open(task("과제", d(16)).task());
        tasks.setFromHome(() -> false);
        tasks.add(task("빨래", d(16)).draft(), answer(true));
        String said = app.getBubble().getLine();
        app.change("숙제", () -> data.getBook().add(task("숙제", d(16)).draft()));
        assertEquals("'빨래' 넣었구나! 오늘 남은 일 2개야., 오늘 할 일 3개 남았어.", said + ", " + app.getBubble().getLine());
    }

    /** 고른 날 11-17에 같은 글을 두 번 넣어도 덮이지 않는다. 요일 반복은 일정관리에서도 새 말이다(S5g E-TCTL-14). */
    @Test
    void E_TCTL_14_sameLineTwiceKept() {
        open();
        app.setHomeDay(() -> d(17));
        tasks.setFromHome(() -> false);
        tasks.add(task("운동", d(17)).draft(), answer(true));
        tasks.add(task("운동", d(17)).draft(), answer(true));
        assertEquals("'운동' 11/17에 넣었어. 0", app.getBubble().getLine() + " " + app.getBubble().getNewLines());
        tasks.add(task("알바", d(16)).series(null, Repeat.weekly(DayOfWeek.TUESDAY)).until(d(26)).draft(), answer(true));
        assertEquals("17일(화)부터 화마다 넣었어요 1", app.getBubble().getLine() + " " + app.getBubble().getNewLines());
    }

    private Task found(String title) {
        return data.getBook().getTasks().stream().filter(t -> t.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private String said() {
        return app.getBubble().getLine();
    }

    /** 06 T-TALK-31: 다른 날로 넣은 말은 그 일을 지우면 고른 날의 말로 바뀐다(D-136, S320). 다른 일을 지우거나 저장에 실패하면 그대로다. */
    @Test
    void E_TCTL_15_addedLineLeavesWithTask() {
        for (boolean fromHome : new boolean[] {true, false}) {
            open("2026-11-18T10:00", task("과제", d(18)).task());
            tasks.setFromHome(() -> fromHome);
            tasks.add(task("은행", d(20)).draft(), answer(true));
            tasks.add(task("면접 준비", d(20)).draft(), answer(true));
            int lines = app.getBubble().getNewLines();
            tasks.delete(found("은행"), DeleteScope.ONLY_THIS);
            assertEquals("'면접 준비' 11/20에 넣었어.", said());
            store.failing = true;
            tasks.delete(found("면접 준비"), DeleteScope.ONLY_THIS);
            assertEquals("'면접 준비' 11/20에 넣었어.", said());
            store.failing = false;
            tasks.delete(found("면접 준비"), DeleteScope.ONLY_THIS);
            assertEquals("오늘 할 일 1개 남았어. " + lines, said() + " " + app.getBubble().getNewLines());
            app.change("숙제", () -> data.getBook().add(task("숙제", d(18)).draft()));
            assertEquals("오늘 할 일 2개 남았어.", said());
        }
    }

    private void delete(Task t) {
        tasks.delete(t, DeleteScope.ONLY_THIS);
    }

    /** 기간 할 일과 요일 반복을 넣은 말도 그 일(반복이면 첫 사본)을 지우면 바뀐다(S350, S351, S352). */
    @Test
    void E_TCTL_15_periodAndWeeklyLeave() {
        open("2026-11-18T10:00", task("과제", d(18)).task());
        tasks.add(task("E사 지원서", d(24)).period(d(24), d(30)).draft(), answer(true));
        assertEquals("'E사 지원서' 넣었구나! 30일까지야.", said());
        delete(found("E사 지원서"));
        assertEquals("오늘 할 일 1개 남았어.", said());
        tasks.add(task("운동", d(19)).series(null, Repeat.weekly(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)).until(d(12, 3)).draft(),
                answer(true));
        delete(data.getBook().getTasks().stream().filter(t -> t.getDate().equals(d(24))).findFirst().orElseThrow());
        assertEquals("19일(목)부터 화, 목마다 넣었어요", said());
        delete(found("운동"));
        assertEquals("오늘 할 일 1개 남았어.", said());
    }

    private boolean edit(String title, TaskDraft to) {
        return update(found(title), to, answer(true), scope(EditScope.ONLY_THIS));
    }

    /** 06 T-TALK-32: 넣은 일의 날짜나 제목을 바꾸면 고른 날의 말로 바뀌고 시각만 정하면 그대로다(S353, S354). */
    @Test
    void E_TCTL_16_editedTaskLeaves() {
        for (TaskDraft to : List.of(task("면접 준비", d(21)).draft(), task("면접 준비 2차", d(20)).draft(), task("면접 준비", d(18)).draft())) {
            open("2026-11-18T10:00", task("과제", d(18)).task());
            tasks.add(task("면접 준비", d(20)).draft(), answer(true));
            edit("면접 준비", task("면접 준비", d(20)).at("15:00").draft());
            assertEquals("'면접 준비' 11/20에 넣었어.", said());
            edit("면접 준비", to);
            assertEquals("오늘 할 일 " + (to.date().equals(d(18)) ? 2 : 1) + "개 남았어.", said());
        }
        open("2026-11-18T10:00", task("과제", d(18)).task());
        tasks.add(task("E사 지원서", d(24)).period(d(24), d(30)).draft(), answer(true));
        tasks.placeAt(found("E사 지원서"), d(26), 600, answer(true), scope(EditScope.ONLY_THIS));
        assertEquals("'E사 지원서' 넣었구나! 30일까지야.", said());
        edit("E사 지원서", task("E사 지원서", d(24)).period(d(24), d(29)).draft());
        assertEquals("오늘 할 일 1개 남았어.", said());
    }

    /** 넣은 뒤 새 말을 했으면 넣은 일을 지워도 그 말이다(E-TCTL-15). */
    @Test
    void E_TCTL_15_laterLineStays() {
        open("2026-11-18T10:00", task("과제", d(18)).task());
        tasks.add(task("면접 준비", d(20)).draft(), answer(true));
        app.say("잘했어! +10P", null);
        tasks.delete(found("면접 준비"), DeleteScope.ONLY_THIS);
        assertEquals("잘했어! +10P", said());
    }

    /** 다른 날로 넣은 뒤 넣기가 실패해도 처음 넣은 일을 가리킨다(E-TCTL-15). */
    @Test
    void E_TCTL_15_failedAddKeepsFirst() {
        open("2026-11-18T10:00", task("과제", d(18)).task());
        tasks.add(task("면접 준비", d(20)).draft(), answer(true));
        store.failing = true;
        tasks.add(task("은행", d(21)).draft(), answer(true));
        store.failing = false;
        app.change("설정", () -> { });
        assertEquals("'면접 준비' 11/20에 넣었어.", said());
        delete(found("면접 준비"));
        assertEquals("오늘 할 일 1개 남았어.", said());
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
    void T_EDIT_8_dialogDateAndTitleAfter() {
        weekly();
        assertTrue(update(at(d(30)), task("대학수학 보강", d(12, 1)).kind(Kind.FIXED).at("10:30").minutes(75).draft(),
                answer(true), scope(EditScope.THIS_AND_AFTER)));
        assertEquals(List.of(d(16), d(23), d(12, 1), d(12, 7), d(12, 14), d(12, 21), d(12, 28)), dates());
        assertEquals(List.of("대학수학", "대학수학", "대학수학 보강", "대학수학 보강", "대학수학 보강", "대학수학 보강", "대학수학 보강"),
                data.getBook().getTasks().stream().map(Task::getTitle).toList());
        assertEquals(List.of("범위"), asked);
        assertEquals(1, store.saves);
    }

    @Test
    void T_EDIT_43_dialogKeepsDoneCopy() {
        english();
        assertTrue(update(at(d(17)), task("영어 단어 복습", d(17)).at("21:00").memo("30개").draft(), answer(true),
                scope(EditScope.THIS_AND_AFTER)));
        String a = "영어 단어";
        String b = "영어 단어 복습";
        assertEquals(List.of(a, b, a, b, b), data.getBook().getTasks().stream().map(Task::getTitle).toList());
        assertEquals(List.of("", "30개", "", "30개", "30개"), data.getBook().getTasks().stream().map(Task::getMemo).toList());
        Task done = at(d(18));
        assertEquals(List.of(true, 10, 10), List.of(done.isDone(), done.getRewardPoints(), done.getRewardExp()));
    }

    @Test
    void T_OVL_4_editSkipsSelf() {
        open(task("보고서", d(16)).at("10:00").task());
        assertTrue(update(at(d(16)), task("보고서", d(16)).at("10:15").draft(), answer(false), scope(null)));
        assertEquals(List.of(), asked);
        assertEquals("10:15", at(d(16)).getStartTime().toString());
    }

    @Test
    void T_DEL_2_onlyThisCopy() {
        weekly();
        tasks.delete(at(d(12, 7)), DeleteScope.ONLY_THIS);
        assertEquals(List.of(d(16), d(23), d(30), d(12, 14), d(12, 21), d(12, 28)), dates());
        assertEquals(List.of(1, 1), List.of(store.saves, heard));
    }

    @Test
    void T_DEL_3_thisAndAfter() {
        weekly();
        tasks.delete(at(d(12, 7)), DeleteScope.THIS_AND_AFTER);
        assertEquals(List.of(d(16), d(23), d(30)), dates());
    }

    @Test
    void T_EDIT_49_deleteKeepsDoneCopy() {
        english();
        Task done = at(d(18));
        tasks.delete(at(d(17)), DeleteScope.THIS_AND_AFTER);
        assertEquals(List.of(d(16), d(18)), dates());
        assertEquals(List.of(List.of(), List.of(done)), List.of(data.getBook().getDeletedRewarded(), data.getBook().rewardHistory()));
        english();
        done = at(d(18));
        tasks.delete(done, DeleteScope.THIS_AND_AFTER);
        assertEquals(List.of(d(16), d(17)), dates());
        assertEquals(List.of(List.of(done), List.of(done)), List.of(data.getBook().getDeletedRewarded(), data.getBook().rewardHistory()));
    }

    /** 저장해 둔 값으로 연 창의 저장. */
    private boolean update(Task t, TaskDraft v, Predicate<Overlap> ask, Supplier<EditScope> scope) {
        return tasks.update(t, TaskDraft.of(t, data.today()), v, ask, scope).done();
    }

    @Test
    void E_TCTL_5_notCopyNoScope() {
        open(task("과제", d(16)).task());
        assertTrue(update(at(d(16)), task("보고서", d(16)).draft(), answer(true), scope(null)));
        assertEquals(List.of(), asked);
        assertEquals("보고서", at(d(16)).getTitle());
    }

    @Test
    void E_TCTL_6_overlapBeforeScope() {
        weekly();
        data.getBook().add(task("면접", d(30)).at("11:00").minutes(60).draft());
        TaskDraft same = task("대학수학", d(30)).kind(Kind.FIXED).at("10:30").minutes(75).draft();
        String question = "11:00~12:00 '면접'과 45분 겹쳐요. 그래도 넣을까요?";
        assertFalse(update(at(d(30)), same, answer(false), scope(EditScope.ONLY_THIS)));
        assertEquals(List.of(question), asked);
        assertTrue(update(at(d(30)), same, answer(true), scope(EditScope.ONLY_THIS)));
        assertEquals(List.of(question, question, "범위"), asked);
    }

    @Test
    void E_TCTL_7_scopeCancelChangesNothing() {
        weekly();
        assertFalse(update(at(d(30)), task("보강", d(30)).kind(Kind.FIXED).at("10:30").minutes(75).draft(), answer(true),
                scope(null)));
        assertEquals("대학수학", at(d(30)).getTitle());
        assertEquals(List.of(0, 0), List.of(store.saves, heard));
    }

    @Test
    void E_TCTL_8_invalidUpdateChangesNothing() {
        open(task("과제", d(16)).task());
        assertFalse(update(at(d(16)), task("", d(16)).draft(), answer(true), scope(EditScope.ONLY_THIS)));
        assertEquals(List.of(), asked);
        assertEquals("과제", at(d(16)).getTitle());
        assertEquals(List.of(0, 0), List.of(store.saves, heard));
        assertEquals(List.of(), errors);
    }

    @Test
    void E_TCTL_9_updateSaveFails() {
        open(task("과제", d(16)).task());
        store.failing = true;
        assertFalse(update(at(d(16)), task("보고서", d(16)).draft(), answer(true), scope(null)));
        assertEquals("과제", at(d(16)).getTitle());
        assertEquals(List.of("일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void E_TCTL_10_deleteSaveFails() {
        open(task("과제", d(16)).task());
        store.failing = true;
        tasks.delete(at(d(16)), DeleteScope.ONLY_THIS);
        assertEquals(List.of("과제"), data.getBook().getTasks().stream().map(Task::getTitle).toList());
        assertEquals(List.of("일정 삭제 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** 시각 빼기는 저장 한 번과 알림 한 번이고 참이다. 고정 일정은 바뀌지 않는다(docs/porting/schedule.md S5f E-TCTL-11). */
    @Test
    void E_TCTL_11_clearTimeSavesOnce() {
        open(task("과제", d(16)).at("14:00").task(), task("수업", d(16)).kind(Kind.FIXED).at("09:00").task());
        assertFalse(tasks.clearTime(at(d(16)), EditScope.ONLY_THIS).failed());
        assertEquals(List.of(false, 1, 1), List.of(at(d(16)).timed(), store.saves, heard));
        tasks.clearTime(data.getBook().getTasks().get(1), EditScope.ONLY_THIS);
        assertEquals("09:00", data.getBook().getTasks().get(1).getStartTime().toString());
    }

    /** 시각 빼기의 저장이 실패하면 되돌리고 거짓이며 실패 창 이름은 "일정 수정"이다(S5f E-TCTL-12, O6 잠정). */
    @Test
    void E_TCTL_12_clearTimeSaveFails() {
        open(task("과제", d(16)).at("14:00").task());
        store.failing = true;
        assertTrue(tasks.clearTime(at(d(16)), EditScope.ONLY_THIS).failed());
        assertEquals(List.of(true, List.of("일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요.")), List.of(at(d(16)).timed(), errors));
    }

    /** now에 일정 have로 연 앱에서 11-16 주의 자동 배치 안을 적용한다. */
    private void applyAt(String now, Task... have) {
        open(now, have);
        tasks.applyPlacement(AutoPlacer.place(data.getBook(), d(16), LocalDateTime.parse(now)));
    }

    /** 적용은 저장과 알림이 한 번이고 놓은 일만 바꾼다. 놓지 못한 빨래는 시각 없는 할 일로 남는다(auto-place-dialog.md E-APD-7). */
    @Test
    void eApd7ApplyPlacement() {
        Task chore = task("빨래", d(18)).task();
        Task diary = task("일기", d(18)).minutes(60).task();
        applyAt("2026-11-18T23:00", chore, diary);
        assertEquals(List.of(1, 1, d(18), "23:00", false), List.of(store.saves, heard, diary.getDate(), diary.getStartTime().toString(), chore.timed()));
    }

    /** 06 T-AUTO-11의 적용 몫: P는 날짜가 11-17, 시작 09:00이고 기간 첫날 11-14와 마감 11-18은 그대로다. */
    @Test
    void tAuto11Apply() {
        Task p = task("P", d(14)).minutes(120).period(d(14), d(18)).task();
        applyAt("2026-11-16T22:30", p);
        assertEquals(List.of(d(17), "09:00", d(14), d(18)), List.of(p.getDate(), p.getStartTime().toString(), p.getStartDay(), p.getDueDate()));
    }

    /** 06 T-AUTO-14의 적용 몫: 11-17 09:00에 두고 끝내지 않은 P가 11-18 10:00으로 옮겨 "17일에 하려던 일"이 없어진다. */
    @Test
    void tAuto14Apply() {
        Task p = task("P", d(17)).at("09:00").period(d(16), d(22)).task();
        open("2026-11-18T10:00", p);
        assertTrue(p.missed(d(18)));
        tasks.applyPlacement(AutoPlacer.place(data.getBook(), d(16), LocalDateTime.parse("2026-11-18T10:00")));
        assertEquals(List.of(d(18), "10:00", false), List.of(p.getDate(), p.getStartTime().toString(), p.missed(d(18))));
    }

    /**
     * 06 T-EDIT-17의 controller 몫: 11-19 14:07 자리에 놓으면 14:00, 30분이고 놓은 글이다. 되돌리면 11-17, 시각 없음이다. 놓기와
     * 되돌리기가 저장과 알림을 한 번씩 한다(docs/porting/drag.md C2b E-PLACE-4).
     */
    @Test
    void tEdit17PlaceAt() {
        Task hw = task("과제", d(17)).task();
        open("2026-11-17T10:00", hw);
        assertEquals("11/19 14:00~14:30에 놓았어요", tasks.placeAt(hw, d(19), 14 * 60 + 7, answer(true), scope(null)).text());
        assertEquals(List.of(d(19), "14:00", 30, 1, 1), List.of(hw.getDate(), hw.getStartTime().toString(), hw.getDurationMinutes(), store.saves, heard));
        tasks.undoPlace();
        assertEquals(List.of(d(17), false, 2, 2), List.of(hw.getDate(), hw.timed(), store.saves, heard));
    }

    /** 06 T-EDIT-18의 controller 몫: 03:40 자리는 당긴 글, 03:00 자리는 당기지 않은 놓은 글이다(drag.md C2b). */
    @Test
    void tEdit18PulledText() {
        Task review = task("복습", d(17)).minutes(60).task();
        open("2026-11-17T10:00", review);
        assertEquals("다음 날 04:00까지 끝나야 해서 03:00(다음 날)에 놓았어요", tasks.placeAt(review, d(17), 27 * 60 + 40, answer(true), scope(null)).text());
        assertEquals(List.of("03:00", true, 28 * 60), List.of(review.getStartTime().toString(), review.isNextDay(), review.endMinute()));
        assertEquals("11/17 03:00~04:00(다음 날)에 놓았어요", tasks.placeAt(review, d(17), 27 * 60, answer(true), scope(null)).text());
    }

    /** 겹침 물음에서 취소하면 null이고 바뀌지 않으며 저장하지 않는다(drag.md C2b E-PLACE-1). */
    @Test
    void ePlace1OverlapCancel() {
        Task hw = task("과제", d(17)).task();
        open("2026-11-17T10:00", hw, task("알바", d(18)).kind(Kind.FIXED).at("22:00").minutes(120).task());
        assertNull(tasks.placeAt(hw, d(18), 22 * 60 + 10, answer(false), scope(EditScope.ONLY_THIS)).text());
        assertEquals(List.of("22:00~24:00 '알바'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals(List.of(d(17), false, 0, 0), List.of(hw.getDate(), hw.timed(), store.saves, heard));
    }

    /** 겹침을 먼저, 범위를 나중에 묻고 범위에서 취소하면 null이고 바뀌지 않는다(drag.md C2b E-PLACE-2). */
    @Test
    void ePlace2ScopeCancel() {
        Task r17 = task("운동", d(17)).id("r17").series("S", Repeat.DAILY).task();
        Task r18 = task("운동", d(18)).id("r18").series("S", Repeat.DAILY).task();
        open("2026-11-17T10:00", r17, r18, task("알바", d(18)).kind(Kind.FIXED).at("07:00").task());
        assertNull(tasks.placeAt(r17, d(18), 7 * 60, answer(true), scope(null)).text());
        assertEquals(List.of("07:00~07:30 '알바'와 30분 겹쳐요. 그래도 넣을까요?", "범위"), asked);
        assertEquals(List.of(d(17), false, false, 0), List.of(r17.getDate(), r17.timed(), r18.timed(), store.saves));
    }

    /** 06 T-EDIT-19의 controller 몫: 지난 날과 기간 밖은 바꾸지 않고 까닭 글, 기간 안은 기간을 그대로 두고 놓는다(drag.md C2b). */
    @Test
    void tEdit19BlockedDays() {
        Task wash = task("빨래", d(17)).task();
        Task p = task("P", d(16)).period(d(16), d(20)).task();
        open("2026-11-17T10:00", wash, p);
        assertEquals("지난 날에는 놓을 수 없어요", tasks.placeAt(wash, d(16), 600, answer(true), scope(null)).text());
        assertEquals("지난 날에는 놓을 수 없어요", tasks.placeAt(p, d(16), 600, answer(true), scope(null)).text());
        assertEquals("11/17부터 11/20까지 놓을 수 있어요", tasks.placeAt(p, d(21), 600, answer(true), scope(null)).text());
        assertEquals(List.of(d(17), false, d(16), false, 0), List.of(wash.getDate(), wash.timed(), p.getDate(), p.timed(), store.saves));
        assertEquals("11/18 10:00~10:30에 놓았어요", tasks.placeAt(p, d(18), 600, answer(true), scope(null)).text());
        assertEquals(List.of(d(18), d(16), d(20)), List.of(p.getDate(), p.getStartDay(), p.getDueDate()));
    }

    /** 06 T-EDIT-21의 controller 몫: 마감이 지난 기간 할 일은 오늘과 내일 모두 글 없이 그대로다(drag.md C2b). */
    @Test
    void tEdit21PastDueNoText() {
        Task q = task("Q", d(10)).period(d(10), d(16)).task();
        open("2026-11-18T10:00", q);
        assertNull(tasks.placeAt(q, d(18), 600, answer(true), scope(null)).text());
        assertNull(tasks.placeAt(q, d(19), 600, answer(true), scope(null)).text());
        assertEquals(List.of(d(10), false, d(16), List.of(), 0), List.of(q.getDate(), q.timed(), q.getDueDate(), asked, store.saves));
    }

    /** 끝낸 일은 묻지 않고 null이며 바뀌지 않는다. 지난 날이면 프로토타입 차례대로 까닭 글이 먼저다(drag.md C2b E-PLACE-5). */
    @Test
    void ePlace5DoneChangesNothing() {
        Task hw = task("과제", d(17)).done(d(17)).task();
        open("2026-11-17T10:00", hw, task("알바", d(18)).kind(Kind.FIXED).at("22:00").task());
        assertNull(tasks.placeAt(hw, d(18), 22 * 60, answer(true), scope(EditScope.ONLY_THIS)).text());
        assertEquals("지난 날에는 놓을 수 없어요", tasks.placeAt(hw, d(16), 600, answer(true), scope(EditScope.ONLY_THIS)).text());
        assertEquals(List.of(d(17), false, List.of(), 0), List.of(hw.getDate(), hw.timed(), asked, store.saves));
    }

    /** 운동 11-16~11-22 매일, 시각 없음의 사본 일곱을 오늘 11-17로 연다. done이면 11-19 사본은 끝냈다. */
    private Task[] runWeek(boolean done) {
        Task[] week = new Task[7];
        for (int i = 0; i < 7; i++) {
            Tasks.Spec copy = task("운동", d(16 + i)).id("w" + i).seq(i).series("S", Repeat.DAILY);
            week[i] = (done && i == 3 ? copy.done(d(19)) : copy).task();
        }
        open("2026-11-17T10:00", week);
        return week;
    }

    /** 06 T-EDIT-20의 controller 몫: 범위를 한 번 묻고 이후 반복 모두 07:00, 되돌리면 모두 시각 없음이다(drag.md C2b). */
    @Test
    void tEdit20SeriesAndUndo() {
        Task[] week = runWeek(false);
        assertEquals("11/18 07:00~07:30에 놓았어요", tasks.placeAt(week[2], d(18), 7 * 60, answer(true), scope(EditScope.THIS_AND_AFTER)).text());
        assertEquals(List.of("범위"), asked);
        assertEquals(List.of(false, false, true, true, true, true, true), List.of(week).stream().map(Task::timed).toList());
        tasks.undoPlace();
        assertEquals(List.of(), List.of(week).stream().filter(Task::timed).toList());
    }

    /** 되돌리기는 놓은 사본의 날짜까지 돌리고 끝낸 사본은 그대로 둔다(drag.md C2b E-PLACE-3). */
    @Test
    void ePlace3UndoMovedDate() {
        Task[] week = runWeek(true);
        tasks.placeAt(week[2], d(20), 7 * 60, answer(true), scope(EditScope.THIS_AND_AFTER));
        assertEquals(List.of(d(20), false, true), List.of(week[2].getDate(), week[3].timed(), week[4].timed()));
        tasks.undoPlace();
        assertEquals(List.of(d(18), d(19), true), List.of(week[2].getDate(), week[3].getDate(), week[3].isDone()));
        assertEquals(List.of(), List.of(week).stream().filter(Task::timed).toList());
    }

    /** 11-17 "과제"를 11-19 14:00에 놓은 앱. */
    private Task placed() {
        Task hw = task("과제", d(17)).task();
        open("2026-11-17T10:00", hw);
        tasks.placeAt(hw, d(19), 14 * 60, answer(true), scope(null));
        return hw;
    }

    /** 저장에 실패한 놓기는 앞 되돌리기를 바꾸지 않는다(D-138). */
    @Test
    void ePlace6FailedPlaceKeepsUndo() {
        Task hw = placed();
        store.failing = true;
        tasks.placeAt(hw, d(20), 600, answer(true), scope(null));
        store.failing = false;
        tasks.undoPlace();
        assertEquals(List.of(d(17), false), List.of(hw.getDate(), hw.timed()));
    }

    private static List<Object> at(Task t) {
        return Arrays.asList(t.getDate().getDayOfMonth(), t.getStartTime(), t.getDurationMinutes());
    }

    /** 지우기의 저장이 실패한 뒤에도 돌아간다(#812). */
    @Test
    void tEdit59UndoAfterFailure() {
        Task hw = placed();
        store.failing = true;
        tasks.delete(hw, DeleteScope.ONLY_THIS);
        store.failing = false;
        tasks.undoPlace();
        assertEquals(Arrays.asList(17, null, 30), at(data.getBook().getTasks().get(0)));
    }

    /** 이 앱이 일정 입력 창처럼 t에 wrote를 저장한다. */
    private void write(Task t, Tasks.Spec wrote) {
        assertTrue(app.change("수정", () -> data.getBook().update(t, wrote.draft(), EditScope.ONLY_THIS)));
    }

    /** 되돌리기는 놓은 것만 돌린다(S321). 시각을 고친 일과 끝낸 일은 그대로이고 체크를 풀어도 돌아오지 않는다(S322, S329, S334). */
    @Test
    void tEdit54To56UndoOnlyPlaced() {
        Task hw = placed();
        write(hw, task("과제", d(19)).at("14:00").minutes(90));
        tasks.undoPlace();
        assertEquals(Arrays.asList(17, null, 90), at(hw));
        hw = placed();
        new RewardController(data, app).complete(hw);
        new RewardController(data, app).uncomplete(hw);
        tasks.undoPlace();
        assertEquals(Arrays.asList(19, LocalTime.of(14, 0), 30), at(hw));
        hw = placed();
        write(hw, task("과제", d(19)).at("15:00"));
        tasks.undoPlace();
        assertEquals(Arrays.asList(19, LocalTime.of(15, 0), 30), at(hw));
    }

    /** 반복에서 고친 날과 끝낸 날은 그대로고 나머지만 돌아간다(S328, S331, S332). */
    @Test
    void tEdit57And58UndoLeavesDays() {
        Task[] week = runWeek(false);
        tasks.placeAt(week[2], d(18), 7 * 60, answer(true), scope(EditScope.THIS_AND_AFTER));
        write(week[4], task("운동", d(20)).at("08:00"));
        new RewardController(data, app).complete(week[2]);
        tasks.undoPlace();
        assertEquals(Arrays.asList(null, null, LocalTime.of(7, 0), null, LocalTime.of(8, 0), null, null),
                Arrays.stream(week).map(Task::getStartTime).toList());
    }

    /** 놓기 전 날짜가 바뀐 기간 밖이면 시각 빼기처럼 기간 안에 둔다. */
    @Test
    void tEdit60UndoInNewPeriod() {
        Task p = task("P", d(17)).period(d(17), d(22)).task();
        open("2026-11-17T10:00", p);
        tasks.placeAt(p, d(20), 600, answer(true), scope(null));
        write(p, task("P", d(19)).period(d(19), d(21)));
        tasks.undoPlace();
        assertEquals(Arrays.asList(19, null, 30), at(p));
    }

    /** 놓기 전 시각은 쓰지 않으므로 그 시각으로는 04:00을 넘어도 돌린다. */
    @Test
    void tEdit60UndoLongInNewPeriod() {
        Task p = task("P", d(17)).period(d(17), d(22)).task();
        open("2026-11-17T10:00", p);
        tasks.placeAt(p, d(17), 22 * 60, answer(true), scope(null));
        tasks.placeAt(p, d(20), 600, answer(true), scope(null));
        write(p, task("P", d(19)).period(d(19), d(21)).minutes(480));
        assertNull(tasks.undoPlace().text());
        assertEquals(Arrays.asList(19, null, 480), at(p));
    }

    /** 이후 반복 모두로 놓은 뒤 11-20을 고치고(edited) done 번째를 끝낸 되돌리기의 글(S330, S346, S349). 남은 날이 없거나 하나면 글이 없다. */
    private String undoText(boolean edited, int done) {
        Task[] week = runWeek(false);
        tasks.placeAt(week[2], d(18), 7 * 60, answer(true), scope(EditScope.THIS_AND_AFTER));
        if (edited) {
            write(week[4], task("운동", d(20)).at("08:00"));
        }
        if (done >= 0) {
            new RewardController(data, app).complete(week[done]);
        }
        return tasks.undoPlace().text();
    }

    @Test
    void tEdit57And58UndoTexts() {
        assertEquals(Arrays.asList(null, "바꾼 날은 그대로 두고 되돌렸어요", "끝낸 날은 그대로 두고 되돌렸어요", "끝낸 날은 그대로 두고 되돌렸어요",
                "바꾸거나 끝낸 날은 그대로 두고 되돌렸어요"),
                Arrays.asList(undoText(false, -1), undoText(true, -1), undoText(false, 2), undoText(false, 4), undoText(true, 3)));
        placed();
        assertNull(tasks.undoPlace().text());
    }

    /** 돌리면 끝이 다음 날 04:00을 넘는 날은 그대로 두고 알린다(S384). 끝이 04:00이면 돌린다. */
    @Test
    void tEdit61UndoPastDayEnd() {
        List<Object> seen = new ArrayList<>();
        for (int minutes : new int[] {480, 360}) {
            Task[] week = runWeek(false);
            write(week[5], task("운동", d(21)).at("22:00"));
            tasks.placeAt(week[2], d(18), 14 * 60, answer(true), scope(EditScope.THIS_AND_AFTER));
            write(week[5], task("운동", d(21)).at("14:00").minutes(minutes));
            seen.add(tasks.undoPlace().text());
            seen.add(at(week[5]));
            seen.add(week[4].timed());
        }
        assertEquals(Arrays.asList("바꾼 날은 그대로 두고 되돌렸어요", List.of(21, LocalTime.of(14, 0), 480), false,
                null, List.of(21, LocalTime.of(22, 0), 360), false), seen);
    }

    /** 놓는 날의 480분을 함께 받은 사본은 놓기 전 30분으로 돌리므로 04:00을 넘지 않는다. */
    @Test
    void tEdit61UndoBringsBackLength() {
        Task[] week = runWeek(false);
        write(week[2], task("운동", d(18)).minutes(480));
        write(week[5], task("운동", d(21)).at("22:00"));
        tasks.placeAt(week[2], d(18), 14 * 60, answer(true), scope(EditScope.THIS_AND_AFTER));
        assertEquals(List.of(21, LocalTime.of(14, 0), 480), at(week[5]));
        assertNull(tasks.undoPlace().text());
        assertEquals(List.of(21, LocalTime.of(22, 0), 30), at(week[5]));
    }

    /** 하나뿐인 날이 04:00을 넘으면 그대로 두고 까닭을 알린다(S385). 다음 날 새벽과 분까지 본다. */
    @Test
    void tEdit62UndoOnlyDayPastDayEnd() {
        List<Tasks.Spec> before = List.of(task("과제", d(17)).at("22:00"), task("과제", d(17)).at("01:00").nextDay(), task("과제", d(17)).at("22:30"));
        int[] minutes = {480, 185, 335};
        for (int i = 0; i < minutes.length; i++) {
            Task hw = before.get(i).task();
            open("2026-11-17T10:00", hw);
            tasks.placeAt(hw, d(19), 14 * 60, answer(true), scope(null));
            write(hw, task("과제", d(19)).at("14:00").minutes(minutes[i]));
            assertTrue(data.getBook().canUndoPlace());
            assertEquals(Arrays.asList("끝이 다음 날 04:00을 넘어 되돌리지 않았어요", List.of(19, LocalTime.of(14, 0), minutes[i])),
                    Arrays.asList(tasks.undoPlace().text(), at(hw)));
        }
    }

    /** 저장에 실패하면 놓기는 null, 되돌리기는 놓은 자리 그대로이고 실패 창 이름은 O8 잠정이다(drag.md C2b E-PLACE-4). */
    @Test
    void ePlace4SaveFails() {
        Task hw = task("과제", d(17)).task();
        open("2026-11-17T10:00", hw);
        store.failing = true;
        assertNull(tasks.placeAt(hw, d(19), 14 * 60, answer(true), scope(null)).text());
        assertEquals(List.of(d(17), false), List.of(hw.getDate(), hw.timed()));
        store.failing = false;
        tasks.placeAt(hw, d(19), 14 * 60, answer(true), scope(null));
        store.failing = true;
        tasks.undoPlace();
        assertEquals(List.of(d(19), true), List.of(hw.getDate(), hw.timed()));
        assertEquals(List.of("끌어 놓기 저장에 실패해서 바꾸기 전으로 돌렸어요.", "되돌리기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** 06 31번 처음 상태: 11-18(수) 10:00에 일정 have가 있는 앱에 예시 일정을 넣는다(docs/porting/examples.md C5c). */
    private void samples(Task... have) {
        open("2026-11-18T10:00", have);
        Examples.fill(data);
    }

    /** 예시 지우기 물음 글을 적고 yes로 답한다(지우기면 참). */
    private Predicate<String> sure(boolean yes) {
        return q -> {
            asked.add(q);
            return yes;
        };
    }

    private Task titled(String title) {
        return data.getBook().getTasks().stream().filter(t -> t.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private List<String> titles() {
        return data.getBook().getTasks().stream().map(Task::getTitle).toList();
    }

    @Test
    void tEx2ClearSamples() {
        samples(task("과제", d(18)).task());
        new RewardController(data, app).complete(titled("토익 단어"));
        int saves = store.saves;
        assertEquals(List.of(Change.none(), 22), List.of(tasks.clearSamples(sure(false)), titles().size()));
        assertEquals(new Change<>(false, new TaskController.Cleared(21, 0)), tasks.clearSamples(sure(true)));
        String q = "예시 일정 21개를 지울까요? 새로 넣은 일정은 그대로 남아요.";
        assertEquals(List.of(q, q), asked);
        assertEquals(List.of(List.of("과제"), 10, 0, 0, true, saves + 1), List.of(titles(), data.getPoints(),
                data.getSampleIds().size(), data.getSampleLooks().size(), Examples.samples(data).isEmpty(), store.saves));
        assertEquals("예시를 지웠어. 수업부터 넣어 볼까?", app.getBubble().getLine());
    }

    @Test
    void tEx4EditedSampleStays() {
        samples();
        update(titled("자소서 초안"), task("내 자소서 진짜 초안", d(18)).at("14:00").minutes(90).memo("2번 문항부터")
                .category(Category.PROJECT).draft(), answer(true), scope(null));
        assertEquals(new Change<>(false, new TaskController.Cleared(20, 1)), tasks.clearSamples(sure(true)));
        assertEquals(List.of("예시 일정 20개를 지울까요? 새로 넣은 일정은 그대로 남아요. 고친 예시 1개는 남아요."), asked);
        assertEquals(List.of(List.of("내 자소서 진짜 초안"), 0), List.of(titles(), data.getSampleIds().size()));
    }

    @Test
    void eClear1NoSamplesAsksNothing() {
        open("2026-11-18T10:00", task("과제", d(18)).task());
        assertEquals(Change.none(), tasks.clearSamples(sure(true)));
        Examples.fill(data);
        tasks.clearSamples(sure(true));
        int saves = store.saves;
        int heardBefore = heard;
        assertEquals(Change.none(), tasks.clearSamples(sure(true)));
        assertEquals(List.of(1, List.of("과제"), saves, heardBefore), List.of(asked.size(), titles(), store.saves, heard));
    }

    @Test
    void eClear2CancelSavesNothing() {
        samples();
        String line = app.getBubble().getLine();
        assertEquals(Change.none(), tasks.clearSamples(sure(false)));
        assertEquals(List.of(21, 21, 0, 0, line), List.of(titles().size(), data.getSampleIds().size(), store.saves, heard,
                app.getBubble().getLine()));
    }

    @Test
    void eClear3RewardsStay() {
        samples();
        new RewardController(data, app).complete(titled("토익 단어"));
        List<Integer> got = List.of(data.getPoints(), data.activePet().getExp());
        tasks.clearSamples(sure(true));
        assertEquals(got, List.of(data.getPoints(), data.activePet().getExp()));
        assertEquals(List.of("토익 단어"), data.getBook().getDeletedRewarded().stream().map(Task::getTitle).toList());
    }

    @Test
    void eClear5LineAfterClear() {
        samples(task("과제", d(18)).task());
        int lines = app.getBubble().getNewLines();
        tasks.clearSamples(sure(true));
        assertEquals("예시를 지웠어. 수업부터 넣어 볼까? " + (lines + 1),
                app.getBubble().getLine() + " " + app.getBubble().getNewLines());
        tasks.delete(titled("과제"), DeleteScope.ONLY_THIS);
        // D-106: 다음 목록 변경은 그날 수 말로 다시 센다.
        assertEquals("오늘은 할 일이 없어.", app.getBubble().getLine());
    }

    @Test
    void eClear6SaveFails() {
        samples();
        String line = app.getBubble().getLine();
        store.failing = true;
        assertEquals(new Change<>(true, null), tasks.clearSamples(sure(true)));
        assertEquals(List.of(21, 21, 21, line), List.of(titles().size(), data.getSampleIds().size(),
                Examples.samples(data).size(), app.getBubble().getLine()));
        assertEquals(List.of("예시 지우기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }
}
