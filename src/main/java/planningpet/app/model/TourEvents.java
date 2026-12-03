package planningpet.app.model;

import java.time.temporal.ChronoUnit;
import planningpet.usage.model.Event;

/** 둘러보기 끝내기의 사용 기록(docs/data/events-a.md). */
public final class TourEvents {
    private TourEvents() {
    }

    /** 둘러보기 끝내기 창의 단추 차례. 단추 없이 닫으면 CLOSED다. */
    public enum Answer {
        START_OVER, CLEAR_SAMPLES, CANCEL, CLOSED;

        /** 고른 단추의 번호로 찾는다. */
        public static Answer of(int button) {
            return button < 0 ? CLOSED : values()[button];
        }
    }

    public static Event endAnswered(Answer answer, long seconds) {
        return Event.of("tour_end_answered").with("answer", answer).with("seconds", seconds);
    }

    /** 처음부터 시작하면 사라지는 것의 수. 바꾸기 앞의 최신 값으로 센다. */
    public record Lost(int points, long tasks, int items, int attendDays, long tourDays) {
        /** 시작한 날이 없으면 바꿀 것이 없어 null이다. */
        public static Lost of(AppData data) {
            return data.getTourDay() == null ? null : new Lost(data.getPoints(),
                    data.getBook().getTasks().stream().filter(t -> data.getSampleIds().contains(t.getId())).count(),
                    data.getOwnedItems().size(), data.getAttendDays().size(), ChronoUnit.DAYS.between(data.getTourDay(), data.today()));
        }
    }

    public static Event startedOver(Lost lost) {
        return Event.of("started_over").with("points_lost", lost.points()).with("tasks_cleared", lost.tasks())
                .with("items_lost", lost.items()).with("attend_days_lost", lost.attendDays()).with("tour_days", lost.tourDays());
    }
}
