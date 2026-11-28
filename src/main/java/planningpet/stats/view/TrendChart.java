package planningpet.stats.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JComponent;
import planningpet.common.view.Theme;
import planningpet.stats.model.Bucket;

/**
 * 날짜별 일정 완료 추이(05 통계, D-55). 칸은 주간이면 하루, 월간이면 한 주다.
 * 오늘이 든 칸은 아래 날짜를 알약으로 강조한다. 오늘 뒤의 칸은 세지 않으므로(D-55) 날짜를 흐리게 쓴다.
 */
final class TrendChart extends JComponent {
    private static final int LEFT = 46;
    private static final int RIGHT = 10;
    private static final int TOP = 44;
    private static final int BOTTOM = 44;

    private List<Bucket> buckets = List.of();
    /** 앱 날(06 1번). set 전에는 칸이 없어 읽지 않는다. */
    private LocalDate today;
    private boolean monthly;

    TrendChart() {
        setPreferredSize(new Dimension(320, 200));
        setMinimumSize(new Dimension(200, 150));
    }

    void set(List<Bucket> buckets, LocalDate today, boolean monthly) {
        this.buckets = buckets;
        this.today = today;
        this.monthly = monthly;
        repaint();
    }

    boolean empty() {
        return buckets.stream().allMatch(b -> b.rate().total() == 0);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        StatsArt.smooth(g);
        int w = getWidth();
        int h = getHeight();
        int x0 = LEFT;
        int x1 = w - RIGHT;
        int y0 = TOP;
        int y1 = h - BOTTOM;

        // 왼쪽 백분율 눈금과 아래 바닥선.
        g.setFont(Theme.font(11));
        FontMetrics fm = g.getFontMetrics();
        for (int p = 0; p <= 100; p += 20) {
            int y = yOf(p, y0, y1);
            String s = p + "%";
            g.setColor(Theme.INK_SUB);
            g.drawString(s, x0 - 10 - fm.stringWidth(s), y + fm.getAscent() / 2 - 1);
            if (p > 0) {
                g.setColor(new Color(0xEEF5F8));
                g.drawLine(x0 + 1, y, x1, y);
            }
        }
        g.setColor(Theme.TRACK);
        g.setStroke(new BasicStroke(1.4f));
        g.drawLine(x0, y0 - 6, x0, y1);
        g.drawLine(x0, y1, x1, y1);
        g.dispose();
    }

    private static int yOf(int percent, int y0, int y1) {
        return (int) Math.round(y1 - (y1 - y0) * percent / 100.0);
    }
}
