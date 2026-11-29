package planningpet.schedule.controller;

import java.time.LocalDate;
import java.util.function.Predicate;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 일정 controller(07). 일정 입력 창의 넣기를 받아 TaskBook을 바꾸고 22번 change로 감싼다(docs/porting/task-dialog.md S4d). */
public final class TaskController {
    /** 넣기의 저장 실패 창 이름. 02 UC-03 이름이다(docs/porting/pet-controller.md와 같은 꼴). */
    static final String ADD = "일정 추가";
    private final AppData data;
    private final AppController app;
    private final PetTalk talk;

    public TaskController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.talk = new PetTalk(data);
    }

    /**
     * UC-03, 06 3번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 겹치면 ask에 묻고(D-87) 넣기가 아니면 바꾸지 않는다. 넣으면
     * 펫이 요일 반복이면 WEEKLY_ADDED, 아니면 첫 사본의 ADDED를 말한다(06 16번). 넣었으면 참이고, 저장에 실패해 되돌렸으면 거짓이다
     * (06 22번 출력). 창은 거짓이면 닫지 않는다(T-SAVE-3).
     */
    public boolean add(TaskDraft draft, Predicate<Overlap> ask) {
        if (!draft.validate().isEmpty()) {
            return false;
        }
        Overlap overlap = data.getBook().overlap(draft, null);
        if (overlap != null && !ask.test(overlap)) {
            return false;
        }
        return app.change(ADD, () -> {
            Task first = data.getBook().add(draft).get(0);
            boolean weekly = draft.repeat() != null && !draft.repeat().daily();
            // 06 16번 다시 세기 1: 오늘 넣은 ADDED만 오늘 목록을 따라 센다. 기간 할 일, 다른 날, 요일 반복의 말은 수가 없다.
            LocalDate day = !weekly && !first.period() && first.getDate().equals(data.today()) ? first.getDate() : null;
            app.say(talk.say(weekly ? Situation.WEEKLY_ADDED : Situation.ADDED, first), day);
        });
    }
}
