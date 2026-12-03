package planningpet.usage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * 사용 기록 파일을 읽는다(.jsonl, .gz). heads는 머리(지워져 다시 만들었으면 여럿), events는 순번마다 하나, end는 끝 줄(없으면 null),
 * dropped는 JSON으로 읽히지 않아 버린 줄의 수다.
 */
public record UsageFile(List<Map<String, Object>> heads, List<Map<String, Object>> events, Map<String, Object> end, int dropped) {
    public static UsageFile read(Path file) throws IOException {
        try (InputStream raw = Files.newInputStream(file); InputStream in = file.toString().endsWith(".gz") ? new GZIPInputStream(raw) : raw) {
            List<Map<String, Object>> heads = new ArrayList<>();
            Map<Object, Map<String, Object>> events = new LinkedHashMap<>();
            Map<String, Object> end = null;
            int dropped = 0;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                Map<String, Object> m = line.isEmpty() ? null : object(line);
                if (m == null) {
                    dropped += line.isEmpty() ? 0 : 1;
                } else if ("run".equals(m.get("k"))) {
                    heads.add(m);
                } else if ("end".equals(m.get("k"))) {
                    end = m;
                } else {
                    events.putIfAbsent(m.get("seq"), m);
                }
            }
            return new UsageFile(heads, List.copyOf(events.values()), end, dropped);
        }
    }

    /** 이벤트의 순번. */
    public List<Long> seqs() {
        return events.stream().map(e -> (Long) e.get("seq")).toList();
    }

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
