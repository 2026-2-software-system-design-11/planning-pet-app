package planningpet.reward.controller;

import java.time.LocalDate;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetState;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.reward.model.Completed;
import planningpet.reward.model.Level;
import planningpet.reward.model.RewardResult;
import planningpet.reward.model.Rewards;
import planningpet.reward.model.Uncompleted;
import planningpet.schedule.model.Task;

/** 보상 controller(07). 출석 단추와 할 일의 체크를 받아 보상 model을 바꾸고 22번 change로 감싼다(docs/porting/home.md). */
public final class RewardController {
    private final AppData data;
    private final AppController app;
    private final Rewards rewards;
    private final PetTalk talk;

    public RewardController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.rewards = new Rewards(data);
        this.talk = new PetTalk(data);
    }

    /** 06 11번. 오늘 처음이면 20P를 주고 펫이 ATTENDED를 말한다. 이미 했거나 다른 실행이 처음부터 시작해 펫이 없으면 아무것도 바꾸지 않는다. 결과는 받은 포인트다. */
    public Change<Integer> attend() {
        return app.make("출석", () -> {
            int before = data.getPoints();
            if (data.getPets().isEmpty() || !rewards.attend(data.today())) {
                return null;
            }
            app.say(talk.say(Situation.ATTENDED), null);
            app.spoke(PetEvents.Spoken.ATTENDED, PetEvents.Balloon.HOME);
            return data.getPoints() - before;
        });
    }

    /**
     * 06 8번, UC-07. 끝내고 보상을 주고 COMPLETED 가운데 맞는 말을 한다. 그 말은 세는 날이 없다(06 16번 다시 세기 2).
     * 최신 값에서 지워졌거나 이미 끝낸 일이면 아무것도 하지 않는다(06 22번).
     */
    public Change<Completed> complete(Task shown) {
        return app.make("할 일 완료", () -> {
            Task task = data.getBook().find(shown.getId());
            if (task == null || task.isDone()) {
                return null;
            }
            if (data.getPets().isEmpty()) { // 다른 실행이 처음부터 시작했다. 끝내기만 하고 보상은 없다(S533)
                task.finish(data.today(), 0, 0, null);
                return new Completed(null);
            }
            RewardResult result = rewards.complete(task, data.today());
            app.say(talk.say(Situation.COMPLETED, result, task), null);
            app.spoke(talk.completed(result, task), PetEvents.Balloon.HOME);
            return new Completed(result);
        });
    }

    /**
     * 06 9번, UC-08. 풀고 UNCOMPLETED를 말한다. 포인트와 레벨은 풀기 전에 읽고, 레벨은 보상을 받은 펫(없으면 고른 펫)으로 구한다(D-48).
     * 최신 값에서 지워졌거나 끝내지 않은 일이면 아무것도 하지 않는다(06 22번).
     */
    public Change<Uncompleted> uncomplete(Task shown) {
        return app.make("할 일 완료 취소", () -> {
            Task task = data.getBook().find(shown.getId());
            if (task == null || !task.isDone()) {
                return null;
            }
            int points = task.getRewardPoints();
            int exp = task.getRewardExp();
            LocalDate done = task.getDoneDay();
            if (data.getPets().isEmpty()) { // 다른 실행이 처음부터 시작했다(S535)
                rewards.uncomplete(task, data.today());
                return new Uncompleted(points, exp, done, 0, 0);
            }
            PetState pet = task.getRewardPet() != null ? data.pet(task.getRewardPet()) : data.activePet();
            Level before = Level.of(pet.getExp());
            rewards.uncomplete(task, data.today());
            Level after = Level.of(pet.getExp());
            app.say(talk.say(Situation.UNCOMPLETED, points, before, after), null);
            app.spoke(PetEvents.Spoken.UNCOMPLETED, PetEvents.Balloon.HOME);
            return new Uncompleted(points, exp, done, before.getLevel(), after.getLevel());
        });
    }
}
