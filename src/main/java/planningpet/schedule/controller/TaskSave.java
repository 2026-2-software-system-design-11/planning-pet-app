package planningpet.schedule.controller;

import planningpet.schedule.model.PlaceEvents;
import planningpet.schedule.model.TaskDiff;

/** 06 22번 "변경의 결과". 일정을 넣거나 고치거나 놓거나 되돌린 결과와 바뀐 일정이다. text는 놓기와
 * 되돌리기의 글이고 없으면 null이다. drop은 놓기의 사용 기록의 값이고 다른 변경이면 null이다. 저장하지 않았거나 최신 값에서 바뀐 것이 없으면 diff가 비었다. */
public record TaskSave(How how, TaskDiff diff, String text, PlaceEvents.Outcome drop) {
    /**
     * 저장하지 않은 까닭은 검사에 걸림이나 놓을 수 없음, 다른 앱의 값과 합치면 저장할 수 없음(D-146), 겹침이나 범위에서 취소, 저장 실패다. OVER는 다른 실행이 처음부터
     * 시작해 없어진 예시라 쓰지 않은 것이다(D-153).
     */
    public enum How { INVALID, BLOCKED, CANCELED, NOT_SAVED, OVER, SAVED }

    static TaskSave of(How how) {
        return new TaskSave(how, TaskDiff.NONE);
    }

    public TaskSave(How how, TaskDiff diff, String text) {
        this(how, diff, text, null);
    }

    TaskSave(How how, TaskDiff diff) {
        this(how, diff, null);
    }

    TaskSave with(String text) {
        return new TaskSave(how, diff, text, drop);
    }

    TaskSave drop(PlaceEvents.Outcome drop) {
        return new TaskSave(how, diff, text, drop);
    }

    /** 창이 닫힌다. */
    public boolean done() {
        return how == How.SAVED || how == How.OVER;
    }
}
