package planningpet.home.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;
import planningpet.home.controller.HomeController;
import planningpet.home.model.HomeEvents;
import planningpet.home.model.HomeEvents.Via;
import planningpet.schedule.model.CalendarCell;

/**
 * 홈 달력(05 홈 "달력", UC-09). 한 주는 설정의 한 주 시작(처음은 월요일)부터 7일이다(D-91). 제목 줄 왼쪽에 달 제목, 오른쪽에
 * "오늘" 버튼과 이전 달, 다음 달 꺾쇠가 있다(D-60). 날짜 칸은 그날 일의 수와 마감 점을 보인다(D-86, 06 26번).
 * 날짜 칸을 누르면 그날을 고른다(UC-09, docs/porting/home.md S3f~S3h).
 */
public final class CalendarPanel extends JPanel {
    private static final String DAYS = "일월화수목금토";
    private final AppData data;
    private final Consumer<LocalDate> onPick;
    /** 날짜 칸. 그달의 주 수만큼 줄이 있다. */
    final JPanel grid = new JPanel(new GridLayout(0, 7, 2, 2));
    /** 요일 줄. 한 주 시작(D-91)이 바뀌면 다시 놓는다. */
    final JPanel week = new JPanel(new GridLayout(1, 7, 2, 0));
    final JLabel title = new JLabel();
    final CircleButton prev = new CircleButton(Icons.Kind.LEFT, 32, "이전 달", false);
    final CircleButton next = new CircleButton(Icons.Kind.RIGHT, 32, "다음 달", false);
    /** D-60: 오늘이 든 달로 옮기고 오늘을 고른다. 이미 그렇다면 흐리다. */
    final JButton today = new JButton("오늘");
    private DayOfWeek shownStart;
    private YearMonth month;
    private LocalDate selected;
    /** 알림을 받은 때의 앱 날짜. 처음은 만들 때의 앱 날짜다(T-DAYW-4). */
    private LocalDate noticed;

    /**
     * 홈 화면의 달력. 누른 날을 home.pick에 넘기고(07 seq-uc09), 고른 날을 app.setHomeDay로 잇고(D-106), 데이터 변경 알림마다
     * 다시 그린다. 앱 날짜가 바뀌면 고른 날을 옮긴다(docs/porting/home.md S3h).
     */
    public CalendarPanel(AppData data, HomeController home, AppController app) {
        this(data, home::pick);
        app.setHomeDay(this::selected);
        data.onChange(this::changed);
    }

