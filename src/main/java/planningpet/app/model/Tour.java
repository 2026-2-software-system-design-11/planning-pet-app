package planningpet.app.model;

import java.util.List;
import java.util.Map;
import java.util.Set;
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
}
