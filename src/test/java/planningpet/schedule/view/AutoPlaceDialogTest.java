package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Dimension;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.model.Apps;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;

/** 자동 배치 결과 창. 번호는 docs/porting/auto-place-dialog.md 2절이다. 주는 11-16(월)부터이고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class AutoPlaceDialogTest {
    private static final String TAIL = "까지, 할 일마다 그 날짜(기간 할 일은 기간) 안의 빈 시간에 놓았어요";

    /** now에 일정 have가 있는 앱에서 weekStart 주의 결과 창을 만든다. */
    private static AutoPlaceDialog open(String now, LocalDate weekStart, Task... have) {
        return new AutoPlaceDialog(Apps.data(now, have), weekStart, LocalDateTime.parse(now));
    }

    private static List<List<Object>> rows(AutoPlaceDialog a) {
        TableModel m = a.table.getModel();
        return IntStream.range(0, m.getRowCount()).mapToObj(r -> IntStream.range(0, 4).mapToObj(c -> m.getValueAt(r, c)).toList()).toList();
    }

    /** 11-18의 30분 할 일 n개. */
    private static Task[] chores(int n) {
        return IntStream.range(0, n).mapToObj(i -> task("일" + i, d(18)).task()).toArray(Task[]::new);
    }

    /** 이번 주 10:02는 10:05부터, 07:00은 그날 09:00부터, 다른 주는 첫날 09:00부터다. 끝은 주의 마지막 날이다(E-APD-1). */
    @Test
    void eApd1Head() {
        assertEquals(List.of("11월 18일 10:05부터 11월 22일" + TAIL, "11월 18일 09:00부터 11월 22일" + TAIL, "11월 23일 09:00부터 11월 29일" + TAIL),
                Stream.of(open("2026-11-18T10:02", d(16)), open("2026-11-18T07:00", d(16)), open("2026-11-18T10:02", d(23)))
                        .map(a -> a.head.getText()).toList());
    }

    /** 표 글과 끝이 자정인 "24:00"(E-APD-2). 칸을 고칠 수 없고 열을 옮길 수 없고 표 크기는 560 x (40 + 20 x 줄 수)다(E-APD-3). */
    @Test
    void eApd2Table() {
        Task job = task("알바", d(19)).kind(Kind.FIXED).at("09:00").minutes(720).task();
        Task night = task("야간", d(19)).kind(Kind.FIXED).at("21:00").minutes(120).task();
        AutoPlaceDialog a = open("2026-11-18T10:00", d(16), task("빨래", d(18)).task(), job, night, task("일기", d(19)).minutes(60).task());
        assertEquals(List.of(List.of("빨래", "11월 18일", "10:00 ~ 10:30", "30분"), List.of("일기", "11월 19일", "23:00 ~ 24:00", "60분")), rows(a));
        assertFalse(a.table.isCellEditable(0, 0) || a.table.isCellEditable(1, 3) || a.table.getTableHeader().getReorderingAllowed());
        assertEquals(List.of(new Dimension(560, 40), new Dimension(560, 60), new Dimension(560, 140)), Stream.of(0, 1, 5)
                .map(n -> SwingUtilities.getAncestorOfClass(JScrollPane.class, open("2026-11-18T10:00", d(16), chores(n)).table).getPreferredSize())
                .toList());
    }

    /** 놓은 일이 없으면 적용이 흐리다. 단추는 취소, 적용 순이다(E-APD-4). */
    @Test
    void eApd4ApplyDim() {
        AutoPlaceDialog none = open("2026-11-18T23:50", d(16), task("빨래", d(18)).task());
        AutoPlaceDialog one = open("2026-11-18T10:00", d(16), task("빨래", d(18)).task());
        assertEquals(List.of(false, true), List.of(none.apply.isEnabled(), one.apply.isEnabled()));
        assertEquals(List.of(one.cancel, one.apply), List.of(one.apply.getParent().getComponents()));
    }

    /** 놓지 못한 일이 없으면 칸이 없다. 있으면 굵은 13 제목, 꺾쇠를 글자로 둔 굵은 제목과 날짜 글, 빨간 까닭, 흐린 안내다(E-APD-5). */
    @Test
    void eApd5Unplaced() {
        assertNull(open("2026-11-18T10:00", d(16), task("빨래", d(18)).task()).missed);
        List<JLabel> box = Arrays.stream(open("2026-11-18T23:50", d(16), task("<빨래&개기>", d(18)).task()).missed.getComponents())
                .map(c -> (JLabel) c).toList();
        assertEquals(List.of("놓지 못한 일", "<html><div style='width:520px'><b>&lt;빨래&amp;개기&gt;</b> 날짜 11/18(수)<br>"
                + "<font color='#E55C64'>그날 빈 시간이 모자라요</font></div></html>", "다른 일을 옮기거나, 걸리는 시간을 나누거나, 시각을 정해 보세요"),
                box.stream().map(JLabel::getText).toList());
        assertEquals(List.of(Theme.bold(13), Theme.INK_DIM), List.of(box.get(0).getFont(), box.get(2).getForeground()));
    }
}
