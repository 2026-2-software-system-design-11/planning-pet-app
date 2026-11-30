package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Point;
import java.awt.Rectangle;
import java.time.DayOfWeek;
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
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;

/**
 * 놓은 뒤 글 상자 자리. 번호는 docs/porting/drag.md C2e 2절(E-TDRAG-5는 TimetableDragTest). 앱 창 1000x680의 일정관리 화면은
 * 804 x 564라 시간표 날 칸 폭은 62다. 앱처럼 Theme을 건다. 놓기는 C2b라 놓인 자리의 일정과 결과 글을 넘겨 본다.
 */
@ExtendWith(ThemeOn.class)
class TimetableDropTest {
    private static final int H = TimetablePanel.HOUR * TimetablePanel.HOURS;
    /** 맨 아래로 굴리는 표식. */
    private static final int BOTTOM = Integer.MAX_VALUE;
    private static final String LAUNDRY = "{날} 22:00~00:30(다음 날)에 놓았어요";
    private static final String PULLED = "다음 날 04:00까지 끝나야 해서 16:00에 놓았어요";
    private AppData data;
    private ScheduleScreen screen;
    private TimetablePanel panel;
    private JViewport view;

    private TimetablePanel open(String now, int y, Task... tasks) {
        return open(Apps.data(now, tasks), now, y);
    }

    /** 앱 시각 now의 앱 데이터 d로 일정관리 화면을 804 x 564로 배치하고 시간표 맨 위를 y(BOTTOM이면 맨 아래)에 둔다. */
    private TimetablePanel open(AppData d, String now, int y) {
        data = d;
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        screen = new ScheduleScreen(data, app, new RewardController(data, app), Apps.clock(now));
        Snap.layOut(screen, 804, 564);
        screen.refresh();
        Snap.layOut(screen, 804, 564);
        panel = screen.table;
        view = screen.scroll.getViewport();
        int maxY = Math.max(0, H - view.getExtentSize().height);
        view.setViewPosition(new Point(0, Math.min(y, maxY)));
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
        assertTrue(new Rectangle(0, 0, panel.getWidth(), H).contains(note) && panel.getVisibleRect().contains(note), note.toString());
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

    /** 빨래 11-18 22:00~00:30(다음 날)을 맨 아래로 굴린 채, 보이는 아래 끝 23:30, 딱 맞는 자리, 1px 모자란 자리에서 놓는다. */
    @Test
    void tEdit50NoteBelowBlock() {
        Task t = task("빨래", d(18)).at("22:00").minutes(150).task();
        Rectangle b = new Rectangle(177, 968, 60, 110);
        open("2026-11-16T10:00", BOTTOM, t);
        Rectangle note = drop(t, LAUNDRY.replace("{날}", "11/18"));
        assertEquals(new Point(177, 1080), note.getLocation());
        inside(note, b);
        int vh = view.getExtentSize().height;
        for (int bottom : new int[] {1034, 1082 + note.height, 1081 + note.height}) {
            view.setViewPosition(new Point(0, bottom - vh));
            Rectangle got = drop(t, LAUNDRY.replace("{날}", "11/18"));
            assertEquals(bottom == 1082 + note.height ? 1080 : 966 - note.height, got.y);
            inside(got, b);
        }
    }

    /** 목 칸에서는 블록 왼쪽 끝에 맞추면 오른쪽 끝을 넘어 밀린다. 수 칸에서는 알바와 겹쳐 반 칸이 된 빨래 블록이 기준이다. */
    @Test
    void tEdit51NoteBelowPushedLeft() {
        Task thu = task("빨래", d(19)).at("22:00").minutes(150).task();
        open("2026-11-16T10:00", BOTTOM, thu);
        Rectangle note = drop(thu, LAUNDRY.replace("{날}", "11/19"));
        assertEquals(new Point(panel.getWidth() - note.width - 2, 1080), note.getLocation());
        inside(note, new Rectangle(239, 968, 60, 110));
        Task job = task("알바", d(18)).kind(Kind.FIXED).at("22:00").minutes(240).task();
        Task wed = task("빨래", d(18)).at("22:00").minutes(150).task();
        open("2026-11-16T10:00", BOTTOM, job, wed);
        note = drop(wed, LAUNDRY.replace("{날}", "11/18"));
        assertEquals(new Point(panel.getWidth() - note.width - 2, 1080), note.getLocation());
        assertTrue(note.x < 208);
        inside(note, new Rectangle(208, 968, 29, 110));
    }

    /** 긴 일은 16:00으로 당겨져 아래 자리가 없어 블록 위에 뜨고, 시간표가 굴러 글 상자와 블록 위 끝이 보인다. */
    @Test
    void tEdit52NoteAboveBlock() {
        Task t = task("긴 일", d(18)).at("16:00").minutes(720).task();
        open("2026-11-16T10:00", BOTTOM, t);
        Rectangle note = drop(t, PULLED);
        assertEquals(new Point(panel.getWidth() - note.width - 2, 702 - note.height), note.getLocation());
        assertTrue(note.x < 177);
        inside(note, new Rectangle(177, 704, 60, 528));
        assertEquals(note.y, view.getViewPosition().y);
    }

    /** 한 주 시작이 일요일이면 화 칸이 셋째 칸이라 수 칸처럼 블록 바로 아래에 뜬다. */
    @Test
    void tEdit53SundayWeek() {
        Task t = task("빨래", d(17)).at("22:00").minutes(150).task();
        AppData sunday = Apps.data("2026-11-15T10:00", t);
        sunday.setWeekStart(DayOfWeek.SUNDAY);
        open(sunday, "2026-11-15T10:00", BOTTOM);
        assertEquals(d(15), panel.monday);
        Rectangle note = drop(t, LAUNDRY.replace("{날}", "11/17"));
        assertEquals(new Point(177, 1080), note.getLocation());
        inside(note, new Rectangle(177, 968, 60, 110));
    }
}
