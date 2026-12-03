package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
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
}
