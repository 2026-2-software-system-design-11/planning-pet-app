package planningpet.stats.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;
import planningpet.stats.model.Rate;

/**
 * 주간과 월간 요약의 상자 하나(05 통계, 디자인 시스템 10절): 위 띠(이번 주나 이번 달), 아래 왼쪽 달성률,
 * 오른쪽 얻은 포인트. 띠 높이와 글은 테스트가 보도록 static으로 뺐다(docs/porting/stats-screen.md S9g).
 */
final class SummaryBox extends JComponent {
    /** 이번 달 띠. 프로토타입이 StatsScreen.MONTH_BAND에 둔 값 그대로이고 쓰는 곳이 이 상자뿐이다. */
    static final Color MONTH_BAND = new Color(0xE4EEFC);
    private final boolean monthly;
    private String name = "";
    private String range = "";
    private Rate rate = new Rate(0, 0);
    private int points;

    SummaryBox(boolean monthly) {
        this.monthly = monthly;
    }

    /** 띠 이름("이번 주"), 기간 글("(11/16 ~ 11/22)"), 그 기간의 달성률과 얻은 포인트. StatsScreen이 넣는다(S9i). */
    void set(String name, String range, Rate rate, int points) {
        this.name = name;
        this.range = range;
        this.rate = rate;
        this.points = points;
        repaint();
    }

    /** 위 띠 높이. 상자 안 높이 h의 3분의 1이고 42를 넘지 않는다. */
    static int bandHeight(int h) {
        return Math.min(42, h / 3);
    }

    /** 셀 일정이 없을 때의 빈 글. 왼쪽 반 폭 half에서 16을 뺀 데 들면 한 줄, 아니면 두 줄이다. */
    static String[] noneLines(FontMetrics fm, int half) {
        return fm.stringWidth(StatsArt.NONE) <= half - 16 ? new String[] {StatsArt.NONE} : new String[] {"아직 셀 일정이", "없어요"};
    }

    /** 얻은 포인트 글. 천 단위 쉼표는 운영체제 지역 설정을 따른다(프로토타입 그대로). */
    static String pointText(int points) {
        return String.format("+%,dP", points);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        int w = getWidth() - 4;
        int h = getHeight() - 6;
        int r = Theme.CARD_RADIUS;
        Card.shadow(g, 2, 1, w, h, r);
        g.setColor(Color.WHITE);
        g.fillRoundRect(2, 1, w, h, r, r);
        g.setColor(Theme.CARD_EDGE);
        g.drawRoundRect(2, 1, w - 1, h - 1, r, r);
        int bandH = bandHeight(h);
        band(g, w, bandH);
        body(g, w, h, bandH);
        g.dispose();
    }

    /** 위 띠: 달력, 굵은 이름, 기간 글을 한 덩이로 가로 가운데에 둔다. */
    private void band(Graphics2D g, int w, int bandH) {
        g.setColor(monthly ? MONTH_BAND : Theme.MINT_PALE);
        g.fill(new RoundRectangle2D.Double(9, 8, w - 14, bandH, 14, 14));
        // 좁은 띠(O2, 05와 06이 정하지 않음, 페르소나 투표 전 잠정, 프로토타입과 일부러 다름): 덩이 양옆에 띄어쓰기
        // 한 칸씩 남지 않으면 달력을 빼고, 그래도 남지 않으면 두 글을 한 단계 작게 한다. 계획 달성률 줄과 같은 꼴이다.
        int room = w - 14 - 2 * g.getFontMetrics(Theme.bold(15)).stringWidth(" ");
        boolean icon = bandText(g, true, 0) <= room;
        int down = icon || bandText(g, false, 0) <= room ? 0 : 1;
        FontMetrics fm = g.getFontMetrics(Theme.bold(15 - down));
        int x = 2 + (w - bandText(g, icon, down)) / 2;
        int base = 8 + (bandH + fm.getAscent() - fm.getDescent()) / 2;
        if (icon) {
            Icons.draw(g, Icons.Kind.CALENDAR, x, 8 + (bandH - 22) / 2, 22, monthly ? Theme.SATURDAY : Theme.ICON);
            x += 30;
        }
        g.setFont(Theme.bold(15 - down));
        g.setColor(Theme.INK);
        g.drawString(name + " ", x, base);
        x += fm.stringWidth(name + " ");
        g.setFont(Theme.font(14 - down));
        g.setColor(monthly ? Theme.INK : Theme.TASK_TEXT);
        g.drawString(range, x, base);
    }

    /** 띠 글 덩이 폭. icon이면 달력 22와 사이 8을 더하고, 글은 down 단계 작게 잰다. */
    private int bandText(Graphics2D g, boolean icon, int down) {
        return (icon ? 30 : 0) + g.getFontMetrics(Theme.bold(15 - down)).stringWidth(name + " ")
                + g.getFontMetrics(Theme.font(14 - down)).stringWidth(range);
    }

    /** 아래 몸: 가운데 세로 선, 왼쪽 반의 달성률이나 빈 글, 오른쪽 반의 동전과 얻은 포인트. */
    private void body(Graphics2D g, int w, int h, int bandH) {
        int top = 8 + bandH;
        int bodyH = h - top;
        int half = w / 2;
        int cy = top + bodyH / 2;
        g.setColor(Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(1.4f));
        g.drawLine(2 + half, cy - bodyH / 4, 2 + half, cy + bodyH / 4);
        if (rate.total() == 0) {
            g.setFont(Theme.font(12));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.INK_SUB);
            String[] lines = noneLines(fm, half);
            int ly = cy - (lines.length - 1) * fm.getHeight() / 2 + fm.getAscent() / 2;
            for (String line : lines) {
                g.drawString(line, 2 + (half - fm.stringWidth(line)) / 2, ly);
                ly += fm.getHeight();
            }
        } else {
            g.setFont(Theme.heavy(30));
            FontMetrics fm = g.getFontMetrics();
            String pct = Donut.percent(rate);
            g.setColor(Theme.INK);
            g.drawString(pct, 2 + (half - fm.stringWidth(pct)) / 2, cy + 4);
            g.setFont(Theme.font(14));
            FontMetrics fs = g.getFontMetrics();
            String count = Donut.count(rate);
            g.setColor(Theme.INK_SUB);
            g.drawString(count, 2 + (half - fs.stringWidth(count)) / 2, cy + 4 + fs.getHeight() + 2);
        }
        int coin = 30;
        int rx = 2 + half;
        Icons.draw(g, Icons.Kind.COIN, rx + (half - coin) / 2, cy - coin - 2, coin, Theme.COIN);
        // 좁은 오른쪽 반(O2, 05와 06이 정하지 않음, 페르소나 투표 전 잠정, 프로토타입과 일부러 다름): 글 양옆에 띄어쓰기
        // 한 칸씩 남지 않으면 한 단계씩 작게 하고 16에서 멈춘다. 수는 "…"로 자르면 읽을 수 없다.
        String p = pointText(points);
        FontMetrics fp = g.getFontMetrics(Theme.heavy(22));
        while (fp.getFont().getSize() > 16 && fp.stringWidth(p) + 2 * fp.stringWidth(" ") > half) {
            fp = g.getFontMetrics(Theme.heavy(fp.getFont().getSize() - 1));
        }
        g.setFont(fp.getFont());
        g.setColor(Theme.INK);
        g.drawString(p, rx + (half - fp.stringWidth(p)) / 2, cy + fp.getAscent() - 2);
    }
}
