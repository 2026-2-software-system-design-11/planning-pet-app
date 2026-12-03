package planningpet.schedule.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import planningpet.common.model.Words;

/**
 * 일정 입력 창과 시각 고치기 창의 칸에 쳐 넣은 글을 칸의 값으로 읽는다(06 32번, D-98).
 * 프로토타입은 view에 두었고 Swing을 쓰지 않는 규칙이라 model로 옮겼다(docs/porting/typed.md C1a).
 */
public final class Typed {
    /** 받지 않을 때 걸리는 시간 칸 아래의 빨간 글. */
    public static final String MINUTES_BAD = "분으로 넣어 주세요(예: 30)";
    private static final Pattern MINUTES = Pattern.compile("\\s*(\\d+)\\s*분?\\s*");
    private static final Pattern HOURS = Pattern.compile("\\s*(\\d{1,3}(?:\\.\\d{1,3})?)\\s*시간\\s*(?:(반)|(\\d{1,3})\\s*분)?\\s*");
    /** 받지 않을 때 시작 시각 칸 아래의 빨간 글. */
    public static final String START_BAD = "14:00처럼 적어 주세요";
    private static final String NEXT_DAY = "(다음 날)";
    private static final Pattern CLOCK = Pattern.compile("(\\d{1,2}):(\\d{2})|(\\d{1,2}?)(\\d{2})|(\\d{1,2})");
    private static final Pattern SPOKEN = Pattern.compile("(오전|오후|아침|낮|저녁|밤|새벽)?\\s*(\\d{1,2})\\s*(?:시|:)\\s*(?:(반)|(\\d{1,2})\\s*분?)?");

    /** 받지 않았거나 맞춘 까닭. head는 그 글의 처음이다. AFTERNOON은 1~8시를 오후로 읽은 것이다. */
    public enum Why {
        UNREADABLE(null), HALF_HOUR("30분으로 읽었어요"), UNDER_MIN("최소 10분부터"), OVER_MAX("최대 720분(12시간)까지"), STEP("5분 단위로 맞췄어요("),
        DUE_LIMIT("마감("), NEXT_DAY(null), DAY_END("하루는 새벽 4시에 끝나서 "), MIDNIGHT_AM("오전 12시는 밤 자정"), AM_DROPPED("오전을 빼고 "), AFTERNOON(null);

        private final String head;

        Why(String head) {
            this.head = head;
        }
    }

    private Typed() {
    }

    /**
     * 칸에 넣을 값과 칸 아래 글. 값은 걸리는 시간이면 분, 시작 시각이면 앱 하루의 분이다(D-77).
     * 받지 않으면 값이 null이고 글은 빨간 글, 받으면 흐린 글이다(맞추지 않았으면 null). days는 옮길 날 수다.
     */
    public record Read(Integer value, String notice, int days) {
        public Read(Integer value, String notice) {
            this(value, notice, 0);
        }

        /** 받지 않았으면 참. */
        public boolean rejected() {
            return value == null;
        }

        /** 받지 않았거나 맞춘 까닭. 친 값 그대로면 null이다. */
        public Why why() {
            if (notice == null || rejected()) {
                return notice == null ? null : Why.UNREADABLE;
            }
            return days > 0 ? Why.NEXT_DAY
                    : Arrays.stream(Why.values()).filter(w -> w.head != null && notice.startsWith(w.head)).findFirst().orElse(Why.AFTERNOON);
        }
    }

    /** 걸리는 시간 칸. "30", "30분", "1시간", "1시간 반", "1.5시간"을 분으로 읽고 10분부터 720분 안의 5분 값으로 맞춘다. */
    public static Read minutes(String text) {
        double n;
        Matcher m = MINUTES.matcher(text);
        Matcher h = HOURS.matcher(text);
        if (m.matches()) {
            // 일곱 자리가 넘는 숫자는 parseInt가 넘치지 않게 끝값 밖의 큰 수로 센다.
            n = m.group(1).length() > 6 ? 1e6 : Integer.parseInt(m.group(1));
        } else if (h.matches()) {
            n = Double.parseDouble(h.group(1)) * 60 + (h.group(2) != null ? 30 : 0)
                    + (h.group(3) != null ? Integer.parseInt(h.group(3)) : 0);
        } else if (text.replace(" ", "").equals("반시간")) {
            return new Read(30, Why.HALF_HOUR.head);
        } else {
            return new Read(null, MINUTES_BAD);
        }
        if (n < 10) {
            return new Read(10, Why.UNDER_MIN.head + " 넣을 수 있어요");
        }
        if (n > 720) {
            return new Read(720, Why.OVER_MAX.head + " 넣을 수 있어요");
        }
        int r = (int) Math.round(n / 5) * 5;
        return new Read(r, r == n ? null : Why.STEP.head + r + "분)");
    }

