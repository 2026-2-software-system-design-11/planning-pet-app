package planningpet.pet.model;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 펫 표정 고르기(06 35번, D-127). 상황 값만 받는 순수 함수다. 이름은 리그 parts.json의 emotions다. */
public final class PetFace {
    public static final String LEVEL_UP = "level_up", WORRY = "worry", SLEEP = "sleep", RELAXED = "relaxed_all_done",
            CURIOUS = "curious_gaze";

    private PetFace() {
    }

    /** 한 순간의 상황: 이 펫의 레벨이 오른 말이 있음, 걱정할 때, 따라보는 중, 앱 시각, 오늘 할 일을 다 끝냄. */
    public record Cue(boolean levelUp, boolean worry, boolean curious, LocalTime time, boolean allDone) { }

    /** 조건이 맞는 첫 표정. 없으면 null이고 자세의 얼굴이다. 차례는 아래 목록 한 곳이다(D-127 (6)). */
    public static String pick(Cue c) {
        Map<String, Boolean> order = new LinkedHashMap<>();
        order.put(LEVEL_UP, c.levelUp());
        order.put(WORRY, c.worry());
        order.put(SLEEP, c.time().getHour() < 4);
        order.put(RELAXED, c.allDone());
        order.put(CURIOUS, c.curious());
        return order.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).findFirst().orElse(null);
    }
}
