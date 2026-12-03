package planningpet.usage.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.usage.BrokenUsageLog;
import planningpet.usage.MemoryUsageLog;

/** 화면과 controller가 부르는 기록의 앞(D-161). */
class UsageTest {
    private static final Clock CLOCK = Apps.clock("2026-12-04T09:12");

    @Test
    void recordsWithTheTime() {
        AppData data = new AppData(CLOCK);
        MemoryUsageLog log = MemoryUsageLog.on(data, CLOCK);
        data.usage().record(() -> Event.of("window_shown").with("first_of_day", true));
        assertEquals(List.of("window_shown"), log.names());
        assertEquals(Map.of("first_of_day", true), log.only("window_shown"));
        assertEquals(List.of(ZonedDateTime.now(CLOCK)), log.times);
    }

    @Test
    void noneDoesNothing() {
        Usage.NONE.record(() -> fail("부르지 않는다"));
        Usage.NONE.safely(() -> fail("부르지 않는다"));
    }

    @Test
    void brokenLogDoesNotReachTheCaller() {
        BrokenUsageLog log = new BrokenUsageLog();
        Usage usage = new Usage(CLOCK, log);
        for (int i = 0; i < 3; i++) {
            usage.record(() -> Event.of("x"));
        }
        assertEquals(4, log.tried); // 세 번과 app_error 한 번.
    }

    @Test
    void errorsOfEventsAndCallbacksDoNotReachTheCaller() {
        MemoryUsageLog log = new MemoryUsageLog();
        Usage usage = new Usage(CLOCK, log);
        usage.record(() -> {
            throw new IllegalStateException("자소서 초안");
        });
        usage.record(() -> null);
        usage.record(() -> Event.of("나쁜 이름"));
        usage.safely(() -> {
            throw new AssertionError("자소서 초안");
        });
        usage.record(() -> Event.of("x"));
        assertEquals(List.of("app_error", "app_error", "app_error", "app_error", "x"), log.names());
        assertTrue(log.all("app_error").stream().noneMatch(p -> p.toString().contains("자소서")));
    }

    /** 오류 글은 남기지 않고 종류와 자리만 적는다. 자리는 이벤트를 만든 곳이다. */
    @Test
    void errorsAreRecordedOncePerPlace() {
        MemoryUsageLog log = new MemoryUsageLog();
        Usage usage = new Usage(CLOCK, log);
        for (int i = 0; i < 5; i++) {
            usage.record(() -> Event.of("나쁜 이름"));
        }
        Map<String, Object> error = log.only("app_error");
        assertEquals(List.of("source", "error_class", "frame"), List.copyOf(error.keySet()));
        assertEquals(List.of("usage", "java.lang.IllegalArgumentException"), List.of(error.get("source"), error.get("error_class")));
        assertTrue(error.get("frame").toString().matches(UsageTest.class.getName().replace(".", "\\.") + ":\\d+"), error.toString());
        usage.record(() -> Event.of("나쁜 이름")); // 다른 줄은 다른 자리다.
        assertEquals(2, log.all("app_error").size());
    }

    /** 받은 오류도 종류와 자리만 적고, 같은 종류와 자리는 한 번이다. 기록이 없거나 던져도 나가지 않는다. */
    @Test
    void givenErrorsAreRecordedOncePerSourceAndPlace() {
        MemoryUsageLog log = new MemoryUsageLog();
        Usage usage = new Usage(CLOCK, log);
        Error error = new StackOverflowError("자소서 초안");
        usage.error(Usage.Source.LISTENER, error);
        usage.error(Usage.Source.LISTENER, error);
        usage.error(Usage.Source.UNCAUGHT, error);
        assertEquals(List.of("listener", "uncaught"), log.all("app_error").stream().map(p -> p.get("source")).toList());
        assertTrue(log.all("app_error").stream().allMatch(p -> p.get("error_class").equals("java.lang.StackOverflowError") && p.size() == 3));
        BrokenUsageLog broken = new BrokenUsageLog();
        new Usage(CLOCK, broken).error(Usage.Source.UNCAUGHT, error);
        assertEquals(1, broken.tried);
        Usage.NONE.error(Usage.Source.UNCAUGHT, error);
    }

    /** 저장의 변경 안에서 부른 record는 버리고 알린다. 다른 스레드와 변경이 끝난 뒤는 그대로 적는다. 변경의 오류는 그대로 나간다. */
    @Test
    void recordsInsideAnEditAreDropped() throws Exception {
        MemoryUsageLog log = new MemoryUsageLog();
        Usage usage = new Usage(CLOCK, log);
        usage.inEdit(() -> {
            usage.inEdit(() -> { });
            usage.record(() -> fail("부르지 않는다"));
            Thread other = new Thread(() -> usage.record(() -> Event.of("other")));
            other.start();
            assertDoesNotThrow(() -> other.join());
        });
        usage.record(() -> Event.of("after"));
        assertEquals(List.of("app_error", "other", "after"), log.names());
        assertEquals("java.lang.IllegalStateException", log.only("app_error").get("error_class"));
        assertThrows(ArithmeticException.class, () -> usage.inEdit(() -> {
            throw new ArithmeticException();
        }));
        usage.record(() -> Event.of("last"));
        assertEquals(4, log.names().size());
        List<String> ran = new ArrayList<>();
        Usage.NONE.inEdit(() -> ran.add("변경"));
        assertEquals(List.of("변경"), ran);
        AppData data = new AppData(CLOCK);
        MemoryUsageLog.on(data, CLOCK);
        assertThrows(AssertionError.class, () -> data.usage().inEdit(() -> data.usage().record(() -> Event.of("x"))));
    }

    @Test
    void testsSeeTheError() {
        List<Throwable> seen = new ArrayList<>();
        new Usage(CLOCK, new BrokenUsageLog(), seen::add).record(() -> Event.of("x"));
        assertEquals("기록하지 못함", seen.get(0).getMessage());
        AppData data = new AppData(CLOCK);
        assertNotNull(MemoryUsageLog.on(data, CLOCK));
        assertThrows(AssertionError.class, () -> data.usage().record(() -> Event.of("나쁜 이름")));
        assertDoesNotThrow(() -> new Usage(CLOCK, new BrokenUsageLog()).safely(() -> { }));
    }
}
