package planningpet.app.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.Visits;
import planningpet.app.model.WindowEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.TaskDraft;
import planningpet.usage.MemoryUsageLog;

/** 06 15번과 docs/porting/app-window.md 2절의 E-BRF 경계. at은 11월 day일 hour시, 마지막으로 연 날, 연속 접속 일수다. */
class AppControllerShownTest {
    private AppData data;
    private AppController app;
    private int saves;
    private int heard;
    private boolean failing;
    /** 다음에 읽을 때 다른 앱이 저장해 둔 마지막으로 연 날. 없으면 null이다. */
    private LocalDate other;
    private final List<String> errors = new ArrayList<>();

    void at(int day, int hour, LocalDate last, int streak) {
        ZoneId zone = ZoneId.systemDefault();
        data = new AppData(Clock.fixed(LocalDateTime.of(2026, 11, day, hour, 0).atZone(zone).toInstant(), zone));
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.CAT);
        data.setLastOpenDay(last);
        data.setStreak(streak);
        data.onChange(() -> heard++);
        app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public boolean refreshNow(AppData d) {
                boolean read = other != null;
                if (read) {
                    new Visits(d).recordOpen(other);
                }
                other = null;
                return read;
            }
            public void save(AppData d) throws IOException {
                if (failing) {
                    throw new IOException("디스크가 찼다");
                }
                saves++;
            }
        }, errors::add);
    }

    static LocalDate d(int day) { return LocalDate.of(2026, 11, day); }

    void task(String title, int day) {
        data.getBook().add(new TaskDraft(Kind.TASK, title, Category.OTHER, d(day), null, null, 30, "", null,
                null, false, null, null, false));
    }

    void shown(String line, LocalDate last, int streak) {
        app.onWindowShown();
        assertEquals(line, app.getBubble().getLine());
        assertEquals(last, data.getLastOpenDay());
        assertEquals(streak, data.getStreak());
    }

    @Test
    void T_BRF_1_briefOnFirstShow() {
        at(16, 10, d(15), 5);
        task("과제", 16);
        shown("오늘 할 일 1개 남았어.", d(16), 6);
        assertEquals(1, saves);
        assertEquals(1, heard);
    }

    @Test
    void T_BRF_2_sameDayUsual() {
        at(16, 10, d(15), 5);
        task("과제", 16);
        app.onWindowShown();
        shown("오늘 할 일 1개 남았어.", d(16), 6);
        assertEquals(1, saves);
        assertEquals(2, heard);
    }

    @Test
    void T_BRF_3_notShownSaysNothing() {
        at(16, 10, d(15), 5);
        assertFalse(app.isWindowVisible());
        assertEquals("", app.getBubble().getLine());
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 6);
    }

    @Test
    void T_BRF_4_eightDaysWelcomeBack() {
        at(16, 10, d(8), 4);
        task("과제", 16);
        shown("오랜만이야! 다시 와서 반가워. 오늘 할 일은 1개야.", d(16), 1);
    }

    @Test
    void T_BRF_5_sevenDaysBrief() {
        at(16, 10, d(9), 4);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 1);
    }

    @Test
    void T_BRF_6_firstRun() {
        at(16, 10, null, 0);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.setActiveKind(PetKind.DOG);
        shown("처음 만났네! 나는 바둑이야. 수업부터 넣어 볼까?", d(16), 1);
    }

    @Test
    void E_BRF_1_appDayEnd() {
        at(17, 3, d(16), 2);
        shown("오늘은 할 일이 없어.", d(16), 2);
        at(17, 4, d(16), 2);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(17), 3);
    }

    @Test
    void E_BRF_2_lastOpenAfterToday() {
        at(16, 10, d(20), 3);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 1);
    }

    @Test
    void E_BRF_3_eightDaysOverMonth() {
        at(8, 10, LocalDate.of(2026, 10, 31), 3);
        shown("오랜만이야! 다시 와서 반가워.", d(8), 1);
    }

    @Test
    void E_BRF_4_firstRunDayAgain() {
        at(16, 10, null, 0);
        app.onWindowShown();
        shown("오늘은 할 일이 없어.", d(16), 1);
        assertEquals(2, heard);
    }

    @Test
    void E_BRF_6_briefRecountsToday() {
        at(16, 10, d(15), 5);
        task("과제", 16);
        task("빨래", 17);
        shown("오늘 할 일 1개 남았어. 내일 '빨래'가 있어.", d(16), 6);
        app.change("일정 삭제", () -> data.getBook().delete(data.getBook().getTasks().get(0), DeleteScope.ONLY_THIS));
        assertEquals("오늘은 할 일이 없어. 내일 '빨래'가 있어.", app.getBubble().getLine());
    }

    private void otherOpened(int day) {
        other = d(day);
        app.peek();
    }

    /** 다른 앱이 먼저 열어 저장한 것을 읽었어도 이 앱도 한 번 브리핑한다(S243). */
    @Test
    void T_LIVE_1_briefAfterOther() {
        at(16, 10, d(15), 5);
        otherOpened(16);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 6);
        shown("오늘은 할 일이 없어.", d(16), 6);
        otherOpened(15); // 시계가 돌아간 사이 다른 앱이 열었다
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 2);
    }

    /** 트레이에 있던 사이 다른 앱을 날마다 썼으면 브리핑이고, 다른 앱도 오늘 처음 열었으면 오랜만이다. */
    @Test
    void T_LIVE_2_daysSinceOther() {
        at(16, 10, d(8), 4);
        otherOpened(15);
        otherOpened(16);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 2);
        at(16, 10, d(8), 4);
        otherOpened(16);
        app.change("일정 추가", () -> { }); // 연 날이 그대로인 저장
        shown("오랜만이야! 다시 와서 반가워.", d(16), 1);
    }

    /** 다른 앱이 시작한 펫의 앱 창은 그 앱이 오늘 처음 말했으면 평소의 말이고, 다음 날에 열면 브리핑이다. */
    @Test
    void T_LIVE_3_joined() {
        at(16, 10, null, 0);
        app.join();
        otherOpened(16);
        shown("오늘은 할 일이 없어.", d(16), 1);
        at(16, 10, null, 0);
        app.join();
        otherOpened(15);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(16), 2);
        at(16, 10, null, 0);
        otherOpened(16);
        app.join();
        shown("오늘은 할 일이 없어.", d(16), 1);
    }

    /** 저장에 실패한 날은 다시 열면 다시 브리핑하고, 다음 저장이 함께 세면 평소의 말이다(D-134). */
    @Test
    void T_LIVE_4_briefAgainAfterFail() {
        at(16, 10, d(15), 5);
        failing = true;
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(15), 5);
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(15), 5);
        failing = false;
        app.change("일정 추가", () -> { });
        shown("오늘은 할 일이 없어.", d(16), 6);
    }

    @Test
    void E_BRF_5_saveFailsKeepsBrief() {
        at(16, 10, d(15), 5);
        failing = true;
        shown("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", d(15), 5);
        assertEquals(List.of("연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(2, heard);
    }

    private Map<String, Object> event(WindowEvents.Trigger trigger) {
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.onWindowShown(trigger);
        return log.only("window_shown");
    }

    /** 그날 처음이면 저장한 뒤의 값, 다음은 저장 없이 남는다. */
    @Test
    void shownIsRecorded() {
        at(16, 10, d(7), 5);
        app.setView(() -> new WindowEvents.View("일정관리", 1200, 800));
        app.setSeen(() -> new WindowEvents.Seen(true, true, true, true));
        assertEquals(Map.of("trigger", "launch", "was_visible", false, "first_of_day", true, "days_since_last_open", 9L, "streak", 1L,
                "situation", "welcome_back", "saved", true, "screen", "schedule", "modal", true), event(WindowEvents.Trigger.LAUNCH));
        app.setView(() -> null);
        assertEquals(Map.of("trigger", "tray_icon", "was_visible", true, "first_of_day", false, "days_since_last_open", 0L, "streak", 1L,
                "situation", "usual", "modal", true), event(WindowEvents.Trigger.TRAY_ICON));
    }

    /** 저장하지 못하면 되돌린 값이고 saved가 거짓이다. 다시 열면 그날 처음이 다시 참이다. */
    @Test
    void shownIsRecordedWhenTheSaveFails() {
        at(16, 10, d(15), 5);
        failing = true;
        assertEquals(Map.of("trigger", "day_roll", "was_visible", false, "first_of_day", true, "days_since_last_open", 1L, "streak", 5L,
                "situation", "briefing", "saved", false, "modal", false), event(WindowEvents.Trigger.DAY_ROLL));
        failing = false;
        assertEquals(List.of(true, true, 6L), Stream.of("first_of_day", "saved", "streak").map(event(WindowEvents.Trigger.LAUNCH)::get).toList());
        at(16, 10, null, 0);
        Map<String, Object> first = event(WindowEvents.Trigger.LAUNCH);
        assertEquals("first_run", first.get("situation"));
        assertFalse(first.containsKey("days_since_last_open"));
    }

    /** 다른 앱이 오늘 먼저 열었으면 그날 처음이 아니다. */
    @Test
    void shownAfterAnotherAppOpenedToday() {
        at(16, 10, d(15), 5);
        other = d(16);
        app.peek();
        Map<String, Object> e = event(WindowEvents.Trigger.LAUNCH);
        assertEquals(List.of(false, 1L, true), List.of(e.get("first_of_day"), e.get("days_since_last_open"), e.get("saved")));
        at(16, 10, d(15), 5);
        app.setRead(() -> data.setLastOpenDay(d(16))); // 저장의 잠금 안에서 읽은 최신 값
        assertEquals(false, event(WindowEvents.Trigger.LAUNCH).get("first_of_day"));
    }

    private List<Object> snapshots(MemoryUsageLog log) {
        return log.all("state_snapshot").stream().map(p -> p.get("trigger") + " " + p.get("streak")).collect(Collectors.toList());
    }

    /** 그 앱 날짜의 첫 열기를 저장한 뒤 한 번. */
    @Test
    void stateIsRecordedOncePerDay() {
        at(16, 10, d(15), 5);
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.onWindowShown(WindowEvents.Trigger.LAUNCH);
        app.onWindowShown(WindowEvents.Trigger.TRAY_ICON);
        app.change("출석", () -> data.setPoints(50));
        assertEquals(List.of("first_open 6"), snapshots(log));
        assertEquals(List.of("window_shown", "state_snapshot"), log.names().subList(0, 2));
        at(16, 4, d(15), 5);
        MemoryUsageLog roll = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.onWindowShown(WindowEvents.Trigger.DAY_ROLL);
        assertEquals(List.of("day_roll 6"), snapshots(roll));
    }

    /** 열 때 저장하지 못했으면 그날을 함께 센 다음 저장에서 남긴다. 그 저장의 이벤트보다 뒤다. */
    @Test
    void stateIsRecordedByTheNextSave() {
        at(16, 10, d(15), 5);
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        failing = true;
        app.onWindowShown(WindowEvents.Trigger.LAUNCH);
        assertEquals(List.of(), snapshots(log));
        failing = false;
        app.change("출석", () -> data.setPoints(50));
        app.change("출석", () -> data.setPoints(60));
        app.onWindowShown(WindowEvents.Trigger.TRAY_ICON); // 이미 센 날이다
        assertEquals(List.of("missed_save 6"), snapshots(log));
        assertEquals(50L, log.only("state_snapshot").get("points"));
    }

    /** 여는 저장 사이에 다른 앱이 처음부터 시작했으면 곧 첫 화면이 될 창이라 남기지 않는다. */
    @Test
    void nothingIsRecordedWhenAnotherAppStartedOver() {
        at(16, 10, d(15), 5);
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        app.setEnded(latest -> { });
        app.setRead(data::clearPets);
        app.onWindowShown(WindowEvents.Trigger.LAUNCH);
        assertEquals(List.of(List.of(), List.of()), List.of(log.all("window_shown"), log.all("state_snapshot")));
    }
}
