package planningpet.usage;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import planningpet.usage.controller.UsageLog;
import planningpet.usage.model.UsageSink;

/** 받은 줄을 들고 있는 사용 로그. 검사가 이벤트를 "종류/이름 대상 포인트 저장"의 짧은 글로 견준다. */
public final class Recorded implements UsageSink {
    private static final Pattern EVENT = Pattern.compile(
            "\"종류\": \"(.*?)\", \"이름\": \"(.*?)\", \"대상\": (\\{.*?\\}), \"포인트\": (.*?), \"저장\": (.*?)\\}$");
    public final List<String> lines = new ArrayList<>();
    public final UsageLog log;

    public Recorded() {
        log = new UsageLog("설치", Clock.fixed(Instant.parse("2026-12-19T01:00:00Z"), ZoneId.of("Asia/Seoul")), this);
    }

    @Override
    public void write(String line) {
        lines.add(line);
    }

    @Override
    public void close() {
    }

    /** 이벤트마다 "종류/이름 대상"이다. 포인트와 저장은 with가 참일 때 " 포인트 저장"으로 붙인다. */
    public List<String> events(boolean with) {
        List<String> out = new ArrayList<>();
        for (String l : lines) {
            Matcher m = EVENT.matcher(l);
            if (!m.find()) {
                throw new AssertionError("형식이 다른 줄: " + l);
            }
            out.add(m.group(1) + "/" + m.group(2) + " " + m.group(3) + (with ? " " + m.group(4) + " " + m.group(5) : ""));
        }
        return out;
    }

    public List<String> events() {
        return events(false);
    }
}
