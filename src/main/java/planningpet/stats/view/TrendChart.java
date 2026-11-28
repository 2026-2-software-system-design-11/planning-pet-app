package planningpet.stats.view;

import java.awt.Dimension;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JComponent;
import planningpet.stats.model.Bucket;

/**
 * 날짜별 일정 완료 추이(05 통계, D-55). 칸은 주간이면 하루, 월간이면 한 주다.
 * 오늘이 든 칸은 아래 날짜를 알약으로 강조한다. 오늘 뒤의 칸은 세지 않으므로(D-55) 날짜를 흐리게 쓴다.
 */
final class TrendChart extends JComponent {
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
}
