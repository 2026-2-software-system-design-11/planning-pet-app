package planningpet.pet.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static planningpet.pet.model.Situation.ADOPTED;
import static planningpet.pet.model.Situation.ATTENDED;
import static planningpet.pet.model.Situation.ADDED;
import static planningpet.pet.model.Situation.BRIEFING;
import static planningpet.pet.model.Situation.COMPLETED;
import static planningpet.pet.model.Situation.FIRST_RUN;
import static planningpet.pet.model.Situation.OTHER_DATE;
import static planningpet.pet.model.Situation.PET_ROOM;
import static planningpet.pet.model.Situation.RENAMED;
import static planningpet.pet.model.Situation.SAMPLES_CLEARED;
import static planningpet.pet.model.Situation.SCHEDULE_HINT;
import static planningpet.pet.model.Situation.SELECTED;
import static planningpet.pet.model.Situation.UNCOMPLETED;
import static planningpet.pet.model.Situation.USUAL;
import static planningpet.pet.model.Situation.WEEKLY_ADDED;
import static planningpet.pet.model.Situation.WELCOME_BACK;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.reward.model.Level;
import planningpet.reward.model.Rewards;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.shop.model.ItemId;

/** 06 16번과 docs/porting/pet-talk.md 2절. at은 시계("11-16"이면 10:00)와 일정, 고른 고양이(이름 petName)를 정한다. 날 32는 12-02다. */
class PetTalkTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private AppData data;
    private long seq;
    private String petName = "나비";

    private void at(String now, Task... tasks) {
        LocalDateTime time = LocalDateTime.parse("2026-" + (now.contains("T") ? now : now + "T10:00"));
        data = new AppData(Clock.fixed(time.atZone(ZONE).toInstant(), ZONE), List.of(tasks), List.of());
        data.addPet(new PetState(PetKind.CAT, petName));
        data.setActiveKind(PetKind.CAT);
    }

    private static LocalDate d(int day) {
        return day > 30 ? LocalDate.of(2026, 12, day - 30) : LocalDate.of(2026, 11, day);
    }

    /** 일정 하나. hour가 있으면 date의 그 시각, due가 있으면 첫날 first부터의 기간 할 일. */
    private Task make(Kind kind, String title, int date, Integer hour, Integer first, Integer due) {
        return new Task(title + seq, seq++, kind, title, d(date), hour == null ? null : LocalTime.of(hour, 0), 30, "",
                false, Category.OTHER, null, null, due == null ? null : d(due), first == null ? null : d(first), false,
                null, 0, 0, null, null);
    }

    private Task task(String title, int day) {
        return make(Kind.TASK, title, day, null, null, null);
    }

    private Task fixed(String title, int day, int hour) {
        return make(Kind.FIXED, title, day, hour, null, null);
    }

    private Task period(String title, int first, int due) {
        return make(Kind.TASK, title, first, null, first, due);
    }

    /** first~due 기간 할 일을 day의 hour 시로 정해 둔 것. */
    private Task planned(String title, int first, int due, int day, int hour) {
        return make(Kind.TASK, title, day, hour, first, due);
    }

    private static Task done(Task task, int day) {
        task.finish(d(day), 0, 0, null);
        return task;
    }

    /** 반복 일정을 넣고(06 3번) 첫 사본을 돌려준다. */
    private Task repeat(Kind kind, String title, LocalDate first, Integer hour, Repeat how, LocalDate end) {
        return data.getBook().add(new TaskDraft(kind, title, Category.OTHER, first, null,
                hour == null ? null : LocalTime.of(hour, 0), 30, "", how, end, false, null, data.today(), false)).get(0);
    }

    private String say(Situation situation, Task task) {
        return new PetTalk(data).say(situation, task);
    }

    /** 완료하고 펫 말을 돌려준다. 끝내기는 Rewards.complete로 한다. */
    private String complete(Task task) {
        return new PetTalk(data).say(COMPLETED, new Rewards(data).complete(task, data.today()), task);
    }

    /** 완료를 취소하고 펫 말을 돌려준다. 빠질 포인트와 전후 레벨은 controller가 넘길 값이다. */
    private String uncomplete(Task task) {
        int points = task.getRewardPoints();
        Level before = Level.of(data.activePet().getExp());
        new Rewards(data).uncomplete(task, data.today());
        return new PetTalk(data).say(UNCOMPLETED, points, before, Level.of(data.activePet().getExp()));
    }

    private String say(Situation situation) {
        return new PetTalk(data).say(situation);
    }

    @Test
    void T_TALK_3_firstRunNames() {
        for (String name : List.of("나비", "콩", "Max")) {
            petName = name;
            at("11-16");
            assertEquals("처음 만났네! 나는 " + name + (name.equals("콩") ? "이야" : "야") + ". 수업부터 넣어 볼까?",
                    say(FIRST_RUN));
        }
    }

    @Test
    void E_TALK_1_firstRunWithSamples() {
        at("11-16");
        data.setSamples(Set.of("x"), Map.of());
        assertEquals("처음 만났네! 나는 나비야. 예시 일정을 넣어 뒀어.", say(FIRST_RUN));
    }

    @Test
    void T_TALK_9_otherDateCountsFixed() {
        at("11-14", fixed("F1", 16, 9), fixed("F2", 16, 13));
        assertEquals("11월 16일 할 일은 2개야.", new PetTalk(data).say(OTHER_DATE, d(16)));
    }

    @Test
    void E_TALK_12_welcomeBackCount() {
        at("11-24");
        assertEquals("오랜만이야! 다시 와서 반가워.", say(WELCOME_BACK));
        at("11-24", fixed("F1", 24, 9), task("가", 24), period("나", 24, 28));
        assertEquals("오랜만이야! 다시 와서 반가워. 오늘 할 일은 2개야.", say(WELCOME_BACK));
    }

    @Test
    void E_TALK_13_otherDateNextMonthPeriod() {
        at("11-30", period("가", 30, 33), period("나", 30, 35));
        assertEquals("12월 1일에 하기로 한 일은 없어. 기간 할 일 2개가 있어.", new PetTalk(data).say(OTHER_DATE, d(31)));
    }

    @Test
    void T_TALK_1_briefingOrder() {
        at("11-16", done(task("T0", 16), 16), task("T1", 16), task("T2", 16), task("T3", 16), task("Y1", 15),
                task("Y2", 15), task("자소서 초안", 17));
        assertEquals("오늘 할 일 3개 남았어. 어제 못 끝낸 일 2개는 달력에 남아 있어. 내일 '자소서 초안'이 있어.", say(BRIEFING));
    }

    @Test
    void T_TALK_2_briefingEmpty() {
        at("11-16");
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", say(BRIEFING));
    }

    @Test
    void T_TALK_4_longTitleDue() {
        at("11-18", period("2026 하반기 공채 자기소개서 1번 문항", 18, 20));
        assertEquals("오늘 하기로 한 일은 없어. '2026 하반기 공채 자기…' 마감이 모레(20일)야, D-2.", say(BRIEFING));
    }

    @Test
    void T_TALK_14_periodNotCounted() {
        at("11-17", period("E사 지원서", 16, 22), period("F사 서류", 16, 18), task("과제", 16));
        assertEquals("오늘 하기로 한 일은 없어. 어제 못 끝낸 일 1개는 달력에 남아 있어. 'F사 서류' 마감이 내일(18일)이야, D-1.",
                say(BRIEFING));
    }

    @Test
    void T_TALK_15_missedPlanOnce() {
        at("11-18", planned("E사 지원서", 16, 22, 17, 9));
        assertEquals("오늘 하기로 한 일은 없어. 어제 하기로 한 'E사 지원서'를 못 했어. 마감은 22일이야.", say(BRIEFING));
        at("11-19", data.getBook().getTasks().get(0));
        assertEquals("오늘 하기로 한 일은 없어. 'E사 지원서' 마감이 3일 뒤(22일)야, D-3.", say(BRIEFING));
    }

    @Test
    void T_TALK_17_dueDay() {
        at("11-22", period("E사 지원서", 16, 22));
        assertEquals("오늘 할 일 1개 남았어. 오늘이 E사 지원서 마감이야! [E사 지원서]", say(BRIEFING) + " "
                + data.getBook().dayPlan(d(22)).dueToday().stream().map(Task::getTitle).toList());
    }

    @Test
    void T_TALK_18_dueThenTomorrow() {
        at("11-18", task("빨래", 18), task("과제", 19), period("E사 지원서", 16, 20));
        assertEquals("오늘 할 일 1개 남았어. 'E사 지원서' 마감이 모레(20일)야, D-2. 내일 '과제'가 있어.", say(BRIEFING));
    }

    @Test
    void T_TALK_19_periodOnly() {
        at("11-18", period("E사 지원서", 16, 22));
        assertEquals("오늘 하기로 한 일은 없어. E사 지원서는 22일까지야, 4일 남았어.", say(BRIEFING));
    }

    @Test
    void T_TALK_20_missedCopiesNotYesterday() {
        List<Task> copies = java.util.stream.IntStream.rangeClosed(16, 22).mapToObj(day -> new Task("운동" + day, day,
                Kind.TASK, "운동", d(day), null, 30, "", false, Category.OTHER, "s", Repeat.DAILY, null, null, false, null,
                0, 0, null, null)).toList();
        at("11-18", java.util.stream.Stream.concat(copies.stream(), java.util.stream.Stream.of(task("과제", 17)))
                .toArray(Task[]::new));
        assertEquals("오늘 할 일 1개 남았어. 어제 못 끝낸 일 1개는 달력에 남아 있어. 내일 '운동'이 있어.", say(BRIEFING));
    }

    @Test
    void T_TALK_24_plannedOnDueDay() {
        at("11-22", planned("E사 지원서", 16, 22, 22, 14));
        assertEquals("오늘 할 일 1개 남았어. 오늘이 E사 지원서 마감이야!", say(BRIEFING));
    }

    @Test
    void T_TALK_26_periodOnlyDay() {
        at("11-18", period("E사 지원서", 18, 22));
        assertEquals("11월 19일에 하기로 한 일은 없어. 기간 할 일 1개가 있어.", new PetTalk(data).say(OTHER_DATE, d(19)));
        assertEquals("오늘 하기로 한 일은 없어. E사 지원서는 22일까지야, 4일 남았어.", say(USUAL));
    }

    @Test
    void T_TALK_27_toldNotDue() {
        at("11-21", planned("E사 지원서", 16, 22, 20, 9), period("F사 서류", 16, 23));
        assertEquals("오늘 하기로 한 일은 없어. 어제 하기로 한 'E사 지원서'를 못 했어. 마감은 22일이야. 'F사 서류' 마감이 모레(23일)야, D-2.",
                say(BRIEFING));
    }

    @Test
    void E_TALK_2_dueInThreeDays() {
        at("11-18", period("E사 지원서", 16, 21));
        assertEquals("오늘 하기로 한 일은 없어. 'E사 지원서' 마감이 3일 뒤(21일)야, D-3.", say(BRIEFING));
    }

    @Test
    void E_TALK_3_nearestDueFirst() {
        at("11-18", period("가", 16, 21), period("나", 16, 20), period("다", 16, 20));
        assertEquals("오늘 하기로 한 일은 없어. '나' 마감이 모레(20일)야, D-2.", say(BRIEFING));
    }

    @Test
    void E_TALK_4_dueTodayBeforeTomorrow() {
        at("11-18", period("가", 16, 19), period("나", 16, 18));
        assertEquals("오늘 할 일 1개 남았어. 오늘이 나 마감이야!", say(BRIEFING));
    }

    @Test
    void E_TALK_5_donePeriodOnDueDay() {
        at("11-18", done(period("가", 16, 18), 18));
        assertEquals("오늘 할 일은 다 끝냈어!", say(BRIEFING));
    }

    @Test
    void E_TALK_6_dueNextMonth() {
        at("11-29", period("가", 29, 31));
        assertEquals("오늘 하기로 한 일은 없어. '가' 마감이 모레(1일)야, D-2.", say(BRIEFING));
    }

    @Test
    void E_TALK_7_allDoneWithPeriod() {
        at("11-18", done(task("가", 18), 18), period("나", 16, 25));
        assertEquals("오늘 할 일은 다 끝냈어! 오늘 할 일은 다 끝냈어!", say(BRIEFING) + " " + say(USUAL));
    }

    @Test
    void E_TALK_8_yesterdayTasksOnly() {
        at("11-18", fixed("알바", 17, 18), period("가", 16, 17));
        assertEquals("오늘은 할 일이 없어. 어제 못 끝낸 일 1개는 달력에 남아 있어. 아래 칸에 하나 적어 볼까?", say(BRIEFING));
    }

    @Test
    void E_TALK_9_tomorrowOrder() {
        at("11-18", task("가", 19), make(Kind.TASK, "나", 19, 10, null, null), fixed("다", 19, 9),
                done(make(Kind.TASK, "라", 19, 8, null, null), 18), period("마", 19, 25));
        assertEquals("오늘은 할 일이 없어. 내일 '나'가 있어.", say(BRIEFING));
    }

    @Test
    void E_TALK_10_plannedPeriodTomorrow() {
        at("11-18", planned("E사 지원서", 16, 25, 19, 10));
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", say(BRIEFING));
    }

    @Test
    void E_TALK_11_earliestMissedPlan() {
        at("11-18", planned("가", 16, 25, 17, 14), planned("나", 16, 25, 17, 9));
        assertEquals("오늘 하기로 한 일은 없어. 어제 하기로 한 '나'를 못 했어. 마감은 25일이야. 가는 25일까지야, 7일 남았어.", say(BRIEFING));
    }

    @Test
    void E_TALK_14_josaOfFullTitle() {
        String title = "2026 하반기 공채 자기소개서 1번 문항";
        at("11-18", planned(title, 16, 22, 17, 9), task(title, 19));
        assertEquals("오늘 하기로 한 일은 없어. 어제 하기로 한 '2026 하반기 공채 자기…'을 못 했어. 마감은 22일이야. 내일 '2026 하반기 공채 자기…'이 있어.",
                say(BRIEFING));
    }

    @Test
    void E_TALK_40_twoPeriods() {
        at("11-18", period("F사 서류", 16, 25), period("E사 지원서", 16, 22));
        assertEquals("오늘 하기로 한 일은 없어. E사 지원서는 22일까지야, 4일 남았어.", say(USUAL));
        assertEquals("이제 경험치는 내가 받을게! 오늘 하기로 한 일은 없어. E사 지원서는 22일까지야, 4일 남았어.", say(SELECTED));
        assertEquals("11월 19일에 하기로 한 일은 없어. 기간 할 일 2개가 있어.", new PetTalk(data).say(OTHER_DATE, d(19)));
    }

    @Test
    void E_TALK_41_firstAndLastDay() {
        at("11-18", period("E사 지원서", 20, 22));
        assertEquals("오늘은 할 일이 없어.", say(USUAL));
        assertEquals(List.of("11월 19일은 할 일이 없어.", "11월 20일에 하기로 한 일은 없어. 기간 할 일 1개가 있어.",
                "11월 21일에 하기로 한 일은 없어. 기간 할 일 1개가 있어.", "11월 22일 할 일은 1개야.", "11월 23일은 할 일이 없어."),
                List.of(19, 20, 21, 22, 23).stream().map(n -> new PetTalk(data).say(OTHER_DATE, d(n))).toList());
    }

    @Test
    void E_TALK_42_dayChangesAtFour() {
        at("11-20T03:59", period("E사 지원서", 20, 25));
        assertEquals("오늘은 할 일이 없어.", say(USUAL));
        at("11-20T04:00", period("E사 지원서", 20, 25));
        assertEquals("오늘 하기로 한 일은 없어. E사 지원서는 25일까지야, 5일 남았어.", say(USUAL));
        at("11-25T03:59", period("E사 지원서", 20, 25));
        assertEquals("오늘 하기로 한 일은 없어. E사 지원서는 25일까지야, 1일 남았어.", say(USUAL));
        at("11-25T04:00", period("E사 지원서", 20, 25));
        assertEquals("오늘 할 일 1개 남았어.", say(USUAL));
    }

    @Test
    void E_TALK_43_plannedPeriodsOnly() {
        at("11-18", planned("E사 지원서", 16, 22, 18, 15), planned("F사 서류", 16, 25, 19, 9));
        assertEquals("오늘 할 일 1개 남았어.", say(USUAL));
        assertEquals(List.of("11월 19일 할 일은 1개야.", "11월 20일은 할 일이 없어."),
                List.of(new PetTalk(data).say(OTHER_DATE, d(19)), new PetTalk(data).say(OTHER_DATE, d(20))));
    }

    @Test
    void E_TALK_44_briefingWithTomorrow() {
        at("11-18", period("F사 서류", 16, 25), task("통계 퀴즈", 19));
        assertEquals("오늘 하기로 한 일은 없어. 내일 '통계 퀴즈'가 있어.", say(BRIEFING));
        at("11-18", period("E사 지원서", 16, 21), period("F사 서류", 16, 25), task("통계 퀴즈", 19));
        assertEquals("오늘 하기로 한 일은 없어. 'E사 지원서' 마감이 3일 뒤(21일)야, D-3. 내일 '통계 퀴즈'가 있어.", say(BRIEFING));
    }

    @Test
    void E_TALK_45_briefingBeforePeriod() {
        at("11-18", period("E사 지원서", 19, 22));
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", say(BRIEFING));
        at("11-18", period("E사 지원서", 19, 21), task("통계 퀴즈", 19));
        assertEquals("오늘은 할 일이 없어. 'E사 지원서' 마감이 3일 뒤(21일)야, D-3. 내일 '통계 퀴즈'가 있어.", say(BRIEFING));
    }

    @Test
    void T_TALK_5_stageUp() {
        at("11-16", task("가", 16));
        data.activePet().setExp(230);
        assertEquals("잘했어! 레벨이 올랐어. 이제 Lv.4, 나 좀 자란 것 같아.", complete(data.getBook().getTasks().get(0)));
    }

    @Test
    void T_TALK_6_allDone() {
        at("11-16", task("가", 16));
        assertEquals("오늘 할 일을 다 끝냈어! 푹 쉬어.", complete(data.getBook().getTasks().get(0)));
    }

    @Test
    void T_TALK_7_uncompleteLevelDown() {
        at("11-16", task("가", 16));
        data.activePet().setExp(45);
        complete(data.getBook().getTasks().get(0));
        assertEquals("체크를 풀었어. -10P, 이제 Lv.1", uncomplete(data.getBook().getTasks().get(0)));
    }

    @Test
    void T_TALK_8_uncompleteCapped() {
        at("11-16", task("가", 16), task("나", 16));
        data.setRewardCount(d(16), 20);
        complete(data.getBook().getTasks().get(0));
        assertEquals("체크를 풀었어.", uncomplete(data.getBook().getTasks().get(0)));
    }

    @Test
    void T_TALK_16_allDoneWithPeriod() {
        Task laundry = task("빨래", 18);
        at("11-18", done(task("과제", 18), 18), laundry, period("E사 지원서", 16, 22));
        assertEquals("오늘 할 일 다 끝냈어! E사 지원서는 22일까지야, 4일 남았어.", complete(laundry));
    }

    @Test
    void E_TALK_15_levelUp() {
        Task first = task("가", 16);
        at("11-16", first, task("나", 16));
        data.activePet().setExp(40);
        assertEquals("잘했어! 레벨이 올랐어. 이제 Lv.2", complete(first));
    }

    @Test
    void E_TALK_16_capped() {
        Task first = task("가", 16);
        at("11-16", first, task("나", 16));
        data.setRewardCount(d(16), 20);
        assertEquals("잘했어! 오늘 보상은 다 받았지만 체크는 계속 돼.", complete(first));
    }

    @Test
    void E_TALK_17_cappedBeforeAllDone() {
        Task only = task("가", 16);
        at("11-16", only);
        data.setRewardCount(d(16), 20);
        assertEquals("잘했어! 오늘 보상은 다 받았지만 체크는 계속 돼.", complete(only));
    }

    @Test
    void E_TALK_18_completed() {
        Task first = task("가", 16);
        at("11-16", first, task("나", 16));
        assertEquals("잘했어! +10P", complete(first));
    }

    @Test
    void E_TALK_19_yesterdayAfterAllDone() {
        Task yesterday = task("어제", 15);
        at("11-16", done(task("가", 16), 16), yesterday);
        assertEquals("잘했어! +10P", complete(yesterday));
    }

    @Test
    void E_TALK_20_fixedLast() {
        Task fixed = fixed("실습", 16, 9);
        at("11-16", fixed);
        assertEquals("오늘 할 일을 다 끝냈어! 푹 쉬어.", complete(fixed));
    }

    @Test
    void E_TALK_21_uncompleteSameLevel() {
        Task first = task("가", 16);
        at("11-16", first);
        complete(first);
        assertEquals("체크를 풀었어. -10P", uncomplete(first));
    }

    @Test
    void T_TALK_21_weeklyAdded() {
        at("11-16");
        Task first = repeat(Kind.FIXED, "편의점 알바", d(16), 18, Repeat.weekly(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), d(26));
        assertEquals("17일(화)부터 화, 목마다 넣었어요", say(WEEKLY_ADDED, first));
    }

    @Test
    void T_TALK_23_addedTodayAndOtherDays() {
        Task report = task("통계 레포트", 16);
        Task bank = task("은행 서류", 20);
        Task gym = task("운동", 17);
        at("11-16", task("과제", 16), report, bank, gym);
        assertEquals("'통계 레포트' 넣었구나! 오늘 남은 일 2개야. '은행 서류' 11/20에 넣었어. '운동' 11/17에 넣었어.",
                say(ADDED, report) + " " + say(ADDED, bank) + " " + say(ADDED, gym));
    }

    @Test
    void T_TALK_25_fixedAddedToday() {
        Task lecture = fixed("자료구조", 16, 9);
        at("11-16", lecture);
        assertEquals("'자료구조' 넣었구나! 오늘 남은 일 1개야.", say(ADDED, lecture));
    }

    @Test
    void T_TALK_26_periodAdded() {
        Task apply = period("E사 지원서", 18, 22);
        at("11-18", apply);
        assertEquals("'E사 지원서' 넣었구나! 22일까지야.", say(ADDED, apply));
    }

    @Test
    void T_TALK_28_weekStartSunday() {
        at("11-16");
        data.setWeekStart(DayOfWeek.SUNDAY);
        Task first = repeat(Kind.TASK, "운동", d(16), null, Repeat.weekly(DayOfWeek.TUESDAY, DayOfWeek.SUNDAY), d(30));
        assertEquals("17일(화)부터 일, 화마다 넣었어요", say(WEEKLY_ADDED, first));
    }

    @Test
    void T_TALK_29_otherMonth() {
        at("11-30");
        Task first = repeat(Kind.TASK, "운동", d(30), null, Repeat.weekly(DayOfWeek.TUESDAY), LocalDate.of(2026, 12, 28));
        assertEquals("12월 1일(화)부터 화마다 넣었어요", say(WEEKLY_ADDED, first));
    }

    @Test
    void E_TALK_22_periodOtherDay() {
        Task later = period("가", 20, 25);
        at("11-16", later);
        assertEquals("'가' 넣었구나! 25일까지야.", say(ADDED, later));
    }

    @Test
    void E_TALK_23_longTitle() {
        Task item = task("2026 하반기 공채 자기소개서 1번 문항", 16);
        at("11-16", item);
        assertEquals("'2026 하반기 공채 자기…' 넣었구나! 오늘 남은 일 1개야.", say(ADDED, item));
    }

    @Test
    void E_TALK_24_nextMonth() {
        Task item = task("가", 31);
        at("11-30", item);
        assertEquals("'가' 12/1에 넣었어.", say(ADDED, item));
    }

    @Test
    void E_TALK_25_dailyRepeat() {
        at("11-16");
        assertEquals("'물 마시기' 넣었구나! 오늘 남은 일 1개야.", say(ADDED, repeat(Kind.TASK, "물 마시기", d(16), null,
                Repeat.DAILY, d(20))));
    }

    @Test
    void E_TALK_26_nextYear() {
        at("12-28");
        Task first = repeat(Kind.TASK, "운동", LocalDate.of(2026, 12, 28), null, Repeat.weekly(DayOfWeek.FRIDAY),
                LocalDate.of(2027, 1, 15));
        assertEquals("1월 1일(금)부터 금마다 넣었어요", say(WEEKLY_ADDED, first));
    }

    @Test
    void T_TALK_13_adopted() {
        at("11-16");
        assertEquals("안녕, 나는 바둑이야. 이제 경험치는 내가 받을게!",
                new PetTalk(data).say(ADOPTED, new PetState(PetKind.DOG, "바둑이")));
    }

    @Test
    void E_TALK_27_renamedDigit() {
        petName = "펫1";
        at("11-16");
        assertEquals("이제 내 이름은 펫1이야.", new PetTalk(data).say(RENAMED, data.activePet()));
    }

    @Test
    void E_TALK_28_selected() {
        at("11-16", task("가", 16), task("나", 16));
        assertEquals("이제 경험치는 내가 받을게! 오늘 할 일 2개 남았어.", say(SELECTED));
    }

    @Test
    void E_TALK_29_fixedLines() {
        at("11-16");
        assertEquals("출석했어! +20P|예시를 지웠어. 수업부터 넣어 볼까?|", say(ATTENDED) + "|" + say(SAMPLES_CLEARED) + "|"
                + say(PET_ROOM));
    }

    @Test
    void E_TALK_30_bought() {
        at("11-16");
        assertEquals("털실 공 고마워!", new PetTalk(data).say(Situation.BOUGHT, ItemId.YARN_BALL));
    }

    @Test
    void E_TALK_31_scheduleHint() {
        at("11-16");
        assertEquals("이번 주 남은 날의 시각 없는 할 일이 3개 있어. 자동 배치를 눌러 볼래? 지금 자동 배치할 할 일은 없어.",
                new PetTalk(data).say(SCHEDULE_HINT, 3) + " " + new PetTalk(data).say(SCHEDULE_HINT, 0));
    }

    @Test
    void E_TALK_32_wrongArguments() {
        at("11-16", task("가", 16));
        assertThrows(IllegalArgumentException.class, () -> say(COMPLETED));
        assertThrows(IllegalArgumentException.class, () -> say(BRIEFING, data.getBook().getTasks().get(0)));
    }
}
