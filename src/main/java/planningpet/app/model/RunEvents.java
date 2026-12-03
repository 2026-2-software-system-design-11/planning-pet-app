package planningpet.app.model;

import planningpet.usage.model.Event;

/** 켜기와 끝내기의 기록(docs/data/events-g.md). */
public final class RunEvents {
    /** 끝내는 길. */
    public enum Via { TRAY, QUIT_KEY, CLOSE_NO_TRAY }

    private RunEvents() {
    }

    /** 앱을 끝내기 시작했다. */
    public static Event quit(Via via) {
        return Event.of("app_quit").with("via", via);
    }
}