    /**
     * 시작 시각 칸. 목록 값과 그 앞부분("14"), "09:03", "930", "오후 2시 반"을 앱 하루의 5분 값으로 읽는다. day는 날짜 칸의 날,
     * due는 기간 할 일의 마감(없으면 null)이다. 다음 날 04:00을 넘으면 03:55(다음 날)로 맞추고,
     * 반올림은 날을 넘지 않는다(23:58은 23:55). 맞춘 까닭은 값을 정한 하나만 쓴다. "밤 4시"와 "밤 5시"는 옮길 날 수 1이고,
     * due가 있으면 마감 다음 날로 넘기지 않고 그날 끝 03:55(다음 날)로 맞춘다(D-98).
     */
    public static Read start(String text, LocalDate day, LocalDate due) {
        String t = text.strip();
        Integer f = filled(t);
        if (f != null) {
            return new Read(f, null);
        }
        boolean next = t.endsWith(NEXT_DAY);
        String body = next ? t.substring(0, t.length() - NEXT_DAY.length()).strip() : t;
        int m = minuteOf(body);
        if (m < 0) {
            return new Read(null, START_BAD);
        }
        m += next && m < Task.DAY ? Task.DAY : 0;
        int last = Task.DAY_END - 5;
        if (m >= Task.DAY_END && !next) {
            // D-98: "밤 4시", "밤 5시"는 다음 달력 날의 그 시각이다.
            LocalDate d = day.plusDays(1);
            if (due != null && d.isAfter(due)) {
                return new Read(last, Why.DUE_LIMIT.head + due.getDayOfMonth() + "일) 안에 두려고 03:55로 맞췄어요");
            }
            int at = Math.min((int) Math.round((m - Task.DAY) / 5.0) * 5, Task.DAY - 5);
            String v = text(at);
            // D-98: 일정의 달과 다르면 달을 붙인다("12월 1일(화)").
            String month = d.getMonthValue() == day.getMonthValue() ? "" : d.getMonthValue() + "월 ";
            return new Read(at, month + d.getDayOfMonth() + "일(" + "월화수목금토일".charAt(d.getDayOfWeek().getValue() - 1) + ") "
                    + v + Words.josa(v, "으로", "로") + " 읽었어요", 1);
        }
        int r = (int) Math.round(m / 5.0) * 5;
        // D-98: 까닭이 둘이면 값을 정한 까닭을 보인다. 다음 날 04:00을 넘으면 하루 끝이다.
        if (m >= Task.DAY_END || r > last && m >= Task.DAY) {
            return new Read(last, Why.DAY_END.head + text(last) + "로 맞췄어요");
        }
        r = Math.min(r, m < Task.DAY ? Task.DAY - 5 : last);
        String v = text(r);
        Matcher w = SPOKEN.matcher(body);
        String said = w.matches() ? w.group(1) : null;
        if ("오전".equals(said) && w.group(2).equals("12")) {
            return new Read(r, Why.MIDNIGHT_AM.head + (r == m ? ", " : "이라 ") + v + "로 읽었어요");
        }
        String as = v + Words.josa(v, "으로", "로") + " 읽었어요";
        if ("오전".equals(said) && Integer.parseInt(w.group(2)) > 12) {
            return new Read(r, Why.AM_DROPPED.head + as);
        }
        if (body.matches("[1-8]:?\\d{2}")) {
            return new Read(r, as);
        }
        return new Read(r, r == m ? null : Why.STEP.head + v + ")");
    }

    /** 쳐 넣는 동안 시작 시각 칸에 채워 보일 값(D-98). 한 글자 1~8은 오후 시각, 아니면 그 앞부분으로 시작하는 첫 목록 값. */
    public static String fill(String t) {
        Integer m = filled(t);
        return m == null ? null : text(m);
    }

    /** fill의 앱 하루의 분. 채울 값이 없으면 null. */
    private static Integer filled(String t) {
        if (t.matches("[1-8]")) {
            return (Integer.parseInt(t) + 12) * 60;
        }
        return t.isEmpty() ? null : IntStream.range(0, Task.DAY_END / 5).map(i -> i * 5)
                .filter(m -> text(m).startsWith(t)).boxed().findFirst().orElse(null);
    }

    /** 칸 목록의 글 "01:30", 24시간을 넘으면 "01:30(다음 날)". view Times.value와 같은 꼴이다(model은 view를 부르지 않는다). */
    private static String text(int minute) {
        return Task.hhmm(minute) + (minute >= Task.DAY ? NEXT_DAY : "");
    }

    /** 앱 하루의 분. 알아듣지 못하거나 시와 분이 범위 밖이면 -1. */
    private static int minuteOf(String s) {
        Matcher c = CLOCK.matcher(s);
        Matcher w = SPOKEN.matcher(s);
        int h;
        int min;
        int most = 23;
        if (c.matches()) {
            int g = c.group(1) != null ? 1 : c.group(3) != null ? 3 : 5;
            h = Integer.parseInt(c.group(g));
            min = g == 5 ? 0 : Integer.parseInt(c.group(g + 1));
            // D-98: 앞에 0 없이 친 한 자리 1~8시("730", "7:30")는 "7시 30분"처럼 오후다.
            h += g != 5 && c.group(g).matches("[1-8]") ? 12 : 0;
        } else if (w.matches()) {
            h = hour(w.group(1), Integer.parseInt(w.group(2)));
            most = 29;
            min = w.group(3) != null ? 30 : w.group(4) != null ? Integer.parseInt(w.group(4)) : 0;
        } else {
            return -1;
        }
        return h < 0 || h > most || min > 59 ? -1 : h * 60 + min;
    }

    /** "N시"의 시(D-98). 새벽과 밤의 1~3시, 밤의 4~5시, 밤과 오전의 12시는 다음 날이라 24를 더한다. 아침 12시는 낮 12시다. */
    private static int hour(String word, int n) {
        if (n > 12) {
            return n > 23 ? -1 : n;
        }
        return switch (word == null ? "" : word) {
            case "오전" -> n == 12 ? 24 : n;
            case "아침" -> n;
            case "오후", "저녁" -> n % 12 + 12;
            case "새벽" -> n == 12 ? 24 : n <= 3 ? n + 24 : n;
            case "밤" -> n == 12 ? 24 : n <= 5 ? n + 24 : n + 12;
            default -> n == 0 || n >= 9 ? n : n + 12;
        };
    }
}
