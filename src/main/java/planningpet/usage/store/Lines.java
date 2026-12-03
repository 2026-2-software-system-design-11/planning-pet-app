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

    /** 실행의 머리. internal은 팀과 시험 설치인가, locked는 켜져 있다는 잠금을 잡았는가, past는 앞 실행, reopened는 지워진 파일을 다시 만들었는가다. */
    record Run(Install install, String runId, ZonedDateTime started, RunInfo info, boolean internal, boolean locked, PastRuns past,
            boolean reopened) {
    }

    static String run(Run r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("k", "run");
        m.put("format", 1);
        m.put("plan_version", 1);
        m.put("install_id", r.install.id());
        m.put("install_state", r.install.state().name().toLowerCase(Locale.ROOT));
        m.put("run_id", r.runId);
        m.put("started", TIME.format(r.started));
        m.put("app_version", r.info.appVersion());
        m.put("os_family", r.info.osFamily());
        m.put("run_form", r.info.runForm());
        m.put("is_internal", r.internal);
        m.put("consent_state", "unknown");
        m.put("custom_folder", r.info.customFolder());
        m.put("lock", r.locked ? "held" : "none");
        if (r.past.runId() != null) {
            m.put("prev_run_id", r.past.runId());
        }
        m.put("prev_run_end", r.past.end().name().toLowerCase(Locale.ROOT));
        if (r.past.appVersion() != null) {
            m.put("prev_app_version", r.past.appVersion());
        }
        m.put("other_runs_open", r.past.open());
        if (r.reopened) {
            m.put("reopened", true);
        }
        return json(m, ref -> "") + "\n";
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

    /** 끝 줄. lost는 적지 못하고 버린 이벤트, writeFailures는 쓰다 실패한 횟수다. */
    static String end(long last, long lost, long writeFailures) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("k", "end");
        m.put("last", last);
        m.put("lost", lost);
        m.put("write_failures", writeFailures);
        return json(m, ref -> "") + "\n";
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
