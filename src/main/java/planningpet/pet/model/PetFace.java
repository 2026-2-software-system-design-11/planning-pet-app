package planningpet.pet.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import planningpet.reward.model.DailyProgress;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;

/** 펫 표정 고르기(06 35번, D-127). 상황 값만 받는 순수 함수다. 이름은 리그 parts.json의 emotions다. */
public final class PetFace {
    public static final String LEVEL_UP = "level_up", WORRY = "worry", SLEEP = "sleep", RELAXED = "relaxed_all_done",
            CURIOUS = "curious_gaze";
    /** 걱정이 브리핑 뒤 남는 초, 말 한 글자의 입 초와 그 아래 끝, 위 끝, 입이 바뀌는 간격(초). */
    public static final double WORRY_SECONDS = 3, TALK_PER_CHAR = 0.08, TALK_MIN = 1, TALK_MAX = 3, MOUTH_SWAP = 0.25;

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

    /** 걱정할 일: 날짜가 오늘 전인 끝내지 않은 보통 할 일(지난 반복 사본은 빼고, D-69), 마감이 지난 기간 할 일. */
    public static boolean overdue(Task t, LocalDate today) {
        return t.pastDue(today) || t.getKind() == Kind.TASK && !t.period() && !t.isDone() && t.getDate().isBefore(today)
                && !t.pastCopy(today);
    }

    /** 브리핑 뒤 3초 안이고 걱정할 일이 있다. 브리핑이 없었으면 sinceBriefing은 무한대다. */
    public static boolean worry(double sinceBriefing, List<Task> tasks, LocalDate today) {
        return sinceBriefing >= 0 && sinceBriefing < WORRY_SECONDS && tasks.stream().anyMatch(t -> overdue(t, today));
    }

    /** 오늘 할 일(13번)이 하나 이상이고 모두 끝냈다. */
    public static boolean allDone(TaskBook book, LocalDate today) {
        DailyProgress d = DailyProgress.of(book, today);
        return !d.isEmpty() && d.getDone() == d.getTotal();
    }

    /** 말 line의 입 길이(초): 글자당 0.08초, 1초에서 3초 사이. */
    public static double talkSeconds(String line) {
        return Math.max(TALK_MIN, Math.min(TALK_MAX, line.codePointCount(0, line.length()) * TALK_PER_CHAR));
    }

    /** 말이 뜬 뒤 sinceLine초에 입이 talk_o인가. 0.25초마다 talk_o부터 오가고, 움직임 줄이기이면 그 길이 내내 talk_o다. */
    public static boolean mouthOpen(double sinceLine, String line, boolean reduced) {
        if (sinceLine < 0 || sinceLine >= talkSeconds(line)) {
            return false;
        }
        return reduced || (int) (sinceLine / MOUTH_SWAP) % 2 == 0;
    }
}
