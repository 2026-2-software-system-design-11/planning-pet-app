package planningpet.app.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.shop.model.ItemId;

/** 하루에 한 번의 상태(docs/data/events-b.md). 오늘은 11-18(수)이다. */
class StateEventsTest {
    @Test
    void snapshotCounts() {
        AppData data = Apps.data("2026-11-18T10:00",
                task("오늘 끝냄", d(18)).id("a").at("09:00").done(d(18)).task(),
                task("오늘 수업", d(18)).id("b").kind(Kind.FIXED).at("13:00").task(),
                task("오늘 시각 없음", d(18)).id("c").task(),
                task("지난 일", d(17)).id("e").at("09:00").task(),
                task("기간", d(16)).id("f").period(d(16), d(20)).task(),
                task("지난 기간", d(10)).id("g").period(d(10), d(12)).task(),
                task("지난 습관", d(17)).id("i").at("08:00").series("S", Repeat.DAILY).task(),
                task("다음 주 수업", d(24)).id("j").kind(Kind.FIXED).at("13:00").task(),
                task("일요일 수업", d(22)).id("h").kind(Kind.FIXED).at("13:00").task());
        data.setPoints(-30);
        data.setStreak(4);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.pet(PetKind.CAT).setExp(60);
        data.setRewardCount(d(17), 3);
        data.setOwnedItems(Set.of(ItemId.values()[0], ItemId.values()[1]));
        data.setPlacedItems(Set.of(ItemId.values()[0]));
        data.setTourDay(d(15));
        data.setWeekStart(DayOfWeek.MONDAY);
        data.setReduceMotion(true);
        Map<String, Object> p = new HashMap<>(Map.of("trigger", "first_open", "points", -30L, "streak", 4L, "exp_cat", 60L, "exp_dog", 0L,
                "level_active", 2L, "active_kind", "cat", "tasks_total", 9L, "today_tasks", 2L, "today_done", 1L));
        p.putAll(Map.of("today_untimed", 2L, "past_undone", 2L, "period_open", 2L, "untimed_week", 2L, "fixed_week", 2L,
                "reward_count_yesterday", 3L, "owned_items", 2L, "placed_items", 1L, "catalog_size", (long) ItemId.values().length, "worn_count", 1L));
        p.putAll(Map.of("samples_left", 0L, "tour_day_set", true, "tour_days", 3L, "calendar_fixed", false, "list_click", false,
                "reduce_motion", true, "week_start", "monday", "win_w", 1200L, "win_h", 800L));
        assertEquals(p, StateEvents.snapshot(data, StateEvents.Trigger.FIRST_OPEN, new WindowEvents.View("홈", 1200, 800)).props());
    }

    /** 모르는 값은 적지 않는다. */
    @Test
    void unknownValuesAreLeftOut() {
        AppData data = Apps.data("2026-11-18T10:00");
        data.setRewardCount(d(18), 1);
        Map<String, Object> p = StateEvents.snapshot(data, StateEvents.Trigger.DAY_ROLL, null).props();
        for (String key : new String[] {"exp_dog", "reward_count_yesterday", "tour_days", "win_w", "win_h"}) {
            assertEquals(false, p.containsKey(key), key);
        }
        data.setRewardCount(d(15), 5);
        assertEquals(0L, StateEvents.snapshot(data, StateEvents.Trigger.DAY_ROLL, null).props().get("reward_count_yesterday"));
    }
}
