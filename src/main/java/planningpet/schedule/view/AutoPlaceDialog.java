package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import planningpet.app.model.AppData;
import planningpet.common.model.AppDay;
import planningpet.common.model.Rules;
import planningpet.schedule.model.AutoPlacer;

/**
 * 자동 배치 결과 창(05, UC-11, 프로토타입 AutoPlaceDialog). 보이는 주의 자동 배치 안을 저장하기 전에 보이고 적용을 눌러야 저장한다.
 * 창 내용과 띄우기를 나눈다(docs/porting/auto-place-dialog.md).
 */
public final class AutoPlaceDialog {
    final JLabel head;
    private final JPanel panel = new JPanel(new BorderLayout(0, 8));

    /** 보이는 주의 첫날 weekStart와 지금 now의 자동 배치 결과 창 내용이다. 이번 주인지는 지금의 앱 날짜와 설정의 한 주 시작으로 본다. */
    public AutoPlaceDialog(AppData data, LocalDate weekStart, LocalDateTime now) {
        boolean thisWeek = Rules.weekStart(AppDay.of(now), data.getWeekStart()).equals(weekStart);
        head = new JLabel(head(weekStart, thisWeek, AutoPlacer.earliest(now)));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(head, BorderLayout.NORTH);
    }

    /**
     * 위쪽 글(05). 이번 주면 지금을 5분 단위로 올린 때가 09:00 뒤일 때 그때부터, 아니면 그날 09:00부터다. 다른 주는 첫날 09:00부터다. 끝은
     * 주의 마지막 날이다.
     */
    static String head(LocalDate weekStart, boolean thisWeek, LocalDateTime earliest) {
        LocalDateTime start = thisWeek && earliest.toLocalTime().isAfter(LocalTime.of(9, 0)) ? earliest
                : (thisWeek ? earliest.toLocalDate() : weekStart).atTime(9, 0);
        return day(start.toLocalDate()) + " " + start.toLocalTime() + "부터 " + day(weekStart.plusDays(6))
                + "까지, 할 일마다 그 날짜(기간 할 일은 기간) 안의 빈 시간에 놓았어요";
    }

    /** 창 내용. 앱에서 여는 검사가 단추를 찾는다. */
    public JComponent content() {
        return panel;
    }

    private static String day(LocalDate d) {
        return d.getMonthValue() + "월 " + d.getDayOfMonth() + "일";
    }
}
