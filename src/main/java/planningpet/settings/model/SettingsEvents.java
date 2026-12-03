package planningpet.settings.model;

import java.time.DayOfWeek;
import planningpet.usage.model.Event;

/** 설정의 사용 기록(docs/data/events-f.md). */
public final class SettingsEvents {
    private SettingsEvents() {
    }

    public enum Key { CALENDAR_FIXED, LIST_CLICK, REDUCE_MOTION, WEEK_START, AUTOSTART }

    /** ok는 저장하거나 운영체제에 등록했는가이다. */
    public static Event changed(Key key, boolean from, boolean to, boolean ok) {
        return Event.of("setting_changed").with("key", key).with("from", from).with("to", to).with("ok", ok);
    }

    /** 저장한 한 주 시작이다. */
    public static Event changed(DayOfWeek from, DayOfWeek to) {
        return Event.of("setting_changed").with("key", Key.WEEK_START).with("from", from).with("to", to).with("ok", true);
    }

    public static Event dataFolderOpened() {
        return Event.of("data_folder_opened");
    }
}
