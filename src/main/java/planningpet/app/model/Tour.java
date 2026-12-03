package planningpet.app.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import planningpet.common.model.Words;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Task;

/** 예시로 둘러보기(06 31번, D-153). */
public final class Tour {
    private Tour() {
    }

    /**
     * 둘러보는 중인가. 시작한 앱 날짜가 오늘이고 남은 예시(고치지 않은 것)가 있다. 시작한 날이 없으면(바로 시작, 예시를 지움, 옛 데이터)
     * 아니다.
     */
    public static boolean on(AppData data) {
        return data.today().equals(data.getTourDay()) && !Examples.samples(data).isEmpty();
    }

    /**
     * 처음부터 시작하기(06 31번). 예시(고친 것도)와 펫과 받은 것을 처음 값으로 한다. 새로 넣은 일정, 설정, 창 닫기 안내는 그대로다. 시작한 날이
     * 없거나(다른 앱이 예시를 지움) 펫이 없으면(다른 앱이 먼저 시작함) 아무것도 바꾸지 않고 거짓이다. 물음 창이 떠 있는 사이 날이 바뀌어도 한다.
     */
    public static boolean startOver(AppData data) {
        if (data.getTourDay() == null || data.getPets().isEmpty()) {
            return false;
        }
        List<Task> all = List.copyOf(data.getBook().getTasks());
        all.stream().filter(t -> data.getSampleIds().contains(t.getId()))
                .forEach(t -> data.getBook().delete(t, DeleteScope.ONLY_THIS));
        data.getBook().forgetRewards();
        data.setSamples(Set.of(), Map.of());
        data.setTourDay(null);
        data.clearPets();
        data.setActiveKind(null);
        data.setPoints(0);
        data.setRewardCount(null, 0);
        data.setAttendanceDay(null);
        data.setAttendDays(Set.of());
        data.setLastOpenDay(null);
        data.setStreak(0);
        data.setOwnedItems(Set.of());
        data.setPlacedItems(Set.of());
        return true;
    }

    /** 둘러보기 끝내기 창의 글(05 "그 밖의 창과 알림", D-153). 0인 것과 0보다 작은 포인트는 적지 않는다. 반복 일정은 하나로 센다. */
    public static String question(AppData data) {
        List<String> gone = new ArrayList<>();
        Set<String> ids = data.getSampleIds();
        long edited = count(data, t -> ids.contains(t.getId()) && Examples.edited(data, t));
        if (edited > 0) {
            gone.add("고친 예시 " + edited + "개");
        }
        data.getPets().forEach(p -> gone.add(p.getName()));
        if (data.getPoints() > 0) {
            gone.add(data.getPoints() + "P");
        }
        if (!data.getOwnedItems().isEmpty()) {
            gone.add("산 물건 " + data.getOwnedItems().size() + "개");
        }
        long mine = count(data, t -> !ids.contains(t.getId()));
        return "처음부터 시작하면 예시와 " + String.join(", ", gone) + Words.josa(gone.get(gone.size() - 1), "이", "가") + " 사라져요."
                + (mine > 0 ? " 새로 넣은 일정 " + mine + "개는 그대로 남아요." : "");
    }

    /** 가운데 단추의 글. 펫이 둘이면 이름을 적지 않는다(S511). */
    public static String keep(AppData data) {
        if (data.getPets().size() > 1) {
            return "예시만 지우고 계속하기";
        }
        String name = data.activePet().getName();
        return "예시만 지우고 " + name + Words.josa(name, "과", "와") + " 계속하기";
    }

    private static long count(AppData data, Predicate<Task> which) {
        return data.getBook().getTasks().stream().filter(which)
                .map(t -> t.getSeriesId() != null ? t.getSeriesId() : t.getId()).distinct().count();
    }
}
