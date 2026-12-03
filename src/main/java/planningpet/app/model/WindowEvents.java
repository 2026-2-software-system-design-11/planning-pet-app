package planningpet.app.model;

import planningpet.usage.model.Event;

/** 앱 창의 사용 기록(docs/data/events-b.md, events-f.md). */
public final class WindowEvents {
    private WindowEvents() {
    }

    /** 앱 창의 화면. label은 메뉴의 이름이다. */
    public enum Screen {
        HOME("홈"), SCHEDULE("일정관리"), ROOM("나의 방"), STATS("통계"), SETTINGS("설정"), OTHER("");

        private final String label;

        Screen(String label) {
            this.label = label;
        }

        /** 모르는 이름이면 OTHER다. */
        public static Screen of(String name) {
            for (Screen s : values()) {
                if (s.label.equals(name)) {
                    return s;
                }
            }
            return OTHER;
        }
    }

    /** 화면을 고른 길. */
    public enum Via { MENU, SHORTCUT }

    /** 단축키. NAV_1부터는 메뉴의 차례다. */
    public enum Key { K, N, NAV_1, NAV_2, NAV_3, NAV_4, NAV_5 }

    public static Event screenViewed(String screen, String before, Via via) {
        return Event.of("screen_viewed").with("screen", Screen.of(screen)).with("prev_screen", Screen.of(before)).with("via", via);
    }

    /** typed는 빠른 추가 칸에 글이 남았는가, seconds는 열려 있던 초이다. 앱 창이 없으면 null이다. */
    public static Event hidden(boolean notice, Boolean typed, Long seconds) {
        Event e = Event.of("window_hidden").with("first_notice", notice);
        Event left = typed == null ? e : e.with("quick_text_left", typed);
        return seconds == null ? left : left.with("seconds_shown", seconds);
    }

    public static Event shortcutUsed(Key key, String screen) {
        return Event.of("shortcut_used").with("key", key).with("screen", Screen.of(screen));
    }

    public static Event resized(int width, int height) {
        return Event.of("window_resized").with("width", width).with("height", height);
    }
}
