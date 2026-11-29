package planningpet.schedule.controller;

import java.time.LocalDate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Placement;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 일정 controller(07). 일정 입력 창의 넣기, 고치기, 지우기를 받아 TaskBook을 바꾸고 22번 change로 감싼다(docs/porting/task-dialog.md S4d, S4e). */
public final class TaskController {
    /** 넣기의 저장 실패 창 이름. 02 UC-03 이름이다(docs/porting/pet-controller.md와 같은 꼴). */
    static final String ADD = "일정 추가";
    /**
     * 고치기와 지우기의 저장 실패 창 이름. 02 UC-05, UC-06 이름이다. 시각 빼기도 UC-05라 UPDATE를 쓴다(O6, 05, 06이 정하지 않음,
     * 페르소나 투표 전 잠정).
     */
    static final String UPDATE = "일정 수정";
    static final String DELETE = "일정 삭제";
    /** 자동 배치 적용의 저장 실패 창 이름. 02 UC-11 이름이다. */
    static final String AUTO_PLACE = "할 일 자동 배치";
    private final AppData data;
    private final AppController app;
    private final PetTalk talk;
    /** 넣는 화면이 홈인지(D-90, D-94). Main이 앱 창의 지금 화면으로 넣고 처음은 홈이다(docs/porting/schedule.md S5g). */
    private BooleanSupplier fromHome = () -> true;

    public TaskController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.talk = new PetTalk(data);
    }

    public void setFromHome(BooleanSupplier fromHome) { this.fromHome = fromHome; }

    /**
     * UC-03, 06 3번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 겹치면 ask에 묻고(D-87) 넣기가 아니면 바꾸지 않는다. 넣으면
     * 펫이 요일 반복이면 WEEKLY_ADDED, 아니면 첫 사본의 ADDED를 말한다(06 16번). 홈이 아닌 화면에서 넣은 ADDED는 홈 말풍선에만
     * 다시 쓴 말로 남긴다(D-94). 넣었으면 참이고, 저장에 실패해 되돌렸으면 거짓이다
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
            String line = talk.say(weekly ? Situation.WEEKLY_ADDED : Situation.ADDED, first);
            if (weekly || fromHome.getAsBoolean()) {
                app.say(line, day);
            } else {
                app.sayAtHome(line, day);
            }
        });
    }

    /**
     * UC-05, 06 4번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 자기 자신은 빼고 겹침을 재어(T-OVL-4) 겹치면 ask에 묻고,
     * 그 다음 반복 사본일 때만 chooseScope에 범위를 묻는다(seq-uc05, D-42). 넣기가 아니거나 범위가 null(취소)이면 바꾸지 않는다.
     * 반복 사본이 아니면 ONLY_THIS다. 고쳤으면 참이고, 저장에 실패해 되돌렸으면 거짓이다(06 22번 출력). 펫은 말하지 않는다(프로토타입 save).
     */
    public boolean update(Task task, TaskDraft draft, Predicate<Overlap> ask, Supplier<EditScope> chooseScope) {
        if (!draft.validate().isEmpty()) {
            return false;
        }
        Overlap overlap = data.getBook().overlap(draft, task);
        if (overlap != null && !ask.test(overlap)) {
            return false;
        }
        EditScope scope = task.getSeriesId() == null ? EditScope.ONLY_THIS : chooseScope.get();
        if (scope == null) {
            return false;
        }
        return app.change(UPDATE, () -> data.getBook().update(task, draft, scope));
    }

    /**
     * UC-05, 06 4번 시각 빼기(D-72). 범위는 시각 고치기 창이 먼저 묻는다(seq-uc05). 고정 일정은 TaskBook이 바꾸지 않는다. 뺐으면 참이고,
     * 저장에 실패해 되돌렸으면 거짓이라 창이 남는다(O1). 펫은 말하지 않는다(프로토타입 clearTime).
     */
    public boolean clearTime(Task task, EditScope scope) {
        return app.change(UPDATE, () -> data.getBook().clearTime(task, scope));
    }

    /** UC-06, 06 5번. 확인과 범위는 부르는 쪽이 먼저 묻는다(seq-uc06). 저장에 실패하면 change가 되돌리고 알린다. 펫은 말하지 않는다. */
    public void delete(Task task, DeleteScope scope) {
        app.change(DELETE, () -> data.getBook().delete(task, scope));
    }

    /**
     * UC-11, 06 18번 적용(seq-uc11). 놓은 일마다 날짜를 놓은 날로 옮기고 시작 시각을 넣는다. 걸리는 시간, 기간 첫날, 마감은 그대로다(D-65).
     * 놓지 못한 일은 바꾸지 않는다. change 하나로 저장한다. 저장했으면 참이고, 저장에 실패해 되돌렸으면 거짓이다(O2). 펫은 말하지 않는다.
     */
    public boolean applyPlacement(Placement p) {
        return app.change(AUTO_PLACE, () -> p.placed().forEach(x -> data.getBook().placeAt(x.task(), x.day(),
                x.start().getHour() * 60 + x.start().getMinute(), EditScope.ONLY_THIS)));
    }
}
