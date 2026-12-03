package planningpet.usage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 사용 기록의 JSON을 읽는다. */
public record UsageFile(List<Map<String, Object>> heads, List<Map<String, Object>> events, Map<String, Object> end, int dropped) {
    /** JSON 객체 하나. 아니면 null이다. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(String line) {
        try {
            Reader r = new Reader(line);
            Object v = r.value();
            return r.at == line.length() && v instanceof Map<?, ?> ? (Map<String, Object>) v : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 빈칸 없이 쓴 JSON. 수는 정수만이다. */
    private static final class Reader {
        private static final Pattern ATOM = Pattern.compile("\"((?:[^\"\\\\\\p{Cntrl}]|\\\\[\"\\\\]|\\\\u[0-9a-f]{4})*)\"|(-?\\d+)|(true|false)");
        private final String s;
        private int at;

        Reader(String s) { this.s = s; }

        Object value() {
            if (take('{')) {
                Map<String, Object> m = new LinkedHashMap<>();
                for (boolean more = !take('}'); more; more = next('}')) {
                    String key = (String) atom();
                    require(take(':') && m.put(key, value()) == null);
                }
                return m;
            }
            if (take('[')) {
                List<Object> l = new ArrayList<>();
                for (boolean more = !take(']'); more; more = next(']')) {
                    l.add(value());
                }
                return l;
            }
            return atom();
        }

        private Object atom() {
            Matcher m = ATOM.matcher(s).region(at, s.length());
            require(m.lookingAt());
            at = m.end();
            return m.group(1) != null ? Pattern.compile("\\\\(?:u(....)|(.))").matcher(m.group(1)).replaceAll(x -> Matcher.quoteReplacement(
                    x.group(1) == null ? x.group(2) : String.valueOf((char) Integer.parseInt(x.group(1), 16))))
                    : m.group(2) != null ? (Object) Long.valueOf(m.group(2)) : Boolean.valueOf(m.group(3));
        }

        private boolean next(char close) {
            boolean done = take(close);
            require(done || take(','));
            return !done;
        }

        private boolean take(char c) {
            boolean here = at < s.length() && s.charAt(at) == c;
            at += here ? 1 : 0;
            return here;
        }

        private static void require(boolean ok) {
            if (!ok) {
                throw new IllegalArgumentException();
            }
        }
    }
}
