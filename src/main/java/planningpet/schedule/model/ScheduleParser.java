package planningpet.schedule.model;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kochrono.Frequency;
import kochrono.KoChrono;
import kochrono.ParseOptions;
import kochrono.ParseResult;
import kochrono.Recurrence;
import kochrono.WeekStart;

/**
 * 글에서 일정 값을 읽는 scheduleParser(06 33번, D-118, D-119). 날짜와 시각 말은 규칙 파서 ko-chrono-java(D-117)가 찾고 시각은
 * 시각 칸 규칙(32번)으로 읽는다. 화면과 저장을 모르는 순수 함수다.
 */
public final class ScheduleParser {
    // D-119 Q11: 때 말만으로는 시각을 읽지 않는다. ko-chrono-java가 관례로 시각을 주는 말이다.
    private static final Pattern WORD_TIME = Pattern.compile("(?:^|\\s)(?:오전|오후|아침|점심|저녁|밤|낮|퇴근)$");
    // D-119 Q17: 32번 minutes가 읽는 걸리는 시간 말. "3시 7분"의 "7분"은 시각이라 뺀다. "1시간 반 뒤"는 상대 시각이라
    // "1시간"으로 되돌아가 맞추지 않게 꼬리를 놓지 않는다(?+).
    private static final Pattern LENGTH = Pattern.compile(
            "(?<![\\S])(?<!시\\s)(?:\\d{1,3}(?:\\.\\d{1,3})?\\s*시간(?:\\s*(?:반|\\d{1,3}\\s*분))?+|\\d{1,4}\\s*분|반\\s*시간)(?:\\s*동안)?"
                    + "(?![\\S])(?!\\s*(?:뒤|후|전|있다가)(?![\\S]))");
    // 숫자로 쓴 날짜와 시각 말("3월", "3시")의 끝.
    private static final Pattern DIGIT_END = Pattern.compile("\\d\\S?$");
    // 날짜 말 바로 뒤에 붙은 조사는 함께 뺀다(ko-chrono-java parseEvent와 같은 목록).
    private static final Pattern PARTICLE = Pattern.compile("^(?:에는|에도|에|엔|은|는|도|까지는|까지|부터|쯤|께|경)(?=[\\s,.!?]|$)");

    private ScheduleParser() {
    }

    /** 읽지 않은 까닭. 값을 하나라도 읽었으면 READ다. */
    public enum Unread { READ, NONE_FOUND, MANY_DATES, WORD_PART, REPEAT_UNSUPPORTED }

    /** 읽은 값과 읽지 않은 까닭. */
    public record Reading(Parsed parsed, Unread why) {
    }

    /** 글을 읽는다. now는 지금 달력 시각, weekStart는 설정의 한 주 시작(D-91)이다. 읽은 것이 없으면 글 그대로의 제목만 있다. */
    public static Parsed parse(String text, LocalDateTime now, DayOfWeek weekStart) {
        return read(text, now, weekStart).parsed();
    }