    /** onPick은 날짜 칸이나 "오늘" 버튼을 누르면 고른 날을 받는다. 검사가 쓴다. */
    public CalendarPanel(AppData data, Consumer<LocalDate> onPick) {
        super(new BorderLayout(0, 4));
        this.data = data;
        this.onPick = onPick;
        this.selected = data.today();
        this.noticed = selected;
        this.month = YearMonth.from(selected);
        prev.addActionListener(e -> press(-1));
        next.addActionListener(e -> press(1));
        today.setFont(Theme.bold(12));
        today.setBorder(BorderFactory.createEmptyBorder(5, 10, 6, 10));
        today.addActionListener(e -> {
            pick(data.today());
            picked(Via.TODAY);
        });
        title.setIcon(Icons.icon(Icons.Kind.CALENDAR, 18, Theme.ICON));
        title.setIconTextGap(7);
        title.setFont(Theme.heavy(17));
        JPanel arrows = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        arrows.add(today);
        arrows.add(prev);
        arrows.add(next);
        JPanel head = new JPanel(new BorderLayout());
        head.add(title, BorderLayout.CENTER);
        head.add(arrows, BorderLayout.EAST);
        head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(0, 0, 8, 0)));
        JPanel top = new JPanel(new BorderLayout());
        top.add(head, BorderLayout.NORTH);
        top.add(week, BorderLayout.SOUTH);
        weekRow();
        add(top, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
    }

    /** 고른 날. 처음은 오늘이다. */
    public LocalDate selected() {
        return selected;
    }

    /** date와 그 달로 옮기고 받은 함수에 넘긴다. "오늘" 버튼과 일정 시작 알림 누르기(seq-uc13)가 부른다. */
    public void pick(LocalDate date) {
        selected = date;
        month = YearMonth.from(date);
        onPick.accept(date);
    }

    /** 데이터 변경 알림. 앱 날짜가 바뀌었고 옛 오늘을 고르고 있었으면 새 오늘과 그 달로 옮긴 뒤(06 23번, T-DAYW-4) 다시 그린다. */
    private void changed() {
        LocalDate today = data.today();
        if (!today.equals(noticed) && noticed.equals(selected)) {
            selected = today;
            month = YearMonth.from(today);
        }
        noticed = today;
        refresh();
    }

    /** 보이는 달을 months만큼 옮긴다. 고른 날은 그대로다(05 입력 항목 2). */
    private void move(int months) {
        month = month.plusMonths(months);
        refresh();
    }

    /** 날짜 칸을 누르면 그날을 고르고 받은 함수에 넘긴다. 다시 그리기는 그 뒤의 알림이 한다(프로토타입과 같다). */
    private void choose(LocalDate date) {
        selected = date;
        onPick.accept(date);
        picked(Via.CELL);
    }

    private void picked(Via via) {
        data.usage().record(() -> HomeEvents.datePicked(via, ChronoUnit.DAYS.between(data.today(), selected)));
    }

    private void press(int months) {
        move(months);
        data.usage().record(() -> HomeEvents.monthMoved(months));
    }

    /** 요일 줄을 한 주 시작부터 놓는다(D-91). */
    private void weekRow() {
        if (data.getWeekStart() == shownStart) {
            return;
        }
        shownStart = data.getWeekStart();
        week.removeAll();
        for (int i = 0; i < 7; i++) {
            int dow = shownStart.plus(i).getValue() % 7;
            JLabel day = new JLabel(String.valueOf(DAYS.charAt(dow)), SwingConstants.CENTER);
            day.setForeground(dow == 0 ? Theme.SUNDAY : dow == 6 ? Theme.SATURDAY : Theme.INK_SUB);
            day.setFont(Theme.bold(13));
            day.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
            week.add(day);
        }
        week.revalidate();
    }

    /** 요일 줄의 글(첫 요일부터). */
    public String weekText() {
        StringBuilder b = new StringBuilder();
        for (java.awt.Component c : week.getComponents()) {
            b.append(((JLabel) c).getText());
        }
        return b.toString();
    }

    /** 한 주 시작, 고정 일정 설정, 일정이 바뀌면 부른다. 보이는 달의 칸을 다시 놓는다. 다른 달 자리는 빈 칸이다. */
    public void refresh() {
        weekRow();
        title.setText(month.getYear() + "년 " + month.getMonthValue() + "월");
        LocalDate today = data.today();
        boolean atToday = month.equals(YearMonth.from(today)) && today.equals(selected);
        this.today.setEnabled(!atToday);
        this.today.setToolTipText(atToday ? "오늘을 보고 있어요" : null);
        grid.removeAll();
        int offset = Math.floorMod(month.atDay(1).getDayOfWeek().getValue() - data.getWeekStart().getValue(), 7);
        int cells = (offset + month.lengthOfMonth() + 6) / 7 * 7;
        for (int cell = 0; cell < cells; cell++) {
            int day = cell - offset + 1;
            if (day < 1 || day > month.lengthOfMonth()) {
                grid.add(new JLabel());
                continue;
            }
            LocalDate date = month.atDay(day);
            grid.add(new DayCell(date, CalendarCell.preview(data.getBook(), date, data.isCalendarFixed()), date.equals(today),
                    date.equals(selected), this::choose));
        }
        grid.revalidate();
        grid.repaint();
    }
}
