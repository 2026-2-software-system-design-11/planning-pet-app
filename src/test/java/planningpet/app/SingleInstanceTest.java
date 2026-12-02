package planningpet.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 06 24번. 번호는 docs/porting/tray.md 2절. 잠금 파일은 @TempDir 폴더에 두고 검사마다 잡은 것을 놓는다. */
class SingleInstanceTest {
    @TempDir
    Path folder;
    private final List<SingleInstance> held = new ArrayList<>();
    /** 받은 신호 수. */
    private final Semaphore signals = new Semaphore(0);

    @AfterEach
    void releaseAll() throws IOException {
        for (SingleInstance one : held) {
            one.release();
        }
    }

    private SingleInstance one(Path dir) {
        SingleInstance one = new SingleInstance(dir, signals::release);
        held.add(one);
        return one;
    }

    @Test
    void T_ONE_1_firstRunAcquires() throws IOException {
        assertTrue(one(folder).acquire());
        assertTrue(Integer.parseInt(Files.readString(folder.resolve(SingleInstance.FILE)).trim()) > 0);
    }

    @Test
    void T_ONE_2_secondRunSignalsFirst() throws InterruptedException {
        assertTrue(one(folder).acquire());
        assertFalse(one(folder).acquire());
        assertTrue(signals.tryAcquire(5, TimeUnit.SECONDS));
    }

    @Test
    void T_ONE_3_killedAppLeavesNoLock() throws IOException, InterruptedException {
        Process child = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp",
                System.getProperty("java.class.path"), Holder.class.getName(), folder.toString()).start();
        try {
            BufferedReader out = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8));
            assertEquals("true", out.readLine());
            assertFalse(one(folder).acquire());
            assertTrue(child.destroyForcibly().waitFor(10, TimeUnit.SECONDS));
            assertTrue(one(folder).acquire());
        } finally {
            child.destroyForcibly();
        }
    }

    @Test
    void E_ONE_1_missingFolderIsMade() {
        Path dir = folder.resolve("a").resolve("b");
        assertTrue(one(dir).acquire());
        assertTrue(Files.exists(dir.resolve(SingleInstance.FILE)));
    }

    @Test
    void E_ONE_2_everyRunSignals() throws InterruptedException {
        assertTrue(one(folder).acquire());
        assertFalse(one(folder).acquire());
        assertFalse(one(folder).acquire());
        assertTrue(signals.tryAcquire(2, 5, TimeUnit.SECONDS));
    }

    @Test
    void E_ONE_3_unreadablePortSendsNothing() throws IOException, InterruptedException {
        assertTrue(one(folder).acquire());
        Files.writeString(folder.resolve(SingleInstance.FILE), "abc");
        assertFalse(one(folder).acquire());
        assertFalse(signals.tryAcquire(1, TimeUnit.SECONDS));
    }

    /** 데이터 폴더 자리에 파일이 있어 잠금 파일을 만들 수 없는 폴더. */
    private Path blocked() throws IOException {
        return Files.writeString(folder.resolve("data"), "");
    }

    /** 다시 하기 앞마다 pause를 부르고 기다리지 않는다. */
    private SingleInstance one(Path dir, Runnable pause) {
        SingleInstance one = new SingleInstance(dir, signals::release, pause);
        held.add(one);
        return one;
    }

    /** 세 번째 다시 하기 앞에서 폴더를 쓸 수 있게 하고 then을 한다. 부른 수는 pauses에 센다. */
    private Runnable openAtThird(Path dir, int[] pauses, Runnable then) {
        return () -> {
            if (++pauses[0] == 3) {
                assertTrue(dir.toFile().delete());
                then.run();
            }
        };
    }

    @Test
    void T_ONE_4_retryAcquires() throws IOException {
        Path dir = blocked();
        int[] pauses = {0};
        SingleInstance one = one(dir, openAtThird(dir, pauses, () -> { }));
        assertTrue(one.acquire());
        assertNull(one.failure());
        assertEquals(3, pauses[0]);
        assertTrue(Integer.parseInt(Files.readString(dir.resolve(SingleInstance.FILE)).trim()) > 0);
    }

    @Test
    void T_ONE_5_retryFindsRunningApp() throws IOException, InterruptedException {
        Path dir = blocked();
        int[] pauses = {0};
        SingleInstance first = one(dir);
        assertFalse(one(dir, openAtThird(dir, pauses, () -> assertTrue(first.acquire()))).acquire());
        assertEquals(3, pauses[0]);
        assertTrue(signals.tryAcquire(5, TimeUnit.SECONDS));
    }

    @Test
    void T_ONE_6_neverCheckedStillRuns() throws IOException {
        int[] pauses = {0};
        SingleInstance one = one(blocked(), () -> pauses[0]++);
        assertTrue(one.acquire());
        assertEquals(10, pauses[0]);
        assertInstanceOf(FileAlreadyExistsException.class, one.failure());
    }

    @Test
    void T_ONE_7_runningAppEndsAtOnce() {
        SingleInstance first = one(folder);
        assertTrue(first.acquire());
        assertNull(first.failure());
        assertFalse(one(folder, () -> fail("다시 하지 않는다")).acquire());
    }

    @Test
    void E_ONE_4_readOnlyLockFileIsDenied() throws IOException {
        Path file = Files.writeString(folder.resolve(SingleInstance.FILE), "");
        assertTrue(file.toFile().setReadOnly());
        SingleInstance one = one(folder, () -> { });
        assertTrue(one.acquire());
        assertInstanceOf(AccessDeniedException.class, one.failure());
    }

    /** 실제 기다림은 0.1초 열 번이다. */
    @Test
    void E_ONE_6_realPauseIsAboutOneSecond() throws IOException {
        long from = System.nanoTime();
        assertTrue(one(blocked()).acquire());
        long millis = (System.nanoTime() - from) / 1_000_000;
        assertTrue(millis >= 900 && millis < 10_000, millis + "ms");
    }

    /** T-ONE-3의 자식 JVM. 잡은 결과를 적고 표준 입력이 닫히거나 끝날 때까지 잡고 있다. 창을 띄우지 않는다. */
    static final class Holder {
        public static void main(String[] args) throws IOException {
            System.out.println(new SingleInstance(Path.of(args[0]), () -> { }).acquire());
            System.out.flush();
            System.in.read();
        }
    }
}
