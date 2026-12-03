package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;

/** 07 오류 기록(D-128). 번호는 docs/porting/store.md 2절. */
class ErrorLogTest {
    @TempDir
    Path folder;

    private ErrorLog log(String time) {
        return new ErrorLog(folder, Apps.clock(time), "1.0.1");
    }

    private String text() throws IOException {
        return Files.readString(folder.resolve(ErrorLog.FILE));
    }

    /** 난 자리를 정한 예외. */
    private static RuntimeException at(String method, String message, Throwable cause) {
        RuntimeException e = new IllegalStateException(message, cause);
        e.setStackTrace(new StackTraceElement[] {new StackTraceElement("planningpet.home.view.X", method, "X.java", 7)});
        return e;
    }

    @Test
    void E_LOG_1_classAndPlaceWithoutMessages() throws IOException {
        log("2026-11-16T10:00").record(at("draw", "자소서 초안", at("read", "메모 글", null)));
        String os = System.getProperty("os.name") + " " + System.getProperty("os.version") + ", Java " + System.getProperty("java.version");
        assertEquals("2026-11-16 10:00:00\n플래닝펫 1.0.1, " + os + "\njava.lang.IllegalStateException\n"
                + "  planningpet.home.view.X.draw(X.java:7)\n원인 java.lang.IllegalStateException\n"
                + "  planningpet.home.view.X.read(X.java:7)\n\n", text());
    }

    @Test
    void E_LOG_2_sameErrorOnce() throws IOException {
        log("2026-11-16T10:00").record(at("draw", "자소서 초안", at("read", "", null)));
        log("2026-11-17T10:00").record(at("draw", "통계 과제", at("read", "", null)));
        assertFalse(text().contains("2026-11-17"));
        log("2026-11-18T10:00").record(at("draw", "자소서 초안", null));
        assertTrue(text().contains("2026-11-16") && text().contains("2026-11-18"));
    }

    @Test
    void E_LOG_3_neverOverLimit() throws IOException {
        for (int i = 0; i < 1000; i++) {
            log("2026-11-16T10:00").record(at("draw" + i, "", null));
            assertTrue(Files.size(folder.resolve(ErrorLog.FILE)) <= ErrorLog.LIMIT);
        }
        assertTrue(text().contains("draw999("));
        Files.writeString(folder.resolve(ErrorLog.FILE), "x".repeat(ErrorLog.LIMIT + 1));
        log("2026-11-16T10:00").record(at("draw", "", null));
        assertTrue(text().startsWith("2026-11-16 10:00:00\n"));
    }

    @Test
    void E_LOG_4_deepAndLoopingErrorsStayShort() throws IOException {
        RuntimeException a = new IllegalStateException();
        a.initCause(new IllegalStateException(a)); // 원인이 서로를 가리킨다.
        StackTraceElement[] deep = new StackTraceElement[1024]; // 끝없이 부르다 난 오류의 깊이
        Arrays.fill(deep, a.getStackTrace()[0]);
        a.setStackTrace(deep);
        log("2026-11-16T10:00").record(a);
        assertTrue(text().lines().count() <= 2 + 6 * 21 + 1);
    }

    /** 기록하다 예외나 Error가 나도 뒤의 화면이 알림을 받는다. */
    @Test
    void E_LOG_6_errorWhileRecordingIsIgnored() {
        AppData data = new AppData(Apps.clock("2026-11-16T10:00"));
        data.onError(log("2026-11-16T10:00")::record);
        data.onChange(() -> {
            throw new IllegalStateException() {
                @Override
                public synchronized Throwable getCause() {
                    throw new AssertionError();
                }
            };
        });
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        data.changed();
        assertEquals(1, heard[0]);
    }

    @Test
    void E_LOG_5_unwritableIsIgnored() throws IOException {
        Files.createDirectory(folder.resolve(ErrorLog.FILE));
        log("2026-11-16T10:00").record(at("draw", "", null));
        assertTrue(Files.isDirectory(folder.resolve(ErrorLog.FILE)));
        new ErrorLog(folder.resolve("없는 폴더"), Apps.clock("2026-11-16T10:00"), "1.0.1").record(at("draw", "", null));
        assertFalse(Files.exists(folder.resolve("없는 폴더")));
    }
}
