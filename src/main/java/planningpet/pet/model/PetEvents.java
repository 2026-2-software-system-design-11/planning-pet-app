package planningpet.pet.model;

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

    /** on이면 입혀 봤고 아니면 벗겨 봤다. */
    public static Event wearTried(WearId wear, PetKind kind, boolean on) {
        return Event.of("wear_tried").with("wear_id", wear).with("slot", Wardrobe.slotOf(wear)).with("pet_kind", kind)
                .with("action", on ? Action.ON : Action.OFF);
    }
}
