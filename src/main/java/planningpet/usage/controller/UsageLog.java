package planningpet.usage.controller;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import planningpet.usage.model.Json;
import planningpet.usage.model.UsageSink;

/**
 * 로그 컨트롤러(docs/research/usage-log.md 2절, 3절). 실행에 하나이고 Main이 만든다. 이벤트마다 설치 id, 실행 id, 순번, 시각, 지금 포인트를
 * 붙여 한 줄로 넘긴다. 이름과 항목은 검증에 쓴 시뮬레이터(docs/qa/log-persona/sim.py)와 같아서 docs/qa/log-eval/eval.py가 그대로 읽는다.
 * 사용자가 쓴 글(일정 제목, 메모, 펫 이름, 검색어)은 받지 않는다.
 */
public final class UsageLog {
    public static final String APP = "앱 창";
    public static final String SCREEN = "화면 이동";
    public static final String WINDOW = "창";
    public static final String SAVED = "저장된 행동";
    public static final String SHOP = "상점 조작";

    /** 아무것도 남기지 않는다. 검사가 만드는 controller가 쓴다. */
    public static final UsageLog OFF = new UsageLog("", Clock.systemDefaultZone(), UsageSink.OFF);

    /** 앱 창 보임을 두 길(앱 코드와 운영체제의 창 사건)이 함께 알릴 때 하나만 남기는 사이(ms). */
    static final long SHOWN_GAP_MS = 1500;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSXXX");

    private final String install;
    private final String run = UUID.randomUUID().toString();
    private final Clock clock;
    private final UsageSink sink;
    private final LongSupplier millis;
    private long seq;
    /** 지금 앱 데이터의 포인트. 데이터를 읽기 전이면 null이고 그때는 포인트를 비운다. */
    private IntSupplier points;
    /** 지금 보이는 화면 이름. 앱 창이 없으면 null을 돌려준다. */
    private Supplier<String> screen = () -> null;
    private long shownAt = Long.MIN_VALUE / 2;

    public UsageLog(String install, Clock clock, UsageSink sink) {
        this(install, clock, sink, () -> System.nanoTime() / 1_000_000);
    }

    UsageLog(String install, Clock clock, UsageSink sink, LongSupplier millis) {
        this.install = install;
        this.clock = clock;
        this.sink = sink;
        this.millis = millis;
    }

    /** 이벤트의 대상. 값에 null을 넣을 수 있고 넣은 차례대로 쓴다. 키와 값을 번갈아 받는다. */
    public static Map<String, Object> target(Object... keysAndValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
            m.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return m;
    }

    /** 포인트를 읽을 앱 데이터. 앱 controller를 새로 만들 때마다 그것의 데이터로 바꾼다. */
    public synchronized void points(IntSupplier points) {
        if (this != OFF) {
            this.points = points;
        }
    }

    /** 지금 보이는 화면을 읽는 곳. Main이 앱 창을 만들 때 넣는다. */
    public synchronized void screen(Supplier<String> screen) {
        if (this != OFF) {
            this.screen = screen;
        }
    }

    public synchronized String screen() {
        return screen.get();
    }

    public void log(String kind, String name, Map<String, Object> target) {
        log(kind, name, target, null);
    }

    /** 이벤트 하나. saved는 저장된 행동에만 넣고 나머지는 null이다. 무엇이 잘못돼도 앱 동작을 막지 않는다. */
    public synchronized void log(String kind, String name, Map<String, Object> target, Boolean saved) {
        if (sink == UsageSink.OFF) {
            return;
        }
        try {
            seq++;
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("설치 id", install);
            e.put("실행 id", run);
            e.put("순번", seq);
            e.put("시각", ZonedDateTime.now(clock).format(TIME));
            e.put("종류", kind);
            e.put("이름", name);
            e.put("대상", target == null ? Map.of() : target);
            e.put("포인트", points == null ? null : points.getAsInt());
            e.put("저장", saved);
            sink.write(Json.of(e));
        } catch (RuntimeException ignored) {
            // 로그를 남기지 못해도 앱은 그대로 돈다(usage-log.md 3절).
        }
    }

    /**
     * 앱 창 보임(2-1). 까닭은 앱 시작, 트레이 열기, 알림 누름, 다시 실행, 펼침, 다른 앱에서 돌아옴이다. 한 번 보인 것을 앱 코드와 운영체제의
     * 창 사건이 함께 알리므로, 앞의 것에서 SHOWN_GAP_MS 안에 온 것은 버린다.
     */
    public synchronized void shown(String cause, String screenName) {
        long now = millis.getAsLong();
        if (now - shownAt < SHOWN_GAP_MS) {
            return;
        }
        shownAt = now;
        log(APP, "앱 창 보임", target("까닭", cause, "화면", screenName));
    }

    /** 저장된 행동(2-4). before는 바꾸기 전 포인트다. */
    public void saved(String what, int before, boolean ok) {
        log(SAVED, what, target("전 포인트", before), ok);
    }

    /** 받은 줄을 다 쓰고 닫는다. 앱이 끝날 때 한 번 부른다. */
    public void close() {
        sink.close();
    }
}
