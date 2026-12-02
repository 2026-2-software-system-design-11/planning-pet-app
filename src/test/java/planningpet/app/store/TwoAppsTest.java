package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.pet.model.PetKind;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Task;

/** 06 22번 T-TWO-13(D-130). 새 JVM 여럿이 한 파일을 읽은 뒤 함께 시작해 저장한다. 창을 열지 않는다. 자식이 멈추면 제한 시간 뒤 끄고 떨어진다. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class TwoAppsTest {
    private static final String NOW = "2026-11-16T10:00";
    /** 하루 보상 횟수. 할 일이 이만큼이면 상한에 걸리지 않는다. */
    private static final int TASKS = 20;
    @TempDir
    Path folder;
    /** 제한 시간이 지나면 검사와 다른 스레드가 끈다. */
    private final List<Process> apps = new CopyOnWriteArrayList<>();

    /** 앱 count개를 띄워 모두 읽기를 마친 뒤 함께 시작하게 한다. */
    private void start(int count) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, IntStream.range(0, TASKS)
                .mapToObj(i -> task("할 일 " + i, d(16)).seq(i + 1).task()).toArray(Task[]::new)));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (int i = 0; i < count; i++) {
            apps.add(new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"),
                    App.class.getName(), folder.toString(), "" + i, "" + count)
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start());
        }
        for (Process p : apps) {
            assertEquals("ready", p.inputReader().readLine());
        }
        for (Process p : apps) {
            p.getOutputStream().close();
        }
    }

    /** 앱이 끝날 때까지 찍은 저장 실패 글. */
    private static List<String> failures(Process app) {
        return app.inputReader().lines().filter(l -> !l.equals("저장")).toList();
    }

    /** 새로 읽은 끝낸 할 일 수. 출석 20P 하나와 끝낸 일의 보상이 모두 있는지 본다. */
    private int done() {
        AppData data = new SqliteDataStore(folder, Apps.clock(NOW)).load().data();
        int done = (int) data.getBook().getTasks().stream().filter(Task::isDone).count();
        assertEquals((20 + 10 * done) + "P " + 10 * done + " " + done,
                data.getPoints() + "P " + data.pet(PetKind.CAT).getExp() + " " + data.getRewardCount());
        return done;
    }

    /** 떨어졌을 때도 자식을 남기지 않는다. 검사의 폴더를 지우기 전에 끝난 것까지 본다. */
    @AfterEach
    void killApps() throws Exception {
        for (Process p : apps) {
            p.destroyForcibly().waitFor();
        }
    }

    @Test
    void T_TWO_13_twoApps() throws Exception {
        run(2);
    }

    @Test
    void T_TWO_13_fourApps() throws Exception {
        run(4);
    }

    private void run(int count) throws Exception {
        start(count);
        for (Process p : apps) {
            assertEquals(List.of(), failures(p));
        }
        assertEquals(TASKS, done());
    }

    @Test
    void T_TWO_13_oneAppKilled() throws Exception {
        start(2);
        for (int i = 0; i < 4; i++) {
            apps.get(0).inputReader().readLine();
        }
        apps.get(0).destroyForcibly().waitFor();
        assertEquals(List.of(), failures(apps.get(1)));
        assertTrue(done() >= TASKS / 2 + 3); // 남은 앱의 10개와, 꺼진 앱이 저장했다고 찍은 출석 하나와 완료 셋
    }

    /** 새 JVM의 앱 하나. 인자는 데이터 폴더, 앱 번호, 앱 수다. 표준 입력이 닫히면 출석하고 제 몫의 할 일을 모두 완료한다. */
    static final class App {
        public static void main(String[] args) throws IOException {
            SqliteDataStore store = new SqliteDataStore(Path.of(args[0]), Apps.clock(NOW));
            AppData data = store.load().data();
            RewardController reward = new RewardController(data, new AppController(data, store, System.out::println));
            List<Task> tasks = data.getBook().getTasks();
            System.out.println("ready");
            System.in.read();
            reward.attend();
            System.out.println("저장");
            for (int i = Integer.parseInt(args[1]); i < TASKS; i += Integer.parseInt(args[2])) {
                reward.complete(tasks.get(i));
                System.out.println("저장");
            }
        }
    }
}
