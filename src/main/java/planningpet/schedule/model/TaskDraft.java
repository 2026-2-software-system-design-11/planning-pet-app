package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import planningpet.common.model.Words;
import planningpet.schedule.model.FieldError.Id;

/**
 * 일정 입력 창에 쓴 값(06 2번 입력). 기간 안에 하기를 켜지 않았으면 dueDate는 null이다. placed는 수정하는 기간 할 일에 시각을
 * 정해 둔 날, today는 앱의 오늘이고 없으면 null이다(D-99). 반복하지 않으면 repeat와 repeatEnd는 null이다. editing은 수정
 * 창의 값인지다(D-42). timeOnly는 시각 고치기 창의 값인지이고, 그 창의 값의 날짜는 옮겨 갈 날이다(06 4번, D-32, D-98).
 * seen은 창을 열 때 기간 할 일이 놓여 있던 시작(앱 하루의 분)이고 덮은 칸을 잴 때만 본다(D-148). 놓여 있지 않았으면 null이다.
 */
public record TaskDraft(Kind kind, String title, Category category, LocalDate date, LocalDate dueDate,
        LocalTime startTime, int durationMinutes, String memo, Repeat repeat, LocalDate repeatEnd, boolean nextDay,
        LocalDate placed, LocalDate today, boolean editing, boolean timeOnly, Integer seen) {
    /** 끝이 다음 날 04:00을 넘을 때의 문장(D-77). 자정을 넘는 것은 막지 않는다. */
    public static final String END_PROBLEM = "다음 날 04:00까지 끝나야 해요";

    /** 추가 창과 수정 창의 값. timeOnly는 false다. */
    public TaskDraft(Kind kind, String title, Category category, LocalDate date, LocalDate dueDate,
            LocalTime startTime, int durationMinutes, String memo, Repeat repeat, LocalDate repeatEnd, boolean nextDay,
            LocalDate placed, LocalDate today, boolean editing) {
        this(kind, title, category, date, dueDate, startTime, durationMinutes, memo, repeat, repeatEnd, nextDay, placed,
                today, editing, false);
    }

    /** seen이 없는 값. */
    public TaskDraft(Kind kind, String title, Category category, LocalDate date, LocalDate dueDate,
            LocalTime startTime, int durationMinutes, String memo, Repeat repeat, LocalDate repeatEnd, boolean nextDay,
            LocalDate placed, LocalDate today, boolean editing, boolean timeOnly) {
        this(kind, title, category, date, dueDate, startTime, durationMinutes, memo, repeat, repeatEnd, nextDay, placed,
                today, editing, timeOnly, null);
    }

    /**
     * 저장해 둔 일의 값(D-131). 수정 창처럼 기간 할 일의 날짜는 첫날, placed는 정해 둔 날이고, 시작 시각은 정해 둔 그대로다. 끝낸 일과 마감이
     * 지난 일은 앱의 오늘 now를 검사하지 않는다(D-99).
     */
    public static TaskDraft of(Task t, LocalDate now) {
        return new TaskDraft(t.getKind(), t.getTitle(), t.getCategory(), t.period() ? t.getStartDay() : t.getDate(),
                t.getDueDate(), t.getStartTime(), t.getDurationMinutes(), t.getMemo(), null, null, t.isNextDay(),
                t.period() && t.timed() ? t.getDate() : null, t.isDone() || t.pastDue(now) ? null : now, true);
    }

    /**
     * 06 4번 칸마다 고르기(D-131). 이 창 값에서 창을 열 때의 값 opened와 같은 칸은 최신 값 latest로 바꾼 값이다. 시작 시각은 놓을 날과
     * 함께 다니고, 그날이 합친 기간 밖이면 넣지 않는다(S298). 합친 값이 2번 검사에 걸리면 이 창 값 그대로다(blocked).
     */
    TaskDraft onto(TaskDraft opened, TaskDraft latest) {
        Merged m = merge(opened, latest);
        return m.problems.isEmpty() ? m.value : this;
    }

    /** 저장하지 않고 창에 보일 합친 값(06 4번, D-146). 저장할 수 있으면 null이다. */
    TaskDraft blocked(TaskDraft opened, TaskDraft latest) {
        Merged m = merge(opened, latest);
        return m.problems.isEmpty() ? null : m.value;
    }

    /** 이 창이 넣은 시각이 합친 기간 밖이라 들어가지 않는가(S298, S561, S572). */
    boolean leavesTime(TaskDraft opened, TaskDraft latest) {
        return merge(opened, latest).left;
    }

    /** left는 이 창이 넣은 시각이 기간 밖이라 들어가지 않았는가. */
    private record Merged(TaskDraft value, List<FieldError> problems, boolean left) {
    }

    private Merged merge(TaskDraft opened, TaskDraft latest) {
        boolean day = !date.equals(opened.date);
        LocalDate first = timeOnly || !day ? latest.date : date;
        LocalDate due = timeOnly || Objects.equals(dueDate, opened.dueDate) ? latest.dueDate : dueDate;
        boolean timed = !Objects.equals(startMinute(), opened.startMinute()) || timeOnly && day;
        // 기간을 끈 수정 창은 창을 열 때 놓여 있던 시각을 뺀다(06 4번). 놓여 있지 않았으면 다른 앱이 정한 날과 시각이다(S303).
        TaskDraft time = timed || due == null && latest.dueDate != null && opened.placed != null ? this : latest;
        if (!timeOnly && due == null && !day && time == latest && latest.placed != null) {
            first = latest.placed;
        }
        LocalDate kept = latest.placed != null ? latest.placed : latest.date;
        // 시각 고치기 창에는 날짜 칸이 없어, 옮긴 날이 아니면 기간 할 일일 때만 창의 날이다.
        LocalDate on = time == latest ? kept : timeOnly && !day && opened.dueDate == null && due == null ? first
                : due != null && placed != null ? placed : date;
        // 이 창이 바꾼 시각은 이 창의 날짜가 마감보다 후라 어차피 막힐 때도 남는다. 마감을 고치면 그날에 놓인다(S542).
        boolean waits = !timeOnly && time == this && due != null && due.isBefore(first) && !on.isBefore(first);
        boolean outside = due != null && time.startTime != null && !waits && (on.isBefore(first) || on.isAfter(due));
        boolean left = outside && time == this;
        if (outside) {
            time = latest.dueDate == null ? null : latest;
            on = kept;
        }
        boolean put = time != null && time.startTime != null;
        TaskDraft out = new TaskDraft(kind, pick(title, opened.title, latest.title), pick(category, opened.category, latest.category),
                timeOnly ? on : first, timeOnly ? null : due, put ? time.startTime : null,
                pick(durationMinutes, opened.durationMinutes, latest.durationMinutes), pick(memo, opened.memo, latest.memo),
                repeat, repeatEnd, put && time.nextDay, !timeOnly && put && due != null ? on : null, latest.today, editing, timeOnly);
        // 수정 창은 기간 할 일의 시각을 보지 않는다. 최신 값과 같은 자리도 검사하지 않는다.
        boolean same = put && Objects.equals(time.startMinute(), latest.startMinute()) && on.equals(latest.placed);
        boolean keeps = !timeOnly && due != null && (time == latest || same);
        return new Merged(out, out.validate().stream().filter(e -> !keeps || !e.field().equals("시작 시각")).toList(), left);
    }

    private static <T> T pick(T mine, T opened, T latest) {
        return mine.equals(opened) ? latest : mine;
    }

    /**
     * 떠 있는 수정 창이 다른 앱의 저장을 따라간 열 때의 값(S249). opened에서 이 창이 건드리지 않은 칸만 최신 값 latest다. 기간을 켠 것이
     * 다르면 자리와 걸리는 시간은 이 창이 자리를 건드리지 않았을 때만 함께 따라간다(D-146). placeKept와 minutesKept는 그 칸을 두는가다.
     * 기간을 켠 창에는 놓인 날과 시각이 보이지 않아, 이 창이 열린 뒤 놓인 것은 보지 않은 것으로 둔다(S303).
     */
    public TaskDraft follow(TaskDraft opened, TaskDraft latest, boolean placeKept, boolean minutesKept) {
        boolean day = date.equals(opened.date);
        boolean last = Objects.equals(dueDate, opened.dueDate);
        boolean at = Objects.equals(startMinute(), opened.startMinute());
        boolean on = dueDate != null;
        if (on != (opened.dueDate != null) || on != (latest.dueDate != null)) {
            day &= last && at && !placeKept;
            last = day;
            at = day;
            minutesKept |= !day;
        }
        day &= !placeKept;
        at &= !placeKept;
        Integer shown = latest.dueDate == null ? latest.startMinute() : opened.dueDate == null ? null : opened.seen;
        LocalTime start = latest.dueDate == null ? latest.startTime : null; // 기간을 켠 창은 시작 시각을 보이지 않는다.
        return new TaskDraft(kind, pick(title, opened.title, latest.title, opened.title), pick(category, opened.category, latest.category, opened.category),
                day ? latest.date : opened.date, last && !placeKept ? latest.dueDate : opened.dueDate, at ? start : opened.startTime,
                !minutesKept && durationMinutes == opened.durationMinutes ? latest.durationMinutes : opened.durationMinutes,
                pick(memo, opened.memo, latest.memo, opened.memo), opened.repeat, opened.repeatEnd, at ? start != null && latest.nextDay : opened.nextDay,
                at && opened.placed != null ? latest.placed : opened.placed, opened.today, opened.editing, opened.timeOnly, at ? shown : opened.seen);
    }

    private static <T> T pick(T mine, T opened, T latest, T touched) {
        return mine.equals(opened) ? latest : touched;
    }

    /** 창을 열 때의 값 opened에서 자리(날짜, 시각, 기간)를 바꿨거나 걸리는 시간을 늘렸는가(D-141). 시각 고치기 창에는 기간 칸이 없다. */
    public boolean moves(TaskDraft opened) {
        return !date.equals(opened.date) || !Objects.equals(startMinute(), opened.startMinute())
                || durationMinutes > opened.durationMinutes || !timeOnly && !Objects.equals(dueDate, opened.dueDate);
    }

    /** 날짜만 day인 값. */
    public TaskDraft on(LocalDate day) {
        return new TaskDraft(kind, title, category, day, dueDate, startTime, durationMinutes, memo, repeat, repeatEnd, nextDay,
                placed, today, editing, timeOnly, seen);
    }

    /** 시작 시각만 at인 값. */
    public TaskDraft at(LocalTime at) {
        return new TaskDraft(kind, title, category, date, dueDate, at, durationMinutes, memo, repeat, repeatEnd, nextDay, placed,
                today, editing, timeOnly, seen);
    }

    /** 놓여 있던 시작만 at인 값. */
    public TaskDraft seen(Integer at) {
        return new TaskDraft(kind, title, category, date, dueDate, startTime, durationMinutes, memo, repeat, repeatEnd, nextDay,
                placed, today, editing, timeOnly, at);
    }

    /** 앱 하루의 시작 분(D-77). 시각이 없으면 null. */
    public Integer startMinute() {
        return startTime == null ? null : (nextDay ? Task.DAY : 0) + startTime.getHour() * 60 + startTime.getMinute();
    }

    /**
     * 06 2번 검사. 칸 순서(제목, 마감, 시작 시각, 걸리는 시간, 메모, 반복)로 모두 담는다. 비어 있으면 저장할 수 있다. 글자 수는 코드 포인트로
     * 센다(06 읽는 법).
     */
    public List<FieldError> validate() {
        List<FieldError> out = new ArrayList<>();
        String stripped = title.strip();
        if (title.isBlank()) {
            out.add(new FieldError(Id.TITLE_BLANK, "제목을 써 주세요"));
        } else if (stripped.codePointCount(0, stripped.length()) > 100) {
            out.add(new FieldError(Id.TITLE_LONG, "제목은 100자까지예요"));
        }
        FieldError due = dueDate == null ? null : dueProblem();
        if (due != null) {
            out.add(due);
        }
        Integer start = startMinute();
        // 화면 칸이 막아도 다른 길로 들어온 값을 여기서 막는다(06 2번, D-100).
        if (start == null && kind == Kind.FIXED) {
            out.add(new FieldError(Id.START_MISSING, "고정 일정은 시작 시각이 있어야 해요"));
        }
        boolean offStep = start != null && start % 5 != 0;
        boolean late = start != null && start + durationMinutes > Task.DAY_END;
        if (offStep && late) {
            out.add(new FieldError(Id.START_STEP_END, END_PROBLEM + ". 5분 단위로 정해 주세요. " + bothFix(durationMinutes)));
        } else if (offStep) {
            out.add(new FieldError(Id.START_STEP, "5분 단위로 정해 주세요"));
        } else if (late) {
            out.add(new FieldError(Id.START_END, END_PROBLEM));
        }
        if (durationMinutes < 10 || durationMinutes > 720 || durationMinutes % 5 != 0) {
            out.add(new FieldError(Id.MINUTES_RANGE, "10분부터 720분까지, 5분 단위예요"));
        }
        if (memo.codePointCount(0, memo.length()) > 1000) {
            out.add(new FieldError(Id.MEMO_LONG, "메모는 1000자까지예요"));
        }
        // D-42: 수정할 때 반복 칸은 보이기만 하므로 검사하지 않는다.
        FieldError repeatProblem = repeat == null || editing ? null : repeatProblem();
        if (repeatProblem != null) {
            out.add(repeatProblem);
        }
        return out;
    }

    /**
     * 마감 칸의 문장(D-65, D-99). 시작일, 오늘, 정해 둔 날, 정해 둔 날 후의 시작일 순서로 하나만 고른다. 끝낸 기간 할 일도 날짜(기간
     * 첫날)가 그대로이므로 검사한다(D-66). 맞으면 null.
     */
    private FieldError dueProblem() {
        if (kind == Kind.FIXED) {
            return new FieldError(Id.DUE_FIXED, "기간은 할 일만 정할 수 있어요");
        } else if (dueDate.isBefore(date)) {
            return new FieldError(Id.DUE_BEFORE_START, "마감일이 시작일보다 전이에요");
        } else if (today != null && dueDate.isBefore(today)) {
            return new FieldError(Id.DUE_BEFORE_TODAY, "마감일이 오늘보다 전이에요");
        } else if (placed != null && dueDate.isBefore(placed)) {
            return new FieldError(Id.DUE_BEFORE_PLACED, "마감일이 시각을 정해 둔 " + monthDay(placed) + "보다 전이에요");
        } else if (placed != null && date.isAfter(placed)) {
            return new FieldError(Id.START_AFTER_PLACED, "시작일이 시각을 정해 둔 " + monthDay(placed) + "보다 후예요");
        }
        return null;
    }

    /** 반복 칸의 문장(D-64, D-65). 기간, 요일, 끝 날짜, 반복하는 날, 사본 수 순서로 하나만 고른다. 맞으면 null. */
    private FieldError repeatProblem() {
        if (dueDate != null) {
            return new FieldError(Id.REPEAT_PERIOD, "기간 안에 하는 할 일은 반복할 수 없어요");
        } else if (!repeat.daily() && repeat.days().isEmpty()) {
            return new FieldError(Id.REPEAT_NO_DAY, "요일을 하나 이상 골라 주세요");
        } else if (repeatEnd.isBefore(date)) {
            return new FieldError(Id.REPEAT_END_BEFORE, "반복 끝나는 날이 날짜보다 전이에요");
        }
        int copies = repeat.dates(date, repeatEnd, Repeat.MAX_COPIES).size();
        if (copies == 0) {
            return new FieldError(Id.REPEAT_NO_COPY, "반복 끝나는 날 안에 반복하는 날이 없어요");
        }
        return copies > Repeat.MAX_COPIES ? new FieldError(Id.REPEAT_TOO_MANY, "반복이 너무 많아요. 반복 끝나는 날을 앞당겨 주세요") : null;
    }

    /** "11/19(목)". */
    private static String monthDay(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth() + "(" + "월화수목금토일".charAt(d.getDayOfWeek().getValue() - 1) + ")";
    }

    /**
     * 끝과 5분 단위를 함께 푸는 시각의 문장(D-100). 다음 날 04:00에 끝나는 가장 늦은 5분 단위 시각이다. 걸리는 시간이 틀렸으면
     * 가까운 맞는 값(10분부터 720분, 5분 단위)으로 셈하고 그 값을 밝힌다.
     */
    private static String bothFix(int minutes) {
        int fixed = Math.max(10, Math.min(720, Math.round(minutes / 5f) * 5));
        int at = (Task.DAY_END - fixed) / 5 * 5;
        String time = Task.hhmm(at) + (at >= Task.DAY ? "(다음 날)" : "");
        String sound = time.replace(")", "");
        if (fixed == minutes) {
            return time + Words.josa(sound, "이면", "면") + " 둘 다 맞아요";
        }
        return "걸리는 시간 " + fixed + "분이면 " + time + Words.josa(sound, "이", "가") + " 맞아요";
    }
}
