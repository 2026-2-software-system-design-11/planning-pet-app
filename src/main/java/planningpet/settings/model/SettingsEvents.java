package planningpet.settings.model;

import planningpet.usage.model.Event;

/** 설정의 사용 기록(docs/data/events-f.md). */
public final class SettingsEvents {
    private SettingsEvents() {
    }

    public static Event dataFolderOpened() {
        return Event.of("data_folder_opened");
    }
}
