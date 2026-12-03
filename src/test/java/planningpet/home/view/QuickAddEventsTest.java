package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.home.model.HomeEvents;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.FieldError;
import planningpet.schedule.model.ScheduleParser;
import planningpet.usage.MemoryUsageLog;

/** 빠른 추가를 누른 것의 사용 기록(docs/data/events-c.md). 지금은 11-18(수) 10:00이고 15:00에 60분 할 일이 있다. */
@ExtendWith(ThemeOn.class)
class QuickAddEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00", task("회의", d(18)).at("15:00").minutes(60).task());
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final MainScreen home = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));
    private boolean overlap;

    QuickAddEventsTest() {
        data.setNextSeq(2);
        home.onQuickAdd = d -> new TaskController(data, app).add(d, o -> overlap);
    }

    private Map<String, Object> enter(String text) {
        home.type(text);
        home.quick.postActionEvent();
        return log.all("quick_add_submitted").getLast();
    }

    private static Object read(Map<String, Object> got) {
        return Stream.of("date", "time", "minutes", "due", "repeat").filter(k -> got.get("read_" + k).equals(true)).toList();
    }

    /** 넣은 것 하나의 모든 값. task_added와 같은 가명이다. */
    @Test
    void added() {
        home.type("내일 3시 회의 2시간 https://a.b");
        home.quickButton.doClick(0);
        Map<String, Object> got = log.without("compose_seconds", "quick_add_submitted").get(0);
        assertEquals(log.only("task_added").get("task_ref"), got.get("task_ref"));
        assertEquals(List.of("added", "button", List.of("date", "time", "minutes"), "read", 30L, 120L, false, 24L, true, true),
                List.of(got.get("result"), got.get("via"), read(got), got.get("unread_reason"), got.get("chip_minutes"), got.get("minutes_used"),
                        got.get("past_warned"), got.get("text_len"), got.get("has_url"), got.get("has_digit")));
        assertEquals(15, got.size());
    }

    /** 넣지 못한 까닭마다 하나이고 일정의 가명이 없다. */
    @Test
    void notAdded() {
        assertEquals("blank", enter("  ").get("result"));
        assertEquals("invalid", enter("어제까지 보고서").get("result"));
        assertEquals("overlap_cancel", enter("오늘 3시 회의").get("result"));
        overlap = true;
        store.failing = true;
        assertEquals("save_failed", enter("오늘 3시 회의").get("result"));
        assertEquals(List.of(4, 1L), List.of(log.all("quick_add_submitted").size(),
                log.all("quick_add_submitted").stream().filter(p -> !p.containsKey("compose_seconds")).count()));
        assertEquals(0, log.all("quick_add_submitted").stream().filter(p -> p.containsKey("task_ref")).count());
    }

    /** 막힌 첫 칸과 글의 종류, 막힌 칸의 수다. 막히지 않은 것에는 없다. */
    @Test
    void invalid() {
        assertEquals(List.of("due", "due_before_today", 1L), wrong(enter("어제까지 보고서")));
        assertEquals(List.of("start", "start_end", 1L), wrong(enter("오늘 22시 회의 12시간")));
        ScheduleParser.Reading read = ScheduleParser.read("보고서", data.now(), data.getWeekStart());
        data.usage().record(() -> HomeEvents.submitted(HomeEvents.Result.INVALID, HomeEvents.SubmitVia.ENTER, read, 30,
                read.parsed().draft(d(18), 30, d(18)), false, new HomeEvents.Typing(3, false, false, null), null,
                List.of(new FieldError(FieldError.Id.REPEAT_NO_DAY, "글"), new FieldError(FieldError.Id.TITLE_LONG, "글"))));
        assertEquals(List.of("repeat", "repeat_no_day", 2L), wrong(log.all("quick_add_submitted").getLast()));
        overlap = true;
        Map<String, Object> added = enter("오늘 3시 회의");
        assertEquals("added", added.get("result"));
        assertEquals(List.of(), Stream.of("field", "message_id", "error_count").filter(added::containsKey).toList());
        assertEquals(List.of(), Stream.of("field", "message_id", "error_count").filter(enter("  ")::containsKey).toList());
    }

    private static List<Object> wrong(Map<String, Object> got) {
        return List.of(got.get("field"), got.get("message_id"), got.get("error_count"));
    }

    /** 무엇을 읽었고 왜 읽지 않았는가, 지금보다 전이라고 알렸는가. */
    @Test
    void readings() {
        Map<String, Object> past = enter("어제 3시 보고서");
        assertEquals(List.of(true, "read", false), List.of(past.get("past_warned"), past.get("unread_reason"), past.get("has_url")));
        assertEquals(List.of("date", "due"), read(enter("금요일까지 자소서")));
        assertEquals(List.of("date", "time", "repeat"), read(enter("매주 월수금 7시 영어")));
        assertEquals("none_found", enter("팀 회의").get("unread_reason"));
        assertEquals("many_dates", enter("월요일이나 화요일 회의").get("unread_reason"));
        assertEquals("word_part", enter("오늘의 일기").get("unread_reason"));
        assertEquals("repeat_unsupported", enter("격주 월요일 운동").get("unread_reason"));
        assertEquals("read", enter("통계 과제 2시간").get("unread_reason"));
    }
}