    /** parse와 같고 읽지 않은 까닭도 준다(docs/data/events-c.md). */
    public static Reading read(String text, LocalDateTime now, DayOfWeek weekStart) {
        Parsed none = new Parsed(text, null, null, null, null, null);
        ParseOptions options = ParseOptions.defaults().withReferenceDate(now.atZone(ZoneOffset.UTC))
                .withWeekStart(weekStart == DayOfWeek.SUNDAY ? WeekStart.SUNDAY : WeekStart.MONDAY);
        // D-119 Q17: 걸리는 시간 말("1.5시간")을 날짜로 읽지 않게 먼저 빈칸으로 가린다. 자리는 그대로라 index가 맞다.
        Matcher length = LENGTH.matcher(text);
        String seen = text;
        if (length.find()) {
            int at = length.start();
            int to = length.end();
            seen = length.find() ? text : text.substring(0, at) + " ".repeat(to - at) + text.substring(to);
        }
        List<ParseResult> found = new ArrayList<>();
        int skipped = 0;
        for (ParseResult r : KoChrono.parseAll(seen, options)) {
            // D-119 Q16: "오늘의 일기"의 "오늘"과, 숫자로 쓴 말 뒤에 조사가 아닌 글자가 붙은 "3월호"는 낱말의 일부라 읽지 않는다.
            // 그래도 Q9의 날짜 표현 수에는 센다("3시랑 4시 사이 회의").
            int end = r.index() + r.text().length();
            boolean glued = end < text.length() && text.charAt(end) >= '가' && text.charAt(end) <= '힣'
                    && !PARTICLE.matcher(text.substring(end)).find();
            if (text.startsWith("의", end) || glued && DIGIT_END.matcher(r.text()).find()) {
                skipped++;
                continue;
            }
            Matcher w = WORD_TIME.matcher(r.text());
            if (r.hasTime() && w.find()) {
                String rest = r.text().substring(0, w.start()).strip();
                if (rest.isEmpty()) {
                    continue;
                }
                r = new ParseResult(r.date(), r.end(), rest, r.index(), false, r.recurrence(), r.ambiguity(), r.tense());
            }
            found.add(r);
        }
        if (found.size() + skipped > 1) {
            return new Reading(none, Unread.MANY_DATES); // D-119 Q9
        }
        if (found.isEmpty()) {
            Parsed p = lengthOnly(text);
            return new Reading(p, p.minutes() != null ? Unread.READ : skipped > 0 ? Unread.WORD_PART : Unread.NONE_FOUND);
        }
        ParseResult r = found.get(0);
        String said = r.text();
        int from = said.indexOf("부터") > 0 ? said.indexOf("부터") : said.indexOf('~');
        LocalDate date = r.date().toLocalDate();
        Integer start = null;
        Integer minutes = null;
        LocalDate due = null;
        Repeat repeat = r.recurrence() == null ? null : repeat(r.recurrence());
        if (r.recurrence() != null && repeat == null) {
            return new Reading(none, Unread.REPEAT_UNSUPPORTED);
        }
        // D-119 Q7: 앱 하루(다음 날 04:00까지, D-77) 안의 시각 구간은 시작과 걸리는 시간이다. 두 끝이 시각뿐이면 고른 날이다(Q1).
        if (r.end() != null && r.hasTime() && from > 0 && r.end().isAfter(r.date())
                && !r.end().toLocalDateTime().isAfter(date.plusDays(1).atTime(4, 0))) {
            String head = said.substring(0, from);
            String tail = said.substring(from + (said.charAt(from) == '~' ? 1 : 2)).replaceFirst("까지$", "");
            boolean bare = clockOnly(head, now) != null && clockOnly(tail, now) != null;
            date = bare ? null : date;
            start = bare ? clockOnly(head, now) : clock(head, r, now);
            minutes = five(Duration.between(r.date(), r.end()).toMinutes());
        } else if (r.end() != null) {
            due = r.end().toLocalDate(); // D-119 Q7: 날짜 구간과 "까지"는 기간 할 일이다. 첫날이 없으면 파서가 오늘을 준다.
        } else if (r.hasTime() && repeat == null && clockOnly(said, now) != null) {
            date = null; // D-119 Q1: 시각만 있으면 고른 날이다.
            start = clockOnly(said, now);
        } else if (r.hasTime()) {
            start = clock(said, r, now);
            LocalDate today = now.toLocalDate();
            // D-119 Q8: 파서가 제 시각(7시는 07:00)이 지나 내일로 넘긴 반복도, 읽은 시각이 오늘 아직 오지 않았으면 오늘부터다.
            if (repeat != null && !said.contains("부터") && date.equals(today.plusDays(1)) && repeat.has(today)
                    && today.atStartOfDay().plusMinutes(start).isAfter(now)) {
                date = today;
            }
            if (start >= Task.DAY) {
                date = date.plusDays(1);
                start -= Task.DAY;
            }
        }
        Parsed p = new Parsed(cut(text, r.index(), r.index() + said.length()), date, start, minutes, due, repeat);
        return new Reading(minutes == null ? withLength(p, text) : withTitle(p, text), Unread.READ);
    }

