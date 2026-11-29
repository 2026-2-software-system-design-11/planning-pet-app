package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.Apps;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.model.Task;

/** 자동 배치 결과 창. 번호는 docs/porting/auto-place-dialog.md 2절이다. 주는 11-16(월)부터이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class AutoPlaceDialogTest {
    private static final String TAIL = "까지, 할 일마다 그 날짜(기간 할 일은 기간) 안의 빈 시간에 놓았어요";

    /** now에 일정 have가 있는 앱에서 weekStart 주의 결과 창을 만든다. */
    private static AutoPlaceDialog open(String now, LocalDate weekStart, Task... have) {
        return new AutoPlaceDialog(Apps.data(now, have), weekStart, LocalDateTime.parse(now));
    }

    /** 이번 주 10:02는 10:05부터, 07:00은 그날 09:00부터, 다른 주는 첫날 09:00부터다. 끝은 주의 마지막 날이다(E-APD-1). */
    @Test
    void eApd1Head() {
        assertEquals(List.of("11월 18일 10:05부터 11월 22일" + TAIL, "11월 18일 09:00부터 11월 22일" + TAIL, "11월 23일 09:00부터 11월 29일" + TAIL),
                Stream.of(open("2026-11-18T10:02", d(16)), open("2026-11-18T07:00", d(16)), open("2026-11-18T10:02", d(23)))
                        .map(a -> a.head.getText()).toList());
    }
}
