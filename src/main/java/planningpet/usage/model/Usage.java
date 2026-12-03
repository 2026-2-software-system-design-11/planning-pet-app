package planningpet.usage.model;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** 화면과 controller가 부르는 기록의 앞. 앱에 하나이고 어느 스레드에서나 부른다. 기록의 오류가 밖으로 나가지 않는다(D-161). */
public final class Usage {
    /** 아무것도 하지 않는다. 이벤트를 만드는 일도 부르지 않는다. */
    public static final Usage NONE = new Usage(Clock.systemDefaultZone(), UsageLog.NONE, e -> { });
    /** 오류의 자리로 치지 않는 클래스. 어느 이벤트에서 났는지 알 수 없다. */
    private static final Set<String> FRONT = Set.of(Event.class.getName(), Ref.class.getName(), Usage.class.getName());
    private final Clock clock;
    private final UsageLog log;
    private final Consumer<Throwable> broken;
    private final Set<String> told = ConcurrentHashMap.newKeySet();
    /** 이 스레드가 저장의 변경 안에 있는가. */
    private final ThreadLocal<Boolean> editing = ThreadLocal.withInitial(() -> false);

    /** 오류가 난 곳. 기록하는 코드, 데이터 변경 알림을 받는 화면, 그 밖의 잡히지 않은 것. */
    public enum Source { USAGE, LISTENER, UNCAUGHT }

    /** 앱의 것. 기록하다 난 오류는 같은 자리마다 한 번 app_error로 적는다. */
    public Usage(Clock clock, UsageLog log) {
        this.clock = clock;
        this.log = log;
        this.broken = e -> error(Source.USAGE, e);
    }

    /** 검사의 것. 기록하다 난 오류를 broken에 넘긴다. broken이 던지면 그대로 나간다. */
    public Usage(Clock clock, UsageLog log, Consumer<Throwable> broken) {
        this.clock = clock;
        this.log = log;
        this.broken = broken;
    }

    /** 지금 시각을 찍어 log에 넘긴다. */
    public void record(Supplier<Event> event) {
        safely(() -> {
            if (editing.get()) {
                throw new IllegalStateException("저장의 변경 안에서 기록했다");
            }
            log.add(ZonedDateTime.now(clock), Objects.requireNonNull(event.get()));
        });
    }

    /** 저장의 변경 edit를 부른다. 그동안 같은 스레드의 record는 적지 않고 오류로 알린다. edit가 던진 것은 그대로 나간다. */
    public void inEdit(Runnable edit) {
        boolean was = editing.get();
        editing.set(true);
        try {
            edit.run();
        } finally {
            editing.set(was);
        }
    }

    /** 저장과 잇는 자리에서 부르는 기록(saved, failed, changed)을 감싼다. */
    public void safely(Runnable run) {
        if (log == UsageLog.NONE) {
            return;
        }
        try {
            run.run();
        } catch (Throwable e) {
            broken.accept(e);
        }
    }

    /** 오류의 종류와 자리를 적는다. 같은 종류와 자리는 한 번이다. 예외의 글은 적지 않고 아무것도 던지지 않는다. */
    public void error(Source source, Throwable e) {
        if (log == UsageLog.NONE) {
            return;
        }
        try {
            String frame = frame(e);
            if (told.add(source + " " + frame)) {
                log.add(ZonedDateTime.now(clock), Event.of("app_error").with("source", source)
                        .code("error_class", e.getClass().getName()).code("frame", frame));
            }
        } catch (Throwable ignored) {
            // 오류를 적는 일도 앱을 막지 않는다.
        }
    }

    /** 오류가 난 클래스와 줄. 기록의 앞을 지나 처음 만나는 앱의 클래스이고 없으면 맨 앞이다. */
    private static String frame(Throwable e) {
        StackTraceElement[] stack = e.getStackTrace();
        return Arrays.stream(stack).filter(f -> f.getClassName().startsWith("planningpet.") && !FRONT.contains(f.getClassName()))
                .findFirst().or(() -> Arrays.stream(stack).findFirst())
                .map(f -> f.getClassName() + ":" + f.getLineNumber()).orElse("none");
    }
}
