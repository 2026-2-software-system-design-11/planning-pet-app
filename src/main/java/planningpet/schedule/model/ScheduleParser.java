package planningpet.schedule.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kochrono.KoChrono;
import kochrono.ParseOptions;
import kochrono.ParseResult;
import kochrono.WeekStart;

/**
 * 글에서 일정 값을 읽는 scheduleParser(06 33번, D-118, D-119). 날짜와 시각 말은 규칙 파서 ko-chrono-java(D-117)가 찾고 시각은
 * 시각 칸 규칙(32번)으로 읽는다. 화면과 저장을 모르는 순수 함수다.
 */
public final class ScheduleParser {
    // 날짜 말 바로 뒤에 붙은 조사는 함께 뺀다(ko-chrono-java parseEvent와 같은 목록).
    private static final Pattern PARTICLE = Pattern.compile("^(?:에는|에도|에|엔|은|는|도|까지는|까지|부터|쯤|께|경)(?=[\\s,.!?]|$)");

    private ScheduleParser() {
    }

    /** 글을 읽는다. now는 지금 달력 시각, weekStart는 설정의 한 주 시작(D-91)이다. 읽은 것이 없으면 글 그대로의 제목만 있다. */
    public static Parsed parse(String text, LocalDateTime now, DayOfWeek weekStart) {
        Parsed none = new Parsed(text, null, null, null, null, null);
        ParseOptions options = ParseOptions.defaults().withReferenceDate(now.atZone(ZoneOffset.UTC))
                .withWeekStart(weekStart == DayOfWeek.SUNDAY ? WeekStart.SUNDAY : WeekStart.MONDAY);
        List<ParseResult> found = KoChrono.parseAll(text, options);
        if (found.size() != 1) {
            return none; // 읽은 것이 없거나 날짜 표현이 둘 이상이다(D-119 Q9).
        }
        ParseResult r = found.get(0);
        LocalDate date = r.date().toLocalDate();
        Integer start = null;
        if (r.hasTime() && clockOnly(r.text(), now) != null) {
            date = null; // D-119 Q1: 시각만 있으면 고른 날이다.
            start = clockOnly(r.text(), now);
        } else if (r.hasTime()) {
            start = clock(r.text(), r, now);
            if (start >= Task.DAY) {
                date = date.plusDays(1);
                start -= Task.DAY;
            }
        }
        String title = cut(text, r.index(), r.index() + r.text().length());
        if (title.isBlank()) {
            title = text; // D-119 Q10
        }
        return new Parsed(title, date, start, null, null, null);
    }

    /** 시각 칸(32번)이 그 말 전체를 날을 옮기지 않고 읽으면 앱 하루의 분, 아니면 null. 정오는 12:00, 자정은 00:00(다음 날)이다. */
    private static Integer clockOnly(String said, LocalDateTime now) {
        if (said.strip().equals("정오") || said.strip().equals("자정")) {
            return said.strip().equals("정오") ? 12 * 60 : Task.DAY;
        }
        Typed.Read read = Typed.start(said.strip(), now.toLocalDate(), null);
        return read.rejected() || read.days() != 0 ? null : read.value();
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

    /** 글에서 [from, to)와 바로 뒤의 조사를 빼고 빈칸을 하나로 줄인다. */
    private static String cut(String text, int from, int to) {
        Matcher p = PARTICLE.matcher(text.substring(to));
        String rest = text.substring(0, from) + " " + text.substring(to + (p.find() ? p.end() : 0));
        return rest.replaceAll("\\s+", " ").replaceAll("^[\\s,]+|[\\s,]+$", "");
    }
}
