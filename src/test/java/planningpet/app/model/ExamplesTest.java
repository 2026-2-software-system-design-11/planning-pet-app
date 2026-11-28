package planningpet.app.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DayPlan;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;

/** 06 31번의 fill 몫과 docs/porting/examples.md C5a, C5b의 E-EX 경계. */
class ExamplesTest {
    /** now에 멈춘 시계와 한 주 시작 week로 예시를 넣은 앱 데이터. */
    private static AppData filled(String now, DayOfWeek week) {
        AppData data = Apps.data(now);
        data.setWeekStart(week);
        Examples.fill(data);
        return data;
    }

    private static Task find(AppData data, String title) {
        return data.getBook().getTasks().stream().filter(t -> t.getTitle().equals(title)).findFirst().orElseThrow();
    }

    /** 고정 일정 사본의 "제목 날짜", 날짜 순. */
    private static List<String> lectures(AppData data) {
        return data.getBook().getTasks().stream().filter(t -> t.getKind() == Kind.FIXED)
                .sorted((a, b) -> a.getDate().compareTo(b.getDate()))
                .map(t -> t.getTitle() + " " + t.getDate()).toList();
    }

    private static List<String> titles(List<Task> tasks) {
        return tasks.stream().map(Task::getTitle).toList();
    }

    @Test
    void T_EX_1_fill() {
        AppData data = filled("2026-11-18T10:00", DayOfWeek.MONDAY);
        List<Task> tasks = data.getBook().getTasks();
        assertEquals(21, tasks.size());
        assertEquals(tasks.stream().map(Task::getId).collect(Collectors.toSet()), data.getSampleIds());
        List<String> fixed = lectures(data);
        assertEquals(16, fixed.size());
        assertEquals("자료구조 2026-11-16", fixed.get(0));
        assertEquals("운영체제 2026-12-10", fixed.get(15));
        DayPlan plan = data.getBook().dayPlan(d(18));
        assertEquals(List.of("자료구조", "알고리즘 과제 2번", "자소서 초안"), titles(plan.timed()));
        assertEquals(List.of("토익 단어"), titles(plan.untimed()));
        assertEquals(List.of("E사 지원서"), titles(plan.period()));
        assertEquals(List.of(), plan.dueToday());
        assertEquals(d(22), find(data, "E사 지원서").getDueDate());
        assertEquals(0, data.getPoints());
    }

    @Test
    void T_EX_5_sundayStart() {
        AppData data = filled("2026-11-22T10:00", DayOfWeek.MONDAY);
        List<String> shown = new ArrayList<>();
        for (int day = 23; day <= 29; day++) {
            data.getBook().dayPlan(d(day)).timed().forEach(t -> shown.add(t.getTitle() + " " + t.getDate()));
        }
        assertEquals(List.of("자료구조 2026-11-23", "운영체제 2026-11-24", "자료구조 2026-11-25", "운영체제 2026-11-26"),
                shown);
    }

    @Test
    void E_EX_1_weekStartsSunday() {
        AppData wed = filled("2026-11-18T10:00", DayOfWeek.SUNDAY);
        assertEquals("자료구조 2026-11-16", lectures(wed).get(0));
        assertEquals("운영체제 2026-12-10", lectures(wed).get(15));
        assertEquals(d(21), find(wed, "E사 지원서").getDueDate());
        AppData sun = filled("2026-11-22T10:00", DayOfWeek.SUNDAY);
        assertEquals("자료구조 2026-11-23", lectures(sun).get(0));
        assertEquals("운영체제 2026-12-17", lectures(sun).get(15));
        assertEquals(d(28), find(sun, "E사 지원서").getDueDate());
    }

    @Test
    void E_EX_2_sampleLooks() {
        AppData data = filled("2026-11-18T10:00", DayOfWeek.MONDAY);
        assertEquals(data.getSampleIds(), data.getSampleLooks().keySet());
        for (Task t : data.getBook().getTasks()) {
            assertEquals(new SampleLook(t.getTitle(), t.getStartTime(), t.isNextDay(), t.getMemo(), t.getDate()),
                    data.getSampleLooks().get(t.getId()), t.getTitle());
        }
        assertEquals(new SampleLook("자소서 초안", LocalTime.of(14, 0), false, "1번 문항 먼저 쓰기", d(18)),
                data.getSampleLooks().get(find(data, "자소서 초안").getId()));
        assertEquals(new SampleLook("E사 지원서", null, false, "", d(18)),
                data.getSampleLooks().get(find(data, "E사 지원서").getId()));
        assertEquals(new SampleLook("은행 서류", null, false, "", d(19)),
                data.getSampleLooks().get(find(data, "은행 서류").getId()));
    }

