package planningpet.usage.store;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import planningpet.common.model.AppDay;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 사용 기록 파일의 줄(D-160). 한 줄이 JSON 하나다. 첫 줄은 실행의 머리, 가운데는 이벤트, 끝은 끝 줄이다. */
final class Lines {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSxxx", Locale.ROOT);

    private Lines() {
    }

    /** 이벤트 하나. up은 실행을 시작한 뒤의 ms, refs는 가명을 만드는 일이다. */
    static String event(long seq, ZonedDateTime at, long up, Event event, Function<Ref, String> refs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seq", seq);
        m.put("t", TIME.format(at));
        m.put("up", up);
        m.put("day", AppDay.of(at.toLocalDateTime()));
        m.put("e", event.name());
        if (!event.props().isEmpty()) {
            m.put("p", event.props());
        }
        return json(m, refs) + "\n";
    }

    private static String json(Object value, Function<Ref, String> refs) {
        return switch (value) {
            case Map<?, ?> m -> {
                List<String> parts = new ArrayList<>();
                m.forEach((k, v) -> parts.add(text(k.toString()) + ":" + json(v, refs)));
                yield "{" + String.join(",", parts) + "}";
            }
            case List<?> l -> "[" + String.join(",", l.stream().map(v -> json(v, refs)).toList()) + "]";
            case Boolean b -> b.toString();
            case Number n -> n.toString();
            case Ref r -> text(refs.apply(r));
            case null -> "null";
            default -> text(value.toString());
        };
    }

    /** 따옴표, 역빗금, 제어 글자를 푼 글. 줄 바꿈이 남지 않아 한 줄이 이벤트 하나다. */
    private static String text(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < 0x20) {
                b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
