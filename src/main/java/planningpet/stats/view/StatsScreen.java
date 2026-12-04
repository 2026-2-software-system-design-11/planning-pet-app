package planningpet.stats.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import planningpet.app.model.AppData;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Theme;
import planningpet.stats.model.Period;
import planningpet.stats.model.Rate;
import planningpet.stats.model.Stats;
import planningpet.stats.model.StatsEvents;
import planningpet.stats.model.StatsEvents.Action;

/**
 * 통계(05 통계, UC-24, D-55). 배치는 2026-11-23 통계 예시를 따른다(디자인 시스템 10절). 위 줄은 계획 달성률과 날짜별 일정 완료 추이,
 * 아래 줄은 일정 유형별 달성률(D-54)과 주간과 월간 요약이다. 값 채우기와 기간은 docs/porting/stats-screen.md S9i, 머리 오른쪽은 S9j다.
 */
public final class StatsScreen extends JPanel {
    /** 제목 옆 "?"의 설명. 계획 달성률은 05 통계 글, 나머지는 프로토타입 글 그대로다. */
    static final String HELP_RATE = "끝낸 수 / 셀 일정 수예요. 셀 일정은 고른 기간 안에서 오늘까지인 날의 할 일과 고정 일정이고, 앞날의 일정은 세지 않아요.";
    static final String HELP_TREND = "주간이면 날마다, 월간이면 주마다 끝낸 수(막대)와 달성률(선)이에요. 오늘 뒤의 날은 세지 않아요.";
    static final String HELP_KIND = "셀 일정이 있는 유형만 보여요. 유형마다 끝낸 수 / 셀 일정 수예요.";
    static final String HELP_SUM = "이번 주(설정의 한 주 시작 요일부터 7일)와 이번 달의 달성률, 그 기간에 얻은 포인트(완료 보상과 출석)예요.";

    private final AppData data;
    private final Stats stats;
    private Period period;
    final Donut donut = new Donut();
    final StatRow doneRow = new StatRow(StatRow.DONE, "완료한 일정");
    final StatRow leftRow = new StatRow(StatRow.LEFT, "미완료 일정");
    final StatRow totalRow = new StatRow(StatRow.TOTAL, "총 일정");
    /** 계획 달성률 카드 몸. 데이터 판("data")과 빈 글 판("empty")을 바꾼다. */
    final CardLayout rateCards = new CardLayout();
    final JPanel rateBody = new JPanel(rateCards);
    final JPanel rateData = rateData();
    final JLabel rateEmpty = empty();
    final TrendChart trend = new TrendChart();
    final KindBars kinds = new KindBars();
    final SummaryBox weekBox = new SummaryBox(false);
    final SummaryBox monthBox = new SummaryBox(true);
    final Card rateCard = rateCard();
    final Card trendCard = trendCard();
    final Card kindCard = kindCard();
    final Card summaryCard = summaryCard();
    /** 머리 오른쪽의 주간과 월간 단추, 꺾쇠 단추 둘, 기간 글 칸(D-47). 눌림과 글은 refresh가 맞춘다. */
    final JToggleButton weekButton = new JToggleButton("주간");
    final JToggleButton monthButton = new JToggleButton("월간");
    final JButton prevButton = new JButton();
    final JButton nextButton = new JButton();
    final JLabel periodLabel = new JLabel("", SwingConstants.CENTER);
    private final JComponent head = head();

