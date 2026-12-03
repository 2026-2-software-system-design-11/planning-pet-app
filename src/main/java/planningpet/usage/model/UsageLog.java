package planningpet.usage.model;

import java.time.ZonedDateTime;

/** 기록을 받는 곳. 부른 스레드를 기다리게 하지 않고 예외를 던지지 않는다. */
public interface UsageLog {
    UsageLog NONE = (at, event) -> { };

    void add(ZonedDateTime at, Event event);
}
