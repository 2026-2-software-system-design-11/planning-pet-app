package planningpet.schedule.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import planningpet.common.model.AppDay;
import planningpet.common.model.Words;

/**
 * scheduleParser(06 33번)가 읽은 일정 값(D-16의 칸). 읽지 못한 칸은 null이다. date가 null이면 고른 날에 넣고(D-119 Q1), start는 앱
 * 하루의 분(D-77, 28:00 이후면 다음 달력 날의 시각)이며, dueDate가 있으면 date부터 그날까지의 기간 할 일이다.
 */
public record Parsed(String title, LocalDate date, Integer start, Integer minutes, LocalDate dueDate, Repeat repeat) {
    /** 빠른 추가의 초안. 날짜가 없으면 selected, 걸리는 시간이 없으면 칩의 분이다. 종류는 할 일, 유형은 기타다(D-54). */
    public TaskDraft draft(LocalDate selected, int chipMinutes, LocalDate today) {
        LocalDate day = date != null ? date : selected;
        Integer at = start;
        if (at != null && at >= Task.DAY_END) {
            // D-98: "밤 4시"는 다음 달력 날의 04:00이다.
            day = day.plusDays(1);
            at -= Task.DAY;
        }
        LocalTime time = at == null ? null : LocalTime.of(at % Task.DAY / 60, at % 60);
        boolean next = at != null && at >= Task.DAY;
        LocalDate end = repeat == null ? null : DefaultDates.repeatEndFor(Kind.TASK, day);
        return new TaskDraft(Kind.TASK, title, Category.OTHER, day, dueDate, time, minutes != null ? minutes : chipMinutes,
                "", repeat, end, next, null, today, false);
    }

    /**
     * 칠 때 칸 아래에 보일 글(06 33번 미리 보기, D-119 Q5, Q14). 읽은 것이 없으면 null. 반복 요일은 한 주 시작부터 적는다(D-91).
     */
    public String preview(LocalDate selected, int chipMinutes, LocalDateTime now, DayOfWeek weekStart) {
        if (!read()) {
            return null;
        }
        TaskDraft d = draft(selected, chipMinutes, AppDay.of(now));
        Integer s = d.startMinute();
        String said = (s == null ? "" : " " + Task.hhmm(s) + (s >= Task.DAY ? "(다음 날)" : ""))
                + (minutes == null ? "" : ", " + minutes + "분");
        String to = said.isEmpty() ? "" : said.endsWith(")") ? "로" : Words.josa(said, "으로", "로");
        String text;
        if (dueDate != null) {
            text = day(d.date()) + "부터 " + day(dueDate) + "까지 기간 할 일로 넣어요";
        } else if (repeat != null) {
            String how = repeat.daily() ? "매일" : "매주 " + repeat.text(weekStart);
            text = day(d.date()) + "부터 " + how + said + to + " 넣어요. " + day(d.repeatEnd()) + "에 끝나요";
        } else {
            text = day(d.date()) + said + (said.isEmpty() ? "에" : to) + " 넣어요";
        }
        return past(d, now) ? text + ". 지금보다 전이에요" : text;
    }

    private boolean read() {
        return date != null || start != null || minutes != null;
    }

    /** 미리 보기가 지금보다 전이라고 알리는가. */
    public boolean warned(LocalDate selected, int chipMinutes, LocalDateTime now) {
        return read() && past(draft(selected, chipMinutes, AppDay.of(now)), now);
    }

    private boolean past(TaskDraft d, LocalDateTime now) {
        Integer s = d.startMinute();
        LocalDate last = dueDate != null ? dueDate : d.date();
        LocalDateTime at = s == null || dueDate != null ? last.plusDays(1).atTime(4, 0) : last.atStartOfDay().plusMinutes(s);
        return at.isBefore(now);
    }

    /** "11월 15일(일)". */
    private static String day(LocalDate d) {
        return d.getMonthValue() + "월 " + d.getDayOfMonth() + "일(" + "월화수목금토일".charAt(d.getDayOfWeek().getValue() - 1) + ")";
    }
}
