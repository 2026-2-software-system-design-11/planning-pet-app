package planningpet.usage.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.usage.UsageFile;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 사용 기록 파일의 줄(D-160). */
class LinesTest {
    private enum Place { HOME }

    private static final ZonedDateTime AT = ZonedDateTime.parse("2026-12-04T09:12:03.456789+09:00[Asia/Seoul]");
    private static final Install INSTALL = new Install("8c0f", "00".repeat(32), Install.State.KEPT);

    private static final PastRuns PAST = new PastRuns("77b1", PastRuns.End.UNCLEAN, "1.0.3", 2);

    private static String event(Event e) {
        return Lines.event(2, AT, 355, e, ref -> "h-" + ref.kind());
    }

    @Test
    void headHoldsTheRunOnce() {
        RunInfo info = new RunInfo("1.0.4", "macos", "installer", false);
        assertEquals("{\"k\":\"run\",\"format\":1,\"plan_version\":1,\"install_id\":\"8c0f\",\"install_state\":\"kept\",\"run_id\":\"1f3a\","
                + "\"started\":\"2026-12-04T09:12:03.456+09:00\",\"app_version\":\"1.0.4\",\"os_family\":\"macos\",\"run_form\":\"installer\","
                + "\"is_internal\":false,\"consent_state\":\"unknown\",\"custom_folder\":false,\"lock\":\"held\",\"prev_run_end\":\"none\",\"other_runs_open\":0}\n",
                Lines.run(new Lines.Run(INSTALL, "1f3a", AT, info, false, true, PastRuns.NONE, false)));
        Map<String, Object> other = UsageFile.object(Lines.run(new Lines.Run(INSTALL, "1f3a", AT,
                new RunInfo("1\"\\\n", "a", "b", true), true, false, PAST, true)).strip());
        assertEquals(List.of("1\"\\\n", true, true, "none", true), List.of(other.get("app_version"), other.get("is_internal"),
                other.get("custom_folder"), other.get("lock"), other.get("reopened")));
        assertEquals(List.of("77b1", "unclean", "1.0.3", 2L), List.of(other.get("prev_run_id"), other.get("prev_run_end"),
                other.get("prev_app_version"), other.get("other_runs_open")));
        assertFalse(Lines.run(new Lines.Run(INSTALL, "1f3a", AT, info, false, true, PastRuns.NONE, false)).contains(INSTALL.salt()));
    }

    @Test
    void eventIsOneLine() {
        assertEquals("{\"seq\":2,\"t\":\"2026-12-04T09:12:03.456+09:00\",\"up\":355,\"day\":\"2026-12-04\",\"e\":\"task_completed\","
                + "\"p\":{\"task_ref\":\"h-TASK\",\"list\":\"home\",\"points\":10,\"sample\":false,\"due\":\"2026-12-31\","
                + "\"refs\":[\"h-SERIES\",3]}}\n",
                event(Event.of("task_completed").with("task_ref", Ref.task("t1")).with("list", Place.HOME).with("points", 10)
                        .with("sample", false).with("due", LocalDate.of(2026, 12, 31)).with("refs", List.of(Ref.series("s"), 3))));
    }

    /** 속성이 없으면 p가 없고, 04:00 앞은 전날이며, UTC의 오프셋도 적는다. */
    @Test
    void noPropsAppDayAndOffset() {
        assertEquals("{\"seq\":1,\"t\":\"2026-12-04T03:59:59.000+00:00\",\"up\":0,\"day\":\"2026-12-03\",\"e\":\"x\"}\n",
                Lines.event(1, ZonedDateTime.parse("2026-12-04T03:59:59Z"), 0, Event.of("x"), Ref::id));
    }

    @Test
    void endCounts() {
        assertEquals("{\"k\":\"end\",\"last\":2,\"lost\":1,\"write_failures\":3}\n", Lines.end(2, 1, 3));
    }

    /** 검사가 쓰는 읽기: 덜 쓴 줄은 버리고 세고, 같은 순번은 하나이며, 줄인 파일도 읽는다. */
    @Test
    void filesAreReadBack(@TempDir Path folder) throws IOException {
        String text = Lines.run(new Lines.Run(INSTALL, "1f3a", AT, new RunInfo("1", "a", "b", false), false, true, PastRuns.NONE, false))
                + event(Event.of("x").with("many", List.of())) + "{\"seq\":3,\"t\":\"20\n" + event(Event.of("x")) + Lines.end(2, 0, 1);
        Path plain = Files.writeString(folder.resolve("run.jsonl"), text);
        ByteArrayOutputStream zipped = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(zipped)) {
            out.write(text.getBytes());
        }
        Path gz = Files.write(folder.resolve("run.jsonl.gz"), zipped.toByteArray());
        UsageFile read = UsageFile.read(plain);
        assertEquals(read, UsageFile.read(gz));
        assertEquals(List.of(1, List.of(2L), 2L, 1), List.of(read.heads().size(), read.seqs(), read.end().get("last"), read.dropped()));
        assertEquals(Map.of("many", List.of()), read.events().get(0).get("p"));
    }

    @Test
    void readingTakesOnlyWholeObjects() {
        for (String bad : new String[] {"", "1", "{\"a\":1,}", "{\"a\":1}x", "{\"a\":1 }", "{a:1}", "{\"a\":1,\"a\":2}"}) {
            assertNull(UsageFile.object(bad), bad);
        }
        assertEquals(Map.of("a", List.of(1L, "\"\n", true), "b", Map.of()), UsageFile.object("{\"a\":[1,\"\\\"\\u000a\",true],\"b\":{}}"));
    }
}
