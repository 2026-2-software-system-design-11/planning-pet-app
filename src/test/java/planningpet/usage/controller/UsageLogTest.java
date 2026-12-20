package planningpet.usage.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.usage.model.UsageSink;

/** 로그 컨트롤러(docs/research/usage-log.md 3절의 이벤트 형식). */
class UsageLogTest {
    private final List<String> lines = new ArrayList<>();
    private final long[] millis = {0};
    private final UsageLog log = new UsageLog("설치-1", Clock.fixed(Instant.parse("2026-12-19T01:02:03.004Z"), ZoneId.of("Asia/Seoul")),
            new UsageSink() {
                public void write(String line) { lines.add(line); }
                public void close() { }
            }, () -> millis[0]);

    /** 항목은 계획 3절과 시뮬레이터의 차례 그대로다. 실행 id만 실행마다 다르다. 데이터를 읽기 전이면 포인트가 null이다. */
    @Test
    void writesPlanFieldsAndPointsFromData() {
        log.log(UsageLog.APP, "앱 실행", UsageLog.target("실행 방식", "사용자"));
        int[] points = {30};
        log.points(() -> points[0]);
        log.saved("출석", 10, true);
        String run = lines.get(0).replaceAll(".*\"실행 id\": \"([^\"]+)\".*", "$1");
        assertEquals(List.of(
                "{\"설치 id\": \"설치-1\", \"실행 id\": \"" + run + "\", \"순번\": 1, \"시각\": \"2026-12-19 10:02:03.004+09:00\", "
                        + "\"종류\": \"앱 창\", \"이름\": \"앱 실행\", \"대상\": {\"실행 방식\": \"사용자\"}, \"포인트\": null, \"저장\": null}",
                "{\"설치 id\": \"설치-1\", \"실행 id\": \"" + run + "\", \"순번\": 2, \"시각\": \"2026-12-19 10:02:03.004+09:00\", "
                        + "\"종류\": \"저장된 행동\", \"이름\": \"출석\", \"대상\": {\"전 포인트\": 10}, \"포인트\": 30, \"저장\": true}"),
                lines);
        assertEquals(36, run.length());
    }

    /** 앱 코드와 운영체제의 창 사건이 한 번 보인 것을 함께 알리면 앞의 것만 남는다. 1.5초가 지나면 다시 남긴다. */
    @Test
    void shownOnceForTwoSignals() {
        log.shown("트레이 열기", "나의 방");
        millis[0] = 1_400;
        log.shown("다른 앱에서 돌아옴", "나의 방");
        millis[0] = 3_000;
        log.shown("다른 앱에서 돌아옴", "홈");
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).contains("\"대상\": {\"까닭\": \"트레이 열기\", \"화면\": \"나의 방\"}"));
        assertTrue(lines.get(1).contains("\"까닭\": \"다른 앱에서 돌아옴\", \"화면\": \"홈\""));
    }

    /** OFF는 아무것도 쓰지 않고, 넣은 포인트와 화면을 받지 않는다. */
    @Test
    void offKeepsNothing() {
        UsageLog.OFF.points(() -> 5);
        UsageLog.OFF.screen(() -> "홈");
        UsageLog.OFF.log(UsageLog.APP, "앱 실행", null);
        assertEquals(null, UsageLog.OFF.screen());
    }
}
