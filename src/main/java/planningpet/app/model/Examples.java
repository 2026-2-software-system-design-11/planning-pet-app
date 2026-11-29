package planningpet.app.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import planningpet.common.model.Rules;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DefaultDates;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.schedule.model.TaskDraft;

/** 06 31번(D-74). 첫 실행의 "예시로 둘러보기"가 넣는 예시 일정. 목 데이터를 오늘과 이번 주 날짜에 맞춘 것이다. */
public final class Examples {
    private Examples() {
    }

    /**
     * 오늘과 오늘이 든 주에 맞춰 예시 일정을 넣고 그 id를 sampleIds에, 넣을 때의 모양을 sampleLooks에 넣는다. 포인트, 경험치,
     * 아이템, 출석은 건드리지 않는다. 저장과 알림은 부르는 쪽의 change가 한다.
     */
    public static void fill(AppData data) {
        TaskBook book = data.getBook();
        LocalDate today = data.today();
        LocalDate week = Rules.weekStart(today, data.getWeekStart());
        Set<String> ids = new LinkedHashSet<>(data.getSampleIds());
        // D-94: 수업은 그 주 첫날부터 4주 요일 반복이라 어느 요일에 시작해도 앞으로의 주에 보인다.
        lecture(book, ids, "자료구조", week, 9, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        lecture(book, ids, "운영체제", week, 10, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY);
        // 06 31번: 끝낸 예시에도 보상은 없다. 받은 포인트와 경험치가 0이라 받은 날은 null이다.
        task(book, ids, "알고리즘 과제 2번", today, LocalTime.of(10, 0), 60, "", Category.STUDY).finish(today, 0, 0, null);
        task(book, ids, "자소서 초안", today, LocalTime.of(14, 0), 90, "1번 문항 먼저 쓰기", Category.PROJECT);
        task(book, ids, "토익 단어", today, null, 30, "", Category.STUDY);
        task(book, ids, "은행 서류", today.plusDays(1), null, 30, "", Category.OTHER);
        add(book, ids, new TaskDraft(Kind.TASK, "E사 지원서", Category.PROJECT, today,
                DefaultDates.dueFor(today, data.getWeekStart()), null, 120, "", null, null, false, null, null, false));
        // D-94: 넣을 때의 모양을 적어 두고, 사용자가 고친 예시는 예시 지우기가 남긴다.
        Map<String, SampleLook> looks = new LinkedHashMap<>(data.getSampleLooks());
        book.getTasks().stream().filter(t -> ids.contains(t.getId())).forEach(t -> looks.put(t.getId(), look(t)));
        data.setSamples(ids, looks);
    }

    /** 고친 예시인지 견주는 모양: 제목, 시작 시각(다음 날 포함), 메모, 날짜(D-94). */
    static SampleLook look(Task t) {
        return new SampleLook(t.getTitle(), t.getStartTime(), t.isNextDay(), t.getMemo(), t.getDate());
    }

    /**
     * 06 31번(D-94). 사용자가 제목, 시작 시각(다음 날 포함), 메모, 날짜 가운데 하나라도 고친 예시인가. 체크, 유형, 걸리는 시간은 보지
     * 않는다. sampleLooks에 모양이 없으면 고치지 않은 것이다(프로토타입과 같다).
     */
    public static boolean edited(AppData data, Task t) {
        SampleLook was = data.getSampleLooks().get(t.getId());
        return was != null && !was.equals(look(t));
    }

    /** 남은 예시 일정: sampleIds에 있고 아직 있으며 고치지 않은 일정(06 31번). 홈의 예시 띠, 설정의 수, 예시 지우기가 쓴다. */
    public static List<Task> samples(AppData data) {
        return data.getBook().getTasks().stream()
                .filter(t -> data.getSampleIds().contains(t.getId()) && !edited(data, t)).toList();
    }

    /** 고정 일정(학업) 75분을 그 주 첫날부터 4주 동안 고른 요일마다 넣는다. */
    private static void lecture(TaskBook book, Set<String> ids, String title, LocalDate week, int hour,
            DayOfWeek... days) {
        add(book, ids, new TaskDraft(Kind.FIXED, title, Category.STUDY, week, null, LocalTime.of(hour, 0), 75, "",
                Repeat.weekly(days), week.plusDays(27), false, null, null, false));
    }

    private static Task task(TaskBook book, Set<String> ids, String title, LocalDate date, LocalTime start,
            int minutes, String memo, Category category) {
        return add(book, ids, new TaskDraft(Kind.TASK, title, category, date, null, start, minutes, memo, null, null,
                false, null, null, false));
    }

    /** 일정(반복이면 사본마다)을 넣고 그 id를 ids에 적는다. 첫 사본을 돌려준다. */
    private static Task add(TaskBook book, Set<String> ids, TaskDraft draft) {
        List<Task> made = book.add(draft);
        made.forEach(t -> ids.add(t.getId()));
        return made.get(0);
    }
}
