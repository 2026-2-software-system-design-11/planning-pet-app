package planningpet.app.model;

import planningpet.pet.model.Situation;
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

    /** 화면을 고른 길. NOTIFICATION_GUESS는 일정 알림을 띄운 뒤 첫 트레이 사건이고, INITIAL은 앱 창의 첫 화면이다. */
    public enum Via { MENU, SHORTCUT, NOTIFICATION_GUESS, INITIAL }

    /** 단축키. NAV_1부터는 메뉴의 차례다. */
    public enum Key { K, N, NAV_1, NAV_2, NAV_3, NAV_4, NAV_5 }

    /** 지금 창의 모습. active는 이 앱의 창이 활성 창인가, modal은 막는 창이 떠 있는가, tray는 트레이 아이콘을 달았는가이다. */
    public record Seen(boolean visible, boolean active, boolean modal, boolean tray) {
    }

    /** 창이 보이게 된 까닭(docs/data/events-b.md). */
    public enum Trigger { LAUNCH, TRAY_MENU, TRAY_ICON, NOTIFICATION_GUESS, SECOND_INSTANCE, DAY_ROLL }

    /** 앱 창의 화면과 창 안의 크기. */
    public record View(String screen, int width, int height) {
    }

    /** 06 15번이 고른 것. daysSince는 연 적이 없으면, saved는 저장하지 않으면 null이다. */
    public record Opening(boolean first, Long daysSince, Situation situation, Boolean saved) {
    }

    /** view는 앱 창이 없으면 null이다. */
    public static Event shown(Trigger trigger, boolean wasVisible, Opening o, int streak, Seen seen, View view) {
        Event e = Event.of("window_shown").with("trigger", trigger).with("was_visible", wasVisible).with("first_of_day", o.first)
                .with("streak", streak).with("situation", o.situation).with("modal", seen.modal);
        e = o.daysSince == null ? e : e.with("days_since_last_open", o.daysSince);
        e = o.saved == null ? e : e.with("saved", o.saved);
        return view == null ? e : e.with("screen", Screen.of(view.screen));
    }

    /** 첫 화면이면 before가 null이다. typed는 빠른 추가 칸에 글이 남았는가이고 홈이 없으면 null이다. */
    public static Event screenViewed(String screen, String before, Via via, Boolean typed) {
        return left(Event.of("screen_viewed").with("screen", Screen.of(screen))
                .with("prev_screen", before == null ? null : Screen.of(before)).with("via", via), typed);
    }

    private static Event left(Event e, Boolean typed) {
        return typed == null ? e : e.with("quick_text_left", typed);
    }

    /** typed는 빠른 추가 칸에 글이 남았는가, seconds는 열려 있던 초이다. 앱 창이 없으면 null이다. */
    public static Event hidden(boolean notice, Boolean typed, Long seconds) {
        Event e = left(Event.of("window_hidden").with("first_notice", notice), typed);
        return seconds == null ? e : e.with("seconds_shown", seconds);
    }

    /** 묶은 count개의 활성 변화. gained는 마지막 상태이고 idle은 첫 변화 앞에 쉰 초(모르면 null), from과 to는 첫 변화와 마지막 변화 뒤의 ms이다. */
    public static Event focusChanged(boolean gained, String screen, Long idle, int count, long from, long to) {
        Event e = Event.of("window_focus_changed").with("gained", gained).with("screen", Screen.of(screen)).with("merged_count", count)
                .with("merged_from_ms", from).with("merged_to_ms", to);
        return idle == null ? e : e.with("idle_before_sec", idle);
    }

    public static Event shortcutUsed(Key key, String screen) {
        return Event.of("shortcut_used").with("key", key).with("screen", Screen.of(screen));
    }

    /** days는 앞의 앱 날짜에서 지금 앱 날짜까지의 날이다. */
    public static Event dayRolled(long days, Seen seen) {
        return Event.of("day_rolled").with("visible", seen.visible).with("modal", seen.modal).with("days_jumped", days);
    }

    public static Event resized(int width, int height) {
        return Event.of("window_resized").with("width", width).with("height", height);
    }
}
