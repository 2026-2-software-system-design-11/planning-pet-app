package planningpet.pet.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 리그 parts.json(design-system.md 6절 "펫 그림")의 작은 JSON 읽기. 객체는 Map, 배열은 List, 수는 Double, 참거짓은 Boolean이다. 앱에 JSON
 * 라이브러리가 없고 읽는 것은 저장소의 리그 여섯 벌뿐이라 낱말로 잘라 읽는다. 쉼표는 건너뛰고 역빗금은 n과 uXXXX만 푼다.
 */
final class RigJson {
    private static final Pattern TOKEN = Pattern.compile("\\s*(\"(?:\\\\.|[^\"\\\\])*\"|[-+.eE0-9]+|true|false|null|[{}\\[\\]:,])");
    private final Matcher m;
    private int at;

    private RigJson(String s) {
        m = TOKEN.matcher(s);
    }

    /** 글 하나를 값 하나로 읽는다. 값 뒤에 다른 글이 있거나 틀린 꼴이면 IllegalArgumentException이다. */
    static Object parse(String text) {
        RigJson r = new RigJson(text);
        Object v = r.value(r.next());
        if (!text.substring(r.at).isBlank()) {
            throw new IllegalArgumentException("JSON 뒤에 남은 글: " + r.at);
        }
        return v;
    }

    private String next() {
        if (!m.region(at, m.regionEnd()).lookingAt()) {
            throw new IllegalArgumentException("JSON을 읽지 못함: " + at);
        }
        at = m.end();
        return m.group(1);
    }

    private Object value(String t) {
        if (t.equals("{") || t.equals("[")) {
            Map<String, Object> map = new LinkedHashMap<>();
            List<Object> list = new ArrayList<>();
            for (String k = next(); !k.equals(t.equals("{") ? "}" : "]"); k = next()) {
                if (t.equals("[") && !k.equals(",")) {
                    list.add(value(k));
                } else if (!k.equals(",") && next().equals(":")) {
                    map.put((String) value(k), value(next()));
                } else if (!k.equals(",")) {
                    throw new IllegalArgumentException("JSON 열쇠 뒤에 쌍점이 없음: " + at);
                }
            }
            return t.equals("{") ? map : list;
        }
        if (t.startsWith("\"")) {
            StringBuilder b = new StringBuilder();
            for (int i = 1; i < t.length() - 1; i++) {
                char c = t.charAt(i);
                if (c == '\\') {
                    c = t.charAt(++i);
                    if (c == 'u') {
                        c = (char) Integer.parseInt(t.substring(i + 1, i + 5), 16);
                        i += 4;
                    } else if (c == 'n') {
                        c = '\n';
                    }
                }
                b.append(c);
            }
            return b.toString();
        }
        try {
            return t.equals("null") ? null : t.equals("true") || t.equals("false") ? Boolean.valueOf(t) : Double.valueOf(t);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("JSON 값이 아님: " + t);
        }
    }
}
