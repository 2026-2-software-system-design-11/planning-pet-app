package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import planningpet.app.model.AppData;
import planningpet.common.model.AppDay;
import planningpet.common.model.Rules;
import planningpet.common.view.Ui;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Placement;

/**
 * 자동 배치 결과 창(05, UC-11, 프로토타입 AutoPlaceDialog). 보이는 주의 자동 배치 안을 저장하기 전에 보이고 적용을 눌러야 저장한다.
 * 창 내용과 띄우기를 나눈다(docs/porting/auto-place-dialog.md).
 */
public final class AutoPlaceDialog {
    final JButton cancel = new JButton("취소");
    final JButton apply = new JButton("적용");
    final JLabel head;
    final JTable table;
    private final JPanel panel = new JPanel(new BorderLayout(0, 8));
    private final Placement placement;

    /** 보이는 주의 첫날 weekStart와 지금 now의 자동 배치 안(06 18번)을 보인다. 이번 주인지는 지금의 앱 날짜와 설정의 한 주 시작으로 본다. */
    public AutoPlaceDialog(AppData data, LocalDate weekStart, LocalDateTime now) {
        placement = AutoPlacer.place(data.getBook(), weekStart, now);
        boolean thisWeek = Rules.weekStart(AppDay.of(now), data.getWeekStart()).equals(weekStart);
        head = new JLabel(head(weekStart, thisWeek, AutoPlacer.earliest(now)));
        // D-43: 결과 표는 보기만 한다. 칸을 고치거나 열을 옮길 수 없다.
        DefaultTableModel model = new DefaultTableModel(new Object[] {"할 일", "날짜", "시각", "걸리는 시간"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (Placement.Placed x : placement.placed()) {
            int minutes = x.task().getDurationMinutes();
            LocalTime end = x.start().plusMinutes(minutes);
            model.addRow(new Object[] {x.task().getTitle(), day(x.day()),
                    x.start() + " ~ " + (end.equals(LocalTime.MIDNIGHT) ? "24:00" : end), minutes + "분"});
        }
        table = new JTable(model);
        table.getTableHeader().setReorderingAllowed(false);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setPreferredSize(new Dimension(560, 40 + 20 * model.getRowCount()));
        apply.setEnabled(!placement.placed().isEmpty());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(head, BorderLayout.NORTH);
        JPanel middle = new JPanel(new BorderLayout(0, 8));
        middle.add(scroll, BorderLayout.CENTER);
        panel.add(middle, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.add(Ui.flow(cancel, apply), BorderLayout.EAST);
        panel.add(buttons, BorderLayout.SOUTH);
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
