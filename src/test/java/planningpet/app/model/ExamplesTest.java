package planningpet.app.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import planningpet.schedule.model.Kind;

/** 06 31번의 fill 몫과 docs/porting/examples.md C5a의 E-EX 경계. */
class ExamplesTest {
    /** now에 멈춘 시계와 한 주 시작 week로 예시를 넣은 앱 데이터. */
    private static AppData filled(String now, DayOfWeek week) {
        AppData data = Apps.data(now);
        data.setWeekStart(week);
        Examples.fill(data);
        return data;
    }

    /** 고정 일정 사본의 "제목 날짜", 날짜 순. */
    private static List<String> lectures(AppData data) {
        return data.getBook().getTasks().stream().filter(t -> t.getKind() == Kind.FIXED)
                .sorted((a, b) -> a.getDate().compareTo(b.getDate()))
                .map(t -> t.getTitle() + " " + t.getDate()).toList();
    }

    @Test
    void T_EX_5_sundayStart() {
        AppData data = filled("2026-11-22T10:00", DayOfWeek.MONDAY);
        List<String> shown = new ArrayList<>();
        for (int day = 23; day <= 29; day++) {
            data.getBook().dayPlan(d(day)).timed().forEach(t -> shown.add(t.getTitle() + " " + t.getDate()));
        }
        assertEquals(List.of("자료구조 2026-11-23", "운영체제 2026-11-24", "자료구조 2026-11-25", "운영체제 2026-11-26"),
                shown);
    }

    @Test
    void E_EX_1_weekStartsSunday() {
        AppData wed = filled("2026-11-18T10:00", DayOfWeek.SUNDAY);
        assertEquals("자료구조 2026-11-16", lectures(wed).get(0));
        assertEquals("운영체제 2026-12-10", lectures(wed).get(15));
        AppData sun = filled("2026-11-22T10:00", DayOfWeek.SUNDAY);
        assertEquals("자료구조 2026-11-23", lectures(sun).get(0));
        assertEquals("운영체제 2026-12-17", lectures(sun).get(15));
    }
}