    private static Parsed lengthOnly(String text) {
        return withLength(new Parsed(text, null, null, null, null, null), text);
    }

    /** D-119 Q17: 제목에 걸리는 시간 말이 하나 있으면 32번 minutes로 읽고 뒤의 "동안"과 함께 뺀다. 둘 이상이면 읽지 않는다. */
    private static Parsed withLength(Parsed p, String text) {
        Matcher m = LENGTH.matcher(p.title());
        if (m.find()) {
            int at = m.start();
            String token = m.group();
            if (!m.find()) {
                p = new Parsed(cut(p.title(), at, at + token.length()), p.date(), p.start(), Typed.minutes(token.replaceFirst("\\s*동안$", "")).value(),
                        p.dueDate(), p.repeat());
            }
        }
        return withTitle(p, text);
    }

    /** D-119 Q10: 읽은 말을 빼고 제목이 비면 쓴 글 전체가 제목이다. */
    private static Parsed withTitle(Parsed p, String text) {
        return p.title().isBlank() ? new Parsed(text, p.date(), p.start(), p.minutes(), p.dueDate(), p.repeat()) : p;
    }

    /**
     * 시각 칸(32번)이 그 말 전체를 읽으면 고른 날 00:00부터 잰 분, 아니면 null. 정오는 12:00, 자정은 00:00(다음 날)이고 "밤 4시"는 다음
     * 달력 날의 04:00이다(D-98).
     */
    private static Integer clockOnly(String said, LocalDateTime now) {
        if (said.strip().equals("정오") || said.strip().equals("자정")) {
            return said.strip().equals("정오") ? 12 * 60 : Task.DAY;
        }
        Typed.Read read = Typed.start(said.strip(), now.toLocalDate(), null);
        return read.rejected() ? null : read.value() + read.days() * Task.DAY;
    }

    /** 날짜 말 뒤의 시각. 시각 칸이 읽는 가장 긴 뒤쪽 낱말들이 있으면 그 시각(D-119 Q3), 없으면 파서의 시각을 5분으로 맞춘다(Q12). */
    private static int clock(String said, ParseResult r, LocalDateTime now) {
        String[] words = said.strip().split("\\s+");
        for (int i = 1; i < words.length; i++) {
            Integer m = clockOnly(String.join(" ", List.of(words).subList(i, words.length)), now);
            if (m != null) {
                return m % Task.DAY;
            }
        }
        return five(r.date().getHour() * 60 + r.date().getMinute());
    }

    private static int five(long minutes) {
        return (int) Math.round(minutes / 5.0) * 5;
    }

    /** D-119 Q8: 매일과 매주 고른 요일만 반복으로 읽는다. 격주, 매달, 끝이나 횟수가 있는 반복은 null. */
    private static Repeat repeat(Recurrence r) {
        if (r.interval() != 1 || r.until() != null || r.count() != null || r.byWeekdayNth() != null) {
            return null;
        }
        if (r.freq() == Frequency.DAILY) {
            return Repeat.DAILY;
        }
        boolean weekly = r.freq() == Frequency.WEEKLY && !r.byWeekday().isEmpty();
        return weekly ? new Repeat(false, new HashSet<>(r.byWeekday())) : null;
    }

    /** 글에서 [from, to)와 바로 뒤의 조사를 빼고 빈칸을 하나로 줄인다. */
    private static String cut(String text, int from, int to) {
        Matcher p = PARTICLE.matcher(text.substring(to));
        String rest = text.substring(0, from) + " " + text.substring(to + (p.find() ? p.end() : 0));
        return rest.replaceAll("\\s+", " ").replaceAll("^[\\s,]+|[\\s,]+$", "");
    }
}
