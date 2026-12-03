package planningpet.usage.model;

/** 저장의 이름(06 22번의 what, 화면의 글)을 기록에 적을 값으로 옮긴다. */
public enum SaveNames {
    VISIT("연속 접속"), TRAY_NOTICE("처음 창 닫기 안내"), START_OVER("처음부터 시작하기"),
    PET_PICK("반려동물 고르기"), PET_ADOPT("펫 데려오기"), PET_SELECT("고른 펫 바꾸기"), PET_RENAME("펫 이름 바꾸기"),
    POSE("자세 고르기"), WEAR("펫 꾸미기"),
    ATTEND("출석"), TASK_COMPLETE("할 일 완료"), TASK_UNCOMPLETE("할 일 완료 취소"),
    TASK_ADD("일정 추가"), TASK_UPDATE("일정 수정"), TASK_DELETE("일정 삭제"),
    AUTO_PLACE("할 일 자동 배치"), PLACE("끌어 놓기"), UNDO_PLACE("되돌리기"), CLEAR_SAMPLES("예시 지우기"),
    ITEM_BUY("아이템 사기"), ITEM_SELL("되팔기"), ITEM_TOGGLE("아이템 놓기와 치우기"),
    CALENDAR_FIXED("달력에 고정 일정 보이기"), LIST_CLICK("목록 누르기"), REDUCE_MOTION("움직임 줄이기"), WEEK_START("한 주 시작"),
    /** 모르는 글. */
    OTHER(null);

    private final String what;

    SaveNames(String what) {
        this.what = what;
    }

    public static SaveNames of(String what) {
        for (SaveNames n : values()) {
            if (n != OTHER && n.what.equals(what)) {
                return n;
            }
        }
        return OTHER;
    }
}
