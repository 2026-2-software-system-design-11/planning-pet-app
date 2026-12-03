package planningpet.reward.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetState;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.reward.model.Completed;
import planningpet.reward.model.Level;
import planningpet.reward.model.RewardEvents;
import planningpet.reward.model.RewardResult;
import planningpet.reward.model.Rewards;
import planningpet.reward.model.Uncompleted;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;

/** 보상 controller(07). 출석 단추와 할 일의 체크를 받아 보상 model을 바꾸고 22번 change로 감싼다(docs/porting/home.md). */
public final class RewardController {
    private final AppData data;
    private final AppController app;
    private final Rewards rewards;
    private final PetTalk talk;
    /** 이 실행에서 끝낸 일의 id와 끝낸 때. 사용 기록이 쓴다. */
    private final Map<String, LocalDateTime> doneAt = new HashMap<>();

    public RewardController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.rewards = new Rewards(data);
        this.talk = new PetTalk(data);
        data.onChange(() -> doneAt.keySet().removeIf(id -> { // 다른 앱이 풀었으면 뒤에 끝낸 것은 이 앱이 끝낸 것이 아니다.
            Task t = data.getBook().find(id);
            return t == null || !t.isDone();
        }));
    }

    /** 06 11번. 오늘 처음이면 20P를 주고 펫이 ATTENDED를 말한다. 이미 했거나 다른 실행이 처음부터 시작해 펫이 없으면 아무것도 바꾸지 않는다. 결과는 받은 포인트다. */
    public Change<Integer> attend() {
        return attend(null);
    }

    /** screen은 출석을 누른 화면이고 기록만 한다. */
    public Change<Integer> attend(Enum<?> screen) {
        return app.make("출석", () -> {
            int before = data.getPoints();
            if (data.getPets().isEmpty() || !rewards.attend(data.today())) {
                return null;
            }
            app.say(talk.say(Situation.ATTENDED), null);
            app.spoke(PetEvents.Spoken.ATTENDED, PetEvents.Balloon.HOME);
            return data.getPoints() - before;
        }, points -> data.usage().record(() -> RewardEvents.attended(data, screen, points)));
    }

    /**
     * 06 8번, UC-07. 끝내고 보상을 주고 COMPLETED 가운데 맞는 말을 한다. 그 말은 세는 날이 없다(06 16번 다시 세기 2).
     * 최신 값에서 지워졌거나 이미 끝낸 일이면 아무것도 하지 않는다(06 22번).
     */
    public Change<Completed> complete(Task shown) {
        return complete(shown, null, null);
    }

    /** list와 filter는 누른 목록과 홈의 거르기이고 기록만 한다. */
    public Change<Completed> complete(Task shown, ListPlace list, Enum<?> filter) {
        Task[] done = new Task[1];
        return app.make("할 일 완료", () -> {
            Task task = data.getBook().find(shown.getId());
            if (task == null || task.isDone()) {
                return null;
            }
            done[0] = task;
            if (data.getPets().isEmpty()) { // 다른 실행이 처음부터 시작했다. 끝내기만 하고 보상은 없다(S533)
                task.finish(data.today(), 0, 0, null);
                return new Completed(null);
            }
            RewardResult result = rewards.complete(task, data.today());
            app.say(talk.say(Situation.COMPLETED, result, task), null);
            app.spoke(talk.completed(result, task), PetEvents.Balloon.HOME);
            return new Completed(result);
        }, made -> {
            doneAt.put(done[0].getId(), data.now());
            data.usage().record(() -> RewardEvents.completed(data, done[0], list, filter, made.reward()));
        });
    }

    /**
     * 06 9번, UC-08. 풀고 UNCOMPLETED를 말한다. 포인트와 레벨은 풀기 전에 읽고, 레벨은 보상을 받은 펫(없으면 고른 펫)으로 구한다(D-48).
     * 최신 값에서 지워졌거나 끝내지 않은 일이면 아무것도 하지 않는다(06 22번).
     */
    public Change<Uncompleted> uncomplete(Task shown) {
        return uncomplete(shown, null);
    }

    /** list는 누른 목록이고 기록만 한다. */
    public Change<Uncompleted> uncomplete(Task shown, ListPlace list) {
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
        }, made -> {
            LocalDateTime at = doneAt.remove(shown.getId());
            Long seconds = at == null ? null : Math.max(0, ChronoUnit.SECONDS.between(at, data.now()));
            data.usage().record(() -> RewardEvents.uncompleted(data, shown, list, made, seconds));
        });
    }
}
