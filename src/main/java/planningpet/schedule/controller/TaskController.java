package planningpet.schedule.controller;

import java.util.function.Predicate;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.TaskDraft;

/** 일정 controller(07). 일정 입력 창의 넣기를 받아 TaskBook을 바꾸고 22번 change로 감싼다(docs/porting/task-dialog.md S4d). */
public final class TaskController {
    /** 넣기의 저장 실패 창 이름. 02 UC-03 이름이다(docs/porting/pet-controller.md와 같은 꼴). */
    static final String ADD = "일정 추가";
    private final AppData data;
    private final AppController app;

    public TaskController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
    }

    /**
     * UC-03, 06 3번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 겹치면 ask에 묻고(D-87) 넣기가 아니면 바꾸지 않는다. 넣었으면
     * 참이고, 저장에 실패해 되돌렸으면 거짓이다(06 22번 출력). 창은 거짓이면 닫지 않는다(T-SAVE-3).
     */
    public boolean add(TaskDraft draft, Predicate<Overlap> ask) {
        if (!draft.validate().isEmpty()) {
            return false;
        }
        Overlap overlap = data.getBook().overlap(draft, null);
        if (overlap != null && !ask.test(overlap)) {
            return false;
        }
        return app.change(ADD, () -> data.getBook().add(draft));
    }
}
