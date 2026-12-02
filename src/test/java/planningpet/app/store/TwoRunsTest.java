package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.pet.model.PetKind;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;

/** 06 22번 "다른 실행이 먼저 저장했을 때"(D-130). 한 파일을 읽은 두 실행 A와 B다. 화면은 없다. */
class TwoRunsTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> errors = new ArrayList<>();
    private Run a;
    private Run b;

    /** 한 실행. 파일에서 읽은 데이터와 controller. */
    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, errors::add);
        final RewardController reward = new RewardController(data, app);

        Task task(String id) {
            return data.getBook().getTasks().stream().filter(t -> t.getId().equals(id)).findFirst().orElseThrow();
        }
    }

    /** points와 tasks를 저장하고 A와 B가 읽는다. */
    private void start(int points, Task... tasks) throws IOException {
        AppData first = Apps.data(NOW, tasks);
        first.setPoints(points);
        start(first);
    }

    private void start(AppData first) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
    }

    private static Task todo(String id) {
        return task(id, d(16)).task();
    }

    /** 새로 읽은 포인트, 고양이의 경험치, 오늘 횟수, 끝낸 일의 id. */
    private String saved() {
        AppData data = new Run().data;
        return data.getPoints() + "P " + data.pet(PetKind.CAT).getExp() + " " + data.getRewardCount() + " "
                + data.getBook().getTasks().stream().filter(Task::isDone).map(Task::getId).toList();
    }

    @AfterEach
    void noSaveFailure() {
        assertEquals(List.of(), errors);
    }

    @Test
    void T_TWO_1_bothRewardsCount() throws IOException {
        start(120, todo("가"), todo("나"));
        a.reward.complete(a.task("가"));
        b.reward.complete(b.task("나"));
        assertEquals("140P 20 2 [가, 나]", saved());
    }

    @Test
    void T_TWO_2_dailyCapOfBoth() throws IOException {
        AppData first = Apps.data(NOW, todo("가"), todo("나"));
        first.setRewardCount(d(16), 19);
        start(first);
        a.reward.complete(a.task("가"));
        b.reward.complete(b.task("나"));
        assertEquals("10P 10 20 [가, 나]", saved());
    }

    @Test
    void T_TWO_3_oneRewardForOneTask() throws IOException {
        start(0, todo("가"));
        Task held = b.task("가");
        a.reward.complete(a.task("가"));
        b.reward.complete(held);
        assertEquals("10P 10 1 [가]", saved());
        assertEquals("오늘 할 일은 다 끝냈어!", b.app.getBubble().getLine()); // 완료 말이 아니라 다시 센 말(D-106)
        a.reward.uncomplete(a.task("가"));
        b.reward.uncomplete(held);
        assertEquals("0P 0 0 []", saved());
    }

    @Test
    void T_TWO_8_attendOnce() throws IOException {
        start(0);
        a.reward.attend();
        b.reward.attend();
        assertEquals("20P 0 0 []", saved());
    }
}
