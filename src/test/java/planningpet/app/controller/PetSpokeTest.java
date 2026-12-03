package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.app.model.MemoryStore;
import planningpet.home.controller.HomeController;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetTalk;
import planningpet.reward.controller.RewardController;
import planningpet.reward.model.Level;
import planningpet.reward.model.RewardResult;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.usage.MemoryUsageLog;

/** 펫이 한 말의 기록(docs/data/events-d.md). 지금은 11-18 10:00이다. */
class PetSpokeTest {
    private final Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
    private final AppData data = Apps.data(clock, Tasks.task("과제", Tasks.d(18)).task(), Tasks.task("빨래", Tasks.d(18)).seq(2).task());
    private final MemoryUsageLog log = MemoryUsageLog.on(data, clock);
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, e -> { });
    private final RewardController reward = new RewardController(data, app);
    private final TaskController tasks = new TaskController(data, app);
    private final PetController pets = new PetController(data, app);

    /** 앞에서 부른 뒤에 남은 것. */
    private int seen;

    /** 새로 남은 것의 "종류 말풍선 까닭". */
    private List<String> said() {
        List<Map<String, Object>> all = log.all("pet_spoke");
        List<String> now = all.subList(seen, all.size()).stream()
                .map(m -> m.get("situation") + " " + m.get("place") + " " + m.get("trigger")).toList();
        seen = all.size();
        return now;
    }

    private static List<String> user(String kind) {
        return List.of(kind + " home user");
    }

    private Task task(String title) {
        return data.getBook().find(title);
    }

    /** 창을 연 말. 첫 실행, 다시 연 날, 다음 날, 8일 뒤. */
    @Test
    void openedWindow() {
        for (String[] s : new String[][] {{"2026-11-18T10:00", "first_run"}, {"2026-11-18T11:00", "usual"}, {"2026-11-19T10:00", "briefing"},
                {"2026-11-27T10:00", "welcome_back"}}) {
            clock.now = LocalDateTime.parse(s[0]);
            app.onWindowShown();
            assertEquals(List.of(s[1] + " home window"), said());
        }
    }

    /** 켜 둔 채 날이 바뀌면 day_roll이고, 저장에 실패해도 보이는 브리핑은 한 번이다. 숨은 창은 말하지 않는다. */
    @Test
    void dayRollAndFailedBriefing() {
        DayWatcher watcher = new DayWatcher(data, app);
        data.setLastOpenDay(LocalDate.of(2026, 11, 18));
        app.onWindowShown();
        said();
        store.failing = true;
        clock.now = clock.now.plusDays(1);
        watcher.tick(clock.now);
        assertEquals(List.of("briefing home day_roll"), said());
        store.failing = false;
        app.onClose(true);
        clock.now = clock.now.plusDays(1);
        watcher.tick(clock.now);
        assertEquals(List.of(), said());
    }

    /** 저장하며 한 말은 저장된 때 한 번이고, 저장에 실패하면 없다. 다시 센 말은 남지 않는다. */
    @Test
    void saved() {
        store.failing = true;
        reward.attend();
        reward.complete(task("과제"));
        assertEquals(List.of(), said());
        store.failing = false;
        app.change("설정", () -> { });
        assertEquals(List.of(), said());
        reward.attend();
        assertEquals(user("attended"), said());
        reward.attend();
        assertEquals(List.of(), said());
        reward.complete(task("과제"));
        assertEquals(user("completed"), said());
        reward.uncomplete(task("과제"));
        assertEquals(user("uncompleted"), said());
        reward.complete(task("과제"));
        reward.complete(task("빨래"));
        assertEquals(List.of("completed home user", "all_done home user"), said());
        tasks.add(Tasks.task("운동", Tasks.d(18)).draft(), o -> true);
        assertEquals(user("added"), said());
        tasks.setFromHome(() -> false);
        tasks.add(Tasks.task("독서", Tasks.d(18)).draft(), o -> true);
        assertEquals(user("added"), said());
        tasks.add(Tasks.task("모임", Tasks.d(18)).series(null, Repeat.weekly(DayOfWeek.FRIDAY)).until(Tasks.d(28)).draft(), o -> true);
        assertEquals(user("weekly_added"), said());
    }

    @Test
    void petsShopAndSamples() {
        pets.adopt(PetKind.DOG, "바둑이");
        assertEquals(List.of("adopted home user", "adopted room user"), said());
        pets.select(PetKind.CAT, PetEvents.Via.CHIP);
        assertEquals(user("selected"), said());
        pets.rename(PetKind.CAT, "나나");
        assertEquals(user("renamed"), said());
        pets.rename(PetKind.DOG, "누렁이");
        assertEquals(List.of(), said());
        ShopController shop = new ShopController(data, app);
        shop.buy(ItemId.values()[0]);
        assertEquals(List.of(), said());
        data.setPoints(5000);
        shop.buy(ItemId.values()[0]);
        assertEquals(List.of("bought room user"), said());
        Examples.fill(data);
        tasks.clearSamples(q -> true);
        assertEquals(user("samples_cleared"), said());
    }

    @Test
    void pickedDay() {
        HomeController home = new HomeController(data, app);
        home.pick(Tasks.d(20));
        home.pick(Tasks.d(18));
        assertEquals(List.of("other_date home user", "usual home user"), said());
    }

    /** 완료 하나가 여러 상황에 들면 앞의 것이다(06 16번). */
    @Test
    void completedKinds() {
        PetTalk talk = new PetTalk(data);
        Level low = Level.of(0);
        assertEquals(List.of("STAGE_UP", "LEVEL_UP", "CAPPED", "COMPLETED"), List.of(
                talk.completed(new RewardResult(0, 0, RewardResult.Outcome.CAPPED, low, Level.of(100_000)), task("과제")).name(),
                talk.completed(new RewardResult(0, 0, RewardResult.Outcome.CAPPED, low, Level.of(50)), task("과제")).name(),
                talk.completed(new RewardResult(0, 0, RewardResult.Outcome.CAPPED, low, low), task("과제")).name(),
                talk.completed(new RewardResult(10, 10, RewardResult.Outcome.REWARDED, low, low), task("과제")).name()));
    }
}
