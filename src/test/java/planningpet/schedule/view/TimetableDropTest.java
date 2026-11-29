package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import javax.swing.JViewport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Task;

/**
 * 놓은 뒤 글 상자 자리. 번호는 docs/porting/drag.md C2e 2절(E-TDRAG-5는 TimetableDragTest). 앱 창 1000x680의 일정관리 화면은
 * 804 x 564라 시간표는 486 x 1232(날 칸 폭 62), 보이는 칸은 높이 428이다. 앱처럼 Theme을 건다. 놓기는 C2b라 놓인 자리의 일정과
 * 결과 글을 넘겨 본다.
 */
@ExtendWith(ThemeOn.class)
class TimetableDropTest {
    private static final int H = TimetablePanel.HOUR * TimetablePanel.HOURS;
    /** 맨 아래로 굴린 보이는 칸의 맨 위. */
    private static final int BOTTOM = H - 428;
    private static final String PULLED = "다음 날 04:00까지 끝나야 해서 16:00에 놓았어요";
    private AppData data;
    private ScheduleScreen screen;
    private TimetablePanel panel;
    private JViewport view;

    private TimetablePanel open(String now, int y, Task... tasks) {
        return open(Apps.data(now, tasks), now, y);
    }

    /** 앱 시각 now의 앱 데이터 d로 일정관리 화면을 804 x 564로 배치하고 시간표 맨 위를 y에 둔다. */
    private TimetablePanel open(AppData d, String now, int y) {
        data = d;
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        screen = new ScheduleScreen(data, app, new RewardController(data, app), Apps.clock(now));
        Snap.layOut(screen, 804, 564);
        screen.refresh();
        Snap.layOut(screen, 804, 564);
        panel = screen.table;
        view = screen.scroll.getViewport();
        view.setViewPosition(new Point(0, y));
        return panel;
    }

    /** t를 놓은 결과 글 text와 되돌리기로 글 상자를 열고 상자 자리를 돌려준다. */
    private Rectangle drop(Task t, String text) {
        panel.dropped(text, () -> { }, t, new Point(0, 0));
        return panel.note.getBounds();
    }

    /** 글 상자가 블록 b를 덮지 않고 시간표 폭과 보이는 칸 안에 든다. */
    private void inside(Rectangle note, Rectangle b) {
        assertFalse(note.intersects(b), note + " " + b);
        assertTrue(new Rectangle(0, 0, 486, H).contains(note) && panel.getVisibleRect().contains(note), note.toString());
    }

    /** 금 칸 14:00, 수 칸의 보이는 아래 끝 바로 위(22:30, 되돌리기는 C2b라 다시 놓는다), 다음 주로 옮김, 맨 아래로 굴린 채 목 칸의 긴 일. */
    @Test
    void tEdit40NoteBesideBlock() {
        Task t = task("과제", d(20)).at("14:00").task();
        open("2026-11-17T10:00", 572, t);
        Rectangle note = drop(t, "11/20 14:00~14:30에 놓았어요");
        assertEquals(new Point(298 - note.width, 616), note.getLocation());
        data.getBook().placeAt(t, d(18), 22 * 60 + 30, EditScope.ONLY_THIS);
        inside(drop(t, "11/18 22:30~23:00에 놓았어요"), new Rectangle(177, 990, 60, 22));
        screen.next.doClick();
        assertFalse(panel.note.isVisible());
        Task longer = task("긴 일", d(19)).at("16:00").minutes(720).task();
        open("2026-11-17T10:00", BOTTOM, longer);
        inside(drop(longer, PULLED), new Rectangle(239, 704, 60, 528));
        assertTrue(panel.getVisibleRect().contains(239, 704));
    }
}
