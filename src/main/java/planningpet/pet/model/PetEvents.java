package planningpet.pet.model;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import planningpet.usage.model.Event;

/** 펫과 캐릭터 창의 사용 기록(docs/data/events-e.md). */
public final class PetEvents {
    private PetEvents() {
    }

    /** 캐릭터 창을 연 길. */
    public enum From { HOME_CARD, HOME_KEY, SLOT, DRESS_BUTTON }

    /** 캐릭터 창과 펫 패널의 탭. 화면의 차례다. */
    public enum Tab { STATUS, DRESS, INFO }

    public enum Place { DIALOG, PANEL }

    private enum Action { ON, OFF }

    /** 펫을 고른 길. */
    public enum Via { CHIP, PANEL_TAB, CHAR_TAB, ARROW }

    /** 장신구를 적용한 길. */
    public enum WearVia { APPLY_BUTTON, LEAVE_PROMPT }

    /** 펫이 한 말의 종류. 글은 남기지 않는다. 이름이 Situation과 같은 것은 그 상황이다. */
    public enum Spoken {
        FIRST_RUN, BRIEFING, WELCOME_BACK, USUAL, OTHER_DATE, ADDED, WEEKLY_ADDED, COMPLETED, LEVEL_UP, STAGE_UP, CAPPED, ALL_DONE,
        UNCOMPLETED, ATTENDED, SELECTED, RENAMED, ADOPTED, BOUGHT, SCHEDULE_HINT, SAMPLES_CLEARED
    }

    /** 말한 말풍선. */
    public enum Balloon { HOME, SCHEDULE, ROOM }

    /** 말하게 한 것. SCREEN은 일정관리를 열거나 주를 옮긴 것이다. */
    public enum Trigger { USER, WINDOW, DAY_ROLL, SCREEN }

    public static Event spoke(Spoken kind, Balloon place, Trigger trigger) {
        return Event.of("pet_spoke").with("situation", kind).with("place", place).with("trigger", trigger);
    }

    public static Event opened(From from, Tab tab) {
        return Event.of("character_opened").with("from", from).with("tab", tab);
    }

    public static Event tabViewed(Place place, Tab tab) {
        return Event.of("character_tab_viewed").with("place", place).with("tab", tab);
    }

    public static Event slotPicked(Slot slot) {
        return Event.of("wear_slot_picked").with("slot", slot);
    }

    /** 펫 데려오기 창이 닫힌 까닭. */
    public enum Adopt { ADOPTED, CANCEL, SAVE_FAILED, OTHER_APP_FIRST }

    public static Event adoptClosed(Adopt outcome) {
        return Event.of("adopt_dialog_closed").with("outcome", outcome);
    }

    public static Event patted(PetKind kind, int level) {
        return Event.of("pet_patted").with("pet_kind", kind).with("level", level);
    }

    /** name은 이름 칸의 글이고 쳤는지만 적는다. */
    public static Event adopted(PetKind kind, String name) {
        return Event.of("pet_adopted").with("pet_kind", kind).with("name_given", !name.isBlank());
    }

    public static Event selected(PetKind kind, Via via) {
        return Event.of("pet_selected").with("pet_kind", kind).with("via", via);
    }

    /** name은 이름 칸의 글이고 쳤는지만 적는다. */
    public static Event renamed(PetKind kind, String name) {
        return Event.of("pet_renamed").with("pet_kind", kind).with("name_given", !name.isBlank());
    }

    /** from은 파일에 있던 앞의 자세다. */
    public static Event posed(PetKind kind, Pose pose, Pose from) {
        return Event.of("pose_changed").with("pet_kind", kind).with("pose", pose).with("from", from);
    }

    /** worn은 저장한 뒤 입은 것이다. 칸의 차례로 적는다. */
    public static Event wearApplied(PetKind kind, Map<Slot, WearId> worn, WearVia via) {
        return Event.of("wear_applied").with("pet_kind", kind)
                .with("worn", Stream.of(Slot.values()).map(worn::get).filter(Objects::nonNull).toList()).with("via", via);
    }

    /** on이면 입혀 봤고 아니면 벗겨 봤다. */
    public static Event wearTried(WearId wear, PetKind kind, boolean on) {
        return Event.of("wear_tried").with("wear_id", wear).with("slot", Wardrobe.slotOf(wear)).with("pet_kind", kind)
                .with("action", on ? Action.ON : Action.OFF);
    }
}
