package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * scheduleParser(06 33번)가 읽은 일정 값(D-16의 칸). 읽지 못한 칸은 null이다. date가 null이면 고른 날에 넣고(D-119 Q1), start는 앱
 * 하루의 분(D-77)이며, dueDate가 있으면 date부터 그날까지의 기간 할 일이다.
 */
public record Parsed(String title, LocalDate date, Integer start, Integer minutes, LocalDate dueDate, Repeat repeat) {
    /** 빠른 추가의 초안. 날짜가 없으면 selected, 걸리는 시간이 없으면 칩의 분이다. 종류는 할 일, 유형은 기타다(D-54). */
    public TaskDraft draft(LocalDate selected, int chipMinutes, LocalDate today) {
        LocalDate day = date != null ? date : selected;
        LocalTime time = start == null ? null : LocalTime.of(start % Task.DAY / 60, start % 60);
        boolean next = start != null && start >= Task.DAY;
        LocalDate end = repeat == null ? null : DefaultDates.repeatEndFor(Kind.TASK, day);
        return new TaskDraft(Kind.TASK, title, Category.OTHER, day, dueDate, time, minutes != null ? minutes : chipMinutes,
                "", repeat, end, next, null, today, false);
    }
}
