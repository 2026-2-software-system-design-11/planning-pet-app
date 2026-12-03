package planningpet.usage.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** 사용 기록 하나(D-159). 글을 받는 길이 없다. 정해진 값, 수, 참거짓, 날짜, 가명만 든다. 바뀌지 않는 값이다. */
public final class Event {
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9._$:+-]{1,200}");
    /** 묶음 하나에 적는 값의 수. */
    private static final int MANY = 200;
    private final String name;
    private final Map<String, Object> props;

    private Event(String name, Map<String, Object> props) {
        this.name = name;
        this.props = Collections.unmodifiableMap(props);
    }

    /** 이름은 소문자, 수, 밑줄이다. 아니면 IllegalArgumentException이다. */
    public static Event of(String name) {
        return new Event(checked(name), new LinkedHashMap<>());
    }

    public Event with(String key, boolean value) { return put(key, value); }

    public Event with(String key, long value) { return put(key, value); }

    /** 소문자 이름으로 적는다. null이면 적지 않는다. */
    public Event with(String key, Enum<?> value) { return put(key, value == null ? null : plain(value)); }

    /** null이면 적지 않는다. */
    public Event with(String key, LocalDate value) { return put(key, value); }

    /** null이면 적지 않는다. */
    public Event with(String key, Ref value) { return put(key, value); }

    /** Enum, Integer, Long, Ref만 받는다. null이면 적지 않는다. 200개를 넘으면 앞 200개와 모두의 수 {key}_total을 적는다. */
    public Event with(String key, Collection<?> values) {
        if (values == null) {
            return put(key, null);
        }
        List<Object> all = new ArrayList<>();
        values.forEach(v -> all.add(plain(v)));
        if (all.size() <= MANY) {
            return put(key, Collections.unmodifiableList(all));
        }
        return put(key, List.copyOf(all.subList(0, MANY))).put(key + "_total", (long) all.size());
    }

    /** 코드가 정한 글(클래스 이름, 운영체제 판). 글자가 영문, 수, ._$:+- 가 아니거나 1자에서 200자가 아니면 "other"다. */
    public Event code(String key, String value) {
        return put(key, value != null && CODE.matcher(value).matches() ? value : "other");
    }

    public String name() { return name; }

    /** 넣은 차례다. 바꿀 수 없다. */
    public Map<String, Object> props() { return props; }

    private Event put(String key, Object value) {
        checked(key);
        if (value == null) {
            return this;
        }
        Map<String, Object> next = new LinkedHashMap<>(props);
        next.put(key, value);
        return new Event(name, next);
    }

    private static Object plain(Object value) {
        return switch (value) {
            case Enum<?> e -> e.name().toLowerCase(Locale.ROOT);
            case Integer i -> (long) i;
            case Long l -> l;
            case Ref r -> r;
            case null, default -> throw new IllegalArgumentException("적을 수 없는 값");
        };
    }

    private static String checked(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("이름이 아니다");
        }
        return name;
    }
}