    /** 처음 기간은 이번 주다(05 통계, D-55). 값은 처음 보일 때 refresh가 채운다. */
    public StatsScreen(AppData data) {
        super(new GridBagLayout());
        this.data = data;
        this.stats = new Stats(data);
        this.period = Period.week(data.today(), data.getWeekStart());
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 12));
        trend.onHover = () -> data.usage().record(StatsEvents::chartHovered);
        place(rateCard, 0, 0, 0.44, 0.55);
        place(trendCard, 1, 0, 0.56, 0.55);
        place(kindCard, 0, 1, 0.44, 0.45);
        place(summaryCard, 1, 1, 0.56, 0.45);
    }

    /** 화면 머리 오른쪽(D-47). S9k의 Main.open이 AppWindow.addScreen의 right로 넘긴다. */
    public JComponent headControls() {
        return head;
    }

    /** 통계 화면일 때 창 바탕의 사이드바 아래에 그릴 자는 고양이(05 통계). Main.open이 AppWindow.backdrop으로 넘긴다. */
    public static BufferedImage sleepingCat() {
        return StatsArt.SLEEP_CAT;
    }

    /** 지금 고른 기간. */
    public Period period() {
        return period;
    }

    /**
     * 메뉴의 통계를 누를 때마다 주간 이번 주로 돌아간다. O1 잠정 (b)이고 05, 06이 정하지 않음, 페르소나 투표 전 잠정이다. 프로토타입은
     * 마지막에 본 기간을 남겨 프로토타입과 일부러 다름이다(docs/porting/stats-screen.md E-SPER-7). S9k의 Main.open이 메뉴에 건다.
     */
    public void shown() {
        period = Period.week(data.today(), data.getWeekStart());
        refresh();
    }

    /** 주간(false)이나 월간(true)으로 바꾼다. 오늘이 든 기간이면 오늘을, 아니면 지금 기간의 첫날을 기준으로 잡는다. */
    public void setMonthly(boolean monthly) {
        if (monthly != period.monthly()) {
            LocalDate base = period.contains(data.today()) ? data.today() : period.from();
            period = monthly ? Period.month(base) : Period.week(base, data.getWeekStart());
        }
        refresh();
    }

    /** 앞(-1)이나 뒤(+1) 기간으로 옮긴다. */
    public void step(int delta) {
        period = period.step(delta);
        refresh();
    }

    /** 누름 하나에 한 건이다. 이미 고른 주간이나 월간을 다시 누르면 기간은 그대로다(docs/data/events-f.md). */
    private void press(Action action, Runnable change) {
        change.run();
        data.usage().record(() -> StatsEvents.periodChanged(action, period, data.today(), data.getWeekStart()));
    }

    /** 고른 기간의 값을 카드 넷에 넣는다. 요약 둘은 고른 기간과 관계없이 이번 주와 이번 달이다(06 29번). */
    public void refresh() {
        LocalDate today = data.today();
        if (!period.monthly() && period.from().getDayOfWeek() != data.getWeekStart()) {
            // D-91: 한 주 시작을 바꾸면 보던 주의 첫날이 든 새 주로 바꾼다(06 29번 끝 줄).
            period = Period.week(period.from(), data.getWeekStart());
        }
        weekButton.setSelected(!period.monthly());
        monthButton.setSelected(period.monthly());
        periodLabel.setText(periodText(period));
        periodLabel.getAccessibleContext().setAccessibleName("기간 " + periodText(period));
        Rate rate = stats.rate(period);
        donut.set(rate);
        doneRow.value = rate.done() + "개";
        leftRow.value = (rate.total() - rate.done()) + "개";
        totalRow.value = rate.total() + "개";
        rateCards.show(rateBody, rate.total() == 0 ? "empty" : "data");
        trend.set(stats.trend(period), today, period.monthly());
        kinds.set(stats.byCategory(period));
        Period week = Period.week(today, data.getWeekStart());
        Period month = Period.month(today);
        weekBox.set("이번 주", "(" + md(week.from()) + " ~ " + md(week.to()) + ")", stats.rate(week), stats.points(week));
        monthBox.set("이번 달", "(" + month.from().getYear() + "년 " + month.from().getMonthValue() + "월)",
                stats.rate(month), stats.points(month));
        revalidate();
        repaint();
        head.repaint();
    }

    /** 기간 글. 월간 "2026년 11월", 주간 "11/16 ~ 11/22". */
    static String periodText(Period p) {
        return p.monthly() ? p.from().getYear() + "년 " + p.from().getMonthValue() + "월" : md(p.from()) + " ~ " + md(p.to());
    }

    /** 날짜 글 "11/16". */
    static String md(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth();
    }

    private void place(JComponent c, int x, int y, double wx, double wy) {
        GridBagConstraints k = new GridBagConstraints();
        k.gridx = x;
        k.gridy = y;
        k.weightx = wx;
        k.weighty = wy;
        k.fill = GridBagConstraints.BOTH;
        int g = Theme.GAP;
        k.insets = new Insets(y == 0 ? 0 : g / 2, x == 0 ? 0 : g / 2, y == 0 ? g / 2 : 0, x == 0 ? g / 2 : 0);
        c.setPreferredSize(new Dimension(100, 100));
        c.setMinimumSize(new Dimension(100, 100));
        add(c, k);
    }

    /** 머리 오른쪽 줄. 2030 대시보드 스타일: 깔끔한 주간/월간 전환과 기간 이동 바. */
    private JComponent head() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        row.add(modes());
        row.add(nav());
        return row;
    }

    /** 내다보는 고양이. 높이 64에 그림 비율의 폭이고 그림을 상자 아래에 붙인다. */
    private static JComponent peek() {
        BufferedImage cat = StatsArt.PEEK_CAT;
        JComponent c = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                Images.fitBottom(g, cat, 0, 0, getWidth(), getHeight());
                g.dispose();
            }
        };
        c.setPreferredSize(new Dimension(64 * cat.getWidth() / cat.getHeight(), 64));
        return c;
    }

    /** 주간과 월간 단추의 흰 알약 판. 하나만 눌린다. */
    private JPanel modes() {
        ButtonGroup group = new ButtonGroup();
        JPanel p = new Plate(new FlowLayout(FlowLayout.CENTER, 2, 0));
        for (JToggleButton b : new JToggleButton[] {weekButton, monthButton}) {
            b.setFont(Theme.bold(13));
            b.setIcon(Icons.icon(Icons.Kind.CALENDAR, 15, Theme.ICON));
            b.setSelectedIcon(Icons.icon(Icons.Kind.CALENDAR, 15, Theme.ON_PRIMARY));
            b.setIconTextGap(6);
            b.setBorder(BorderFactory.createEmptyBorder(6, 12, 7, 14));
            group.add(b);
            p.add(b);
        }
        weekButton.setToolTipText("한 주씩 봐요. 한 주는 설정의 한 주 시작 요일부터예요");
        monthButton.setToolTipText("한 달씩 봐요");
        weekButton.addActionListener(e -> press(Action.WEEK, () -> setMonthly(false)));
        monthButton.addActionListener(e -> press(Action.MONTH, () -> setMonthly(true)));
        return p;
    }

    /** 기간 옮기기의 흰 알약 판: 꺾쇠, 기간 글, 꺾쇠. 글 칸 폭은 넓은 기간 글에 맞춰 고정이다. */
    private JPanel nav() {
        JPanel p = new Plate(new BorderLayout(2, 0));
        arrow(prevButton, StatsArt.Kind.LEFT, "이전 기간");
        arrow(nextButton, StatsArt.Kind.RIGHT, "다음 기간");
        prevButton.addActionListener(e -> press(Action.PREV, () -> step(-1)));
        nextButton.addActionListener(e -> press(Action.NEXT, () -> step(1)));
        periodLabel.setFont(Theme.heavy(17));
        periodLabel.setForeground(Theme.INK);
        FontMetrics fm = periodLabel.getFontMetrics(periodLabel.getFont());
        int w = Math.max(fm.stringWidth("2026년 12월"), fm.stringWidth("12/21 ~ 12/27")) + 20;
        periodLabel.setPreferredSize(new Dimension(w, 38));
        p.add(prevButton, BorderLayout.WEST);
        p.add(periodLabel, BorderLayout.CENTER);
        p.add(nextButton, BorderLayout.EAST);
        return p;
    }

    private static void arrow(JButton b, StatsArt.Kind kind, String name) {
        b.setIcon(StatsArt.icon(kind, 18, Theme.ICON));
        b.setBorder(BorderFactory.createEmptyBorder(8, 9, 11, 9));
        b.setToolTipText(name);
        b.getAccessibleContext().setAccessibleName(name);
    }

    /** 흰 알약 판(그림자, 흰 알파 235, 테두리 CARD_EDGE). common.view.Pill은 누르는 알약 단추라 이름을 달리했다. */
    private static final class Plate extends JPanel {
        Plate(LayoutManager layout) {
            super(layout);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(4, 5, 6, 5));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 4;
            int h = getHeight() - 5;
            int arc = Math.min(h, 2 * Theme.BUTTON_RADIUS + 4);
            Card.shadow(g, 2, 1, w, h, arc);
            g.setColor(Theme.CARD_TOP);
            g.fillRoundRect(2, 1, w, h, arc, arc);
            g.setColor(Theme.CARD_EDGE);
            g.drawRoundRect(2, 1, w - 1, h - 1, arc, arc);
            g.dispose();
        }
    }

    /** 카드 제목 줄: 간결한 아이콘과 굵은 17 제목, "?" 도움말(발자국 장식 제거). */
    private static JPanel title(Icon icon, String text, String help) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        JLabel label = new JLabel(text, icon, SwingConstants.LEFT);
        label.setIconTextGap(8);
        label.setFont(Theme.heavy(17));
        JLabel q = new JLabel(StatsArt.icon(StatsArt.Kind.HELP, 16, Theme.ICON));
        q.setToolTipText("<html><div style='width:250px'>" + help + "</div></html>");
        q.getAccessibleContext().setAccessibleName(text + " 설명");
        q.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        left.add(label);
        left.add(q);
        row.add(left, BorderLayout.WEST);
        return row;
    }

    /** 카드 오른쪽 위의 발자국 장식(46x34). */
    private static JComponent paws() {
        JComponent c = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                StatsArt.paws((Graphics2D) graphics, getWidth() - 42, 0);
            }
        };
        c.setPreferredSize(new Dimension(46, 34));
        return c;
    }

    private static Card card() {
        Card c = new Card(new BorderLayout(0, 10));
        c.setBorder(BorderFactory.createEmptyBorder(14, 18, 18, 16));
        return c;
    }

    private static Icon art(StatsArt.Kind kind) {
        return StatsArt.icon(kind, 30, Theme.ICON);
    }

    private Card rateCard() {
        Card c = card();
        c.add(title(art(StatsArt.Kind.TARGET), "계획 달성률", HELP_RATE), BorderLayout.NORTH);
        rateBody.add(rateData, "data");
        rateBody.add(rateEmpty, "empty");
        c.add(rateBody, BorderLayout.CENTER);
        return c;
    }

    /** 왼쪽은 높이에 맞춘 정사각형 도넛, 오른쪽은 남은 폭의 세 줄을 세로 가운데에 둔다. */
    private JPanel rateData() {
        JPanel rows = new JPanel(new GridLayout(3, 1, 0, 10));
        rows.add(doneRow);
        rows.add(leftRow);
        rows.add(totalRow);
        JPanel data = new JPanel(null) {
            @Override
            public void doLayout() {
                int w = getWidth();
                int h = getHeight();
                int s = Math.max(100, Math.min(h, (int) (w * 0.5)));
                donut.setBounds(0, (h - s) / 2, s, s);
                int rh = Math.min(rows.getPreferredSize().height, h);
                rows.setBounds(s + 10, (h - rh) / 2, Math.max(0, w - s - 10), rh);
            }
        };
        data.add(donut);
        data.add(rows);
        return data;
    }

    private Card trendCard() {
        Card c = card();
        c.add(title(Icons.icon(Icons.Kind.CALENDAR, 30, Theme.ICON), "날짜별 일정 완료 추이", HELP_TREND),
                BorderLayout.NORTH);
        c.add(trend, BorderLayout.CENTER);
        return c;
    }

    private Card kindCard() {
        Card c = card();
        c.add(title(art(StatsArt.Kind.PIE), "일정 유형별 달성률", HELP_KIND), BorderLayout.NORTH);
        c.add(kinds, BorderLayout.CENTER);
        return c;
    }

    private Card summaryCard() {
        Card c = card();
        c.add(title(art(StatsArt.Kind.SWAP), "주간과 월간 요약", HELP_SUM), BorderLayout.NORTH);
        JPanel two = new JPanel(new GridLayout(1, 2, 14, 0));
        two.add(weekBox);
        two.add(monthBox);
        c.add(two, BorderLayout.CENTER);
        return c;
    }

    /** 셀 일정이 없을 때 카드 자리의 글(디자인 시스템 10절 빈 상태). */
    private static JLabel empty() {
        JLabel l = new JLabel(StatsArt.NONE, SwingConstants.CENTER);
        l.setFont(Theme.font(14));
        l.setForeground(Theme.INK_SUB);
        return l;
    }
}
