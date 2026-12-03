package planningpet.app.model;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import planningpet.usage.model.Event;

/** 켜기와 끝내기의 기록(docs/data/events-g.md). */
public final class RunEvents {
    /** 끝내는 길. */
    public enum Via { TRAY, QUIT_KEY, CLOSE_NO_TRAY }

    private enum Cause { READONLY, OTHER }

    /** 켠 컴퓨터의 값. startMillis는 프로세스가 시작한 뒤의 ms이고 모르면 null이다. 글 넷은 Java의 시스템 값이다. */
    public record Environment(String osVersion, String arch, String javaVersion, String language, int width, int height, int scalePct,
            boolean tray, Long startMillis) {
    }

    private RunEvents() {
    }

    /** 데이터를 읽었거나 첫 실행이다. */
    public static Event started(LoadResult result, boolean autostart, Environment env) {
        Event e = environment(env, Event.of("app_started").with("load_status", result.status()).with("autostart", autostart)
                .with("db_upgraded", result.upgraded())
                .with("task_count", result.data() == null ? 0 : result.data().getBook().getTasks().size()));
        return result.version() == null ? e : e.with("db_version_before", result.version().intValue());
    }

    private static Event environment(Environment env, Event event) {
        Event e = event.code("os_version", env.osVersion).code("arch", env.arch).code("java_version", env.javaVersion)
                .code("os_language", env.language).with("screen_w", env.width).with("screen_h", env.height)
                .with("scale_pct", env.scalePct).with("tray_ok", env.tray);
        return env.startMillis == null ? e : e.with("start_ms", env.startMillis.longValue());
    }

    /** 데이터를 읽지 못했다. app_started가 없는 실행이라 컴퓨터의 값도 여기에 적는다. */
    public static Event startFailed(LoadResult result, Environment env) {
        Event e = environment(env, Event.of("app_start_failed").with("reason", result.reason()));
        return result.version() == null ? e : e.with("db_version", result.version().intValue());
    }

    /** 이미 켜져 있는지 확인하지 못했다. 예외의 글은 적지 않는다. */
    public static Event instanceCheckFailed(IOException failure) {
        return Event.of("instance_check_failed").with("cause", failure instanceof AccessDeniedException ? Cause.READONLY : Cause.OTHER);
    }

    /** 앱을 끝내기 시작했다. */
    public static Event quit(Via via) {
        return Event.of("app_quit").with("via", via);
    }
}
