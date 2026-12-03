package planningpet.usage;

import java.time.ZonedDateTime;
import planningpet.usage.model.Event;
import planningpet.usage.model.UsageLog;

/** 늘 던지는 기록. 기록이 실패해도 앱이 그대로인지 본다. */
public final class BrokenUsageLog implements UsageLog {
    public int tried;

    @Override
    public void add(ZonedDateTime at, Event event) {
        tried++;
        throw new IllegalStateException("기록하지 못함");
    }
}