    @Test
    void E_EX_3_finishedSampleHasNoReward() {
        AppData data = Apps.data("2026-11-18T10:00");
        data.setPoints(30);
        data.setRewardCount(d(18), 3);
        data.setAttendanceDay(d(17));
        Examples.fill(data);
        Task algo = find(data, "알고리즘 과제 2번");
        assertTrue(algo.isDone());
        assertEquals(d(18), algo.getDoneDay());
        assertEquals("0 0", algo.getRewardPoints() + " " + algo.getRewardExp());
        assertNull(algo.getRewardDay());
        assertNull(algo.getRewardPet());
        assertEquals(1, data.getBook().getTasks().stream().filter(Task::isDone).count());
        assertEquals("30 3 0", data.getPoints() + " " + data.getRewardCount() + " " + data.activePet().getExp());
        assertEquals(d(17), data.getAttendanceDay());
        assertEquals(Set.of(), data.getOwnedItems());
    }

    @Test
    void E_EX_4_appDayEnd() {
        AppData data = filled("2026-11-19T03:59", DayOfWeek.MONDAY);
        assertEquals(d(18), find(data, "알고리즘 과제 2번").getDate());
        assertEquals(d(18), find(data, "알고리즘 과제 2번").getDoneDay());
        assertEquals(d(19), find(data, "은행 서류").getDate());
        assertEquals(d(22), find(data, "E사 지원서").getDueDate());
        assertEquals("자료구조 2026-11-16", lectures(data).get(0));
    }

    @Test
    void E_EX_5_lastDayOfWeek() {
        AppData mon = filled("2026-11-22T10:00", DayOfWeek.MONDAY);
        assertEquals(d(22), find(mon, "E사 지원서").getDate());
        assertEquals(d(29), find(mon, "E사 지원서").getDueDate());
        assertEquals(d(28), find(filled("2026-11-21T10:00", DayOfWeek.SUNDAY), "E사 지원서").getDueDate());
    }

    /** 넣을 때 자소서 초안 14:00, 메모 "1번 문항 먼저 쓰기", 11-18이던 예시. */
    private static Tasks.Spec essay(String id) {
        return task("자소서 초안", d(18)).id(id).at("14:00").memo("1번 문항 먼저 쓰기");
    }

    @Test
    void E_EX_6_edited() {
        List<Task> edited = List.of(task("내 자소서", d(18)).id("제목").at("14:00").memo("1번 문항 먼저 쓰기").task(),
                essay("시작").at("15:00").task(), essay("다음 날").nextDay().task(), essay("메모").memo("2번 문항부터").task(),
                task("자소서 초안", d(19)).id("날짜").at("14:00").memo("1번 문항 먼저 쓰기").task());
        List<Task> kept = List.of(essay("같음").task(), essay("체크").done(d(18)).task(),
                essay("유형").category(Category.STUDY).task(), essay("시간").minutes(120).task(), essay("모양 없음").task());
        AppData data = Apps.data("2026-11-18T10:00");
        SampleLook was = new SampleLook("자소서 초안", LocalTime.of(14, 0), false, "1번 문항 먼저 쓰기", d(18));
        Map<String, SampleLook> looks = new HashMap<>();
        List.of("제목", "시작", "다음 날", "메모", "날짜", "같음", "체크", "유형", "시간").forEach(id -> looks.put(id, was));
        data.setSamples(Set.of("모양 없음"), looks);
        edited.forEach(t -> assertTrue(Examples.edited(data, t), t.getId()));
        kept.forEach(t -> assertFalse(Examples.edited(data, t), t.getId()));
    }

    @Test
    void E_EX_7_samplesLeft() {
        AppData data = filled("2026-11-18T10:00", DayOfWeek.MONDAY);
        assertEquals(21, Examples.samples(data).size());
        data.getBook().add(task("과제", d(18)).draft());
        assertEquals(21, Examples.samples(data).size());
        data.getBook().delete(find(data, "토익 단어"), DeleteScope.ONLY_THIS);
        assertEquals(20, Examples.samples(data).size());
        AppData other = filled("2026-11-18T10:00", DayOfWeek.MONDAY);
        Task essay = find(other, "자소서 초안");
        other.getBook().update(essay, task("내 자소서", d(18)).at("14:00").minutes(90).memo("1번 문항 먼저 쓰기")
                .category(Category.PROJECT).draft(), EditScope.ONLY_THIS);
        assertEquals(20, Examples.samples(other).size());
        assertFalse(Examples.samples(other).contains(essay));
    }
}
