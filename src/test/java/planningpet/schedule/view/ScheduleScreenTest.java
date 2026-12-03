package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Card;
import planningpet.common.view.Input;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.usage.MemoryUsageLog;

/** 일정관리 화면. 번호는 docs/porting/schedule.md S5c 2절, S5c2 2절, S5d 2절. 따로 적지 않으면 지금은 11-18(수) 10:00이다. */
class ScheduleScreenTest {
    private AppData data;
    private ScheduleScreen screen;
    private AppController app;
    private RewardController reward;
    /** 함수 필드가 받은 것. */
    private final List<String> heard = new ArrayList<>();
    /** 화면 높이. */
    private int height = 600;

    /** now의 앱 데이터에 tasks를 둔 화면을 1000 x height로 배치하고 데이터 변경에 refresh를 건다. */
    private ScheduleScreen open(String now, Task... tasks) {
        return open(Apps.clock(now), tasks);
    }

    private ScheduleScreen open(Clock clock, Task... tasks) {
        data = Apps.data(clock, tasks);
        app = new AppController(data, new MemoryStore(), e -> { });
        reward = new RewardController(data, app);
        screen = new ScheduleScreen(data, app, reward, clock);
        screen.onEdit = (t, by) -> heard.add("수정 " + t.getTitle());
        screen.onDelete = (t, by) -> heard.add("삭제 " + t.getTitle());
        screen.onTime = (t, day, at, by) -> heard.add("시각 " + t.getTitle() + " " + day);
        screen.openAdd = (day, from) -> heard.add("추가 " + day);
        screen.openAutoPlace = start -> heard.add("자동 배치 " + start);
        data.onChange(screen::refresh);
        Snap.layOut(screen, 1000, height);
        screen.refresh();
        Snap.layOut(screen, 1000, height);
        return screen;
    }

    private ScheduleScreen open(Task... tasks) {
        return open("2026-11-18T10:00", tasks);
    }

    private static List<String> texts(JPanel p) {
        return Arrays.stream(p.getComponents()).map(c -> c instanceof AbstractButton b ? b.getText() : ((JLabel) c).getText()).toList();
    }

    /** 요일 머리 글. */
    private List<String> header() {
        return Arrays.stream(screen.header.getComponents()).map(c -> ((JLabel) c).getText()).toList();
    }

    /** day번째 날 칸 가운데에서 빨간 지금 시각선의 세로 자리. */
    private List<Integer> nowLine(int day) {
        BufferedImage img = Snap.paint(screen.table);
        int width = (screen.table.getWidth() - TimetablePanel.GUTTER) / 7;
        int x = TimetablePanel.GUTTER + day * width + width / 2;
        return IntStream.range(0, img.getHeight()).filter(y -> img.getRGB(x, y) == Theme.DANGER.getRGB()).boxed().toList();
    }

    /** 06 T-TT-10: 지금 시각선은 확인할 때마다 지금으로 옮기고 분이 그대로면 다시 그리지 않는다. 처음 보이는 자리는 그대로다(#804). */
    @Test
    void tTt10NowLineFollowsNow() {
        open("2026-11-18T10:07");
        int top = screen.scroll.getViewport().getViewPosition().y;
        assertEquals(List.of(607 * 44 / 60), nowLine(2));
        try (Input.Dirty d = Input.dirty()) {
            screen.tickNow(LocalDateTime.parse("2026-11-18T10:07:59"));
            assertEquals(List.of(), d.who());
            screen.tickNow(LocalDateTime.parse("2026-11-18T13:37"));
            assertEquals(List.of(screen.table), d.who());
            screen.tickNow(LocalDateTime.parse("2026-11-18T13:37:30"));
            assertEquals(List.of(screen.table), d.who());
        }
        assertEquals(List.of(817 * 44 / 60), nowLine(2));
        screen.tickNow(LocalDateTime.parse("2026-11-19T01:30"));
        assertEquals(List.of(1530 * 44 / 60), nowLine(2));
        assertEquals(top, screen.scroll.getViewport().getViewPosition().y);
        screen.move(d(23));
        screen.tickNow(LocalDateTime.parse("2026-11-18T13:38"));
        assertEquals(List.of(), IntStream.range(0, 7).boxed().flatMap(i -> nowLine(i).stream()).toList());
    }

    /** T-DAYW-6: 보던 이번 주는 날이 바뀌면 새 이번 주이고 맨 위가 지금 한 시간 앞이다. 주가 그대로인 날 바뀜은 자리를 옮기지 않는다(D-132). */
    @Test
    void tDayw6ShownWeekFollows() {
        for (DayOfWeek first : List.of(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)) {
            for (boolean closed : new boolean[] {false, true}) {
                Apps.Moving clock = new Apps.Moving("2026-11-20T21:00");
                open(clock);
                data.setWeekStart(first);
                app.onWindowShown();
                screen.scroll.getViewport().setViewPosition(new Point(0, 100));
                if (closed) {
                    screen.windowClosed();
                }
                clock.now = LocalDateTime.parse("2026-11-21T04:00:10");
                data.changed();
                assertEquals(100, screen.scroll.getViewport().getViewPosition().y);
                screen.table.note.open("놓음", () -> { }, 10, 10, 200, new Rectangle(10, 10, 50, 40));
                clock.now = LocalDateTime.parse("2026-11-23T04:00:10");
                data.changed();
                assertEquals(first == DayOfWeek.MONDAY ? d(23) : d(22), screen.weekStart());
                assertEquals(3 * TimetablePanel.HOUR, screen.scroll.getViewport().getViewPosition().y);
                assertFalse(screen.table.note.isVisible());
            }
        }
    }

    /** T-DAYW-7: 다른 주로 옮겨 두고 닫으면 같은 날 열 때는 그 주, 날이 바뀐 뒤 열 때는 이번 주다. 닫지 않았으면 그대로다(D-132). */
    @Test
    void tDayw7OtherWeekAfterClose() {
        Apps.Moving clock = new Apps.Moving("2026-11-18T10:00");
        open(clock);
        screen.move(d(30));
        screen.windowClosed();
        app.onWindowShown();
        assertEquals(d(30), screen.weekStart());
        clock.now = LocalDateTime.parse("2026-11-19T10:00");
        data.changed();
        assertEquals(d(30), screen.weekStart());
        screen.windowClosed();
        clock.now = LocalDateTime.parse("2026-11-20T10:00");
        app.onWindowShown();
        assertEquals(d(16), screen.weekStart());
    }

    @Test
    void eSch1Layout() {
        open("2026-11-18T10:00");
        assertEquals(new Insets(8, 8, 8, 12), screen.getInsets());
        BorderLayout layout = (BorderLayout) screen.getLayout();
        JPanel top = (JPanel) layout.getLayoutComponent(BorderLayout.NORTH);
        JPanel bar = (JPanel) top.getComponent(0);
        JPanel bars = (JPanel) ((BorderLayout) bar.getLayout()).getLayoutComponent(BorderLayout.WEST);
        assertEquals(List.of("<", screen.range.getText(), ">", "오늘"), texts(bars));
        assertEquals(List.of("자동 배치", "일정 추가"), texts((JPanel) ((BorderLayout) bar.getLayout()).getLayoutComponent(BorderLayout.EAST)));
        JPanel swatches = (JPanel) ((BorderLayout) top.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
        assertEquals(List.of("고정 일정", "할 일", "끝냄"), texts(swatches));
        JLabel fixed = (JLabel) swatches.getComponent(0);
        assertEquals(List.of(12, 12, 12), List.of(fixed.getIcon().getIconWidth(), fixed.getIcon().getIconHeight(), fixed.getFont().getSize()));
        Card center = (Card) layout.getLayoutComponent(BorderLayout.CENTER);
        assertEquals(List.of(screen.scroll), Arrays.asList(center.getComponents()));
        assertEquals(List.of(screen.table, screen.header), List.of(screen.scroll.getViewport().getView(), screen.scroll.getColumnHeader().getView()));
        Card side = (Card) layout.getLayoutComponent(BorderLayout.EAST);
        assertEquals(252, side.getWidth());
        BorderLayout sides = (BorderLayout) side.getLayout();
        assertEquals("시각 없는 할 일 (0)", ((JLabel) sides.getLayoutComponent(BorderLayout.NORTH)).getText());
        assertEquals(screen.untimed, ((JScrollPane) sides.getLayoutComponent(BorderLayout.CENTER)).getViewport().getView());
    }

    @Test
    void eSch2Range() {
        assertEquals("<html><b>11월 16일 ~ 11월 22일</b></html>", open().range.getText());
        assertEquals("<html><b>11월 30일 ~ 12월 6일</b></html>", open("2026-12-02T10:00").range.getText());
        assertEquals("<html><b>12월 28일 ~ 1월 3일</b></html>", open("2026-12-31T10:00").range.getText());
    }

    @Test
    void eSch3Header() {
        open();
        assertEquals(List.of("월 16", "화 17", "수 18", "목 19", "금 20", "토 21", "일 22"), header());
        assertEquals(new Insets(6, 52, 7, 0), screen.header.getInsets());
        List<Boolean> heavy = Arrays.stream(screen.header.getComponents()).map(c -> c.getFont().equals(Theme.heavy(13))).toList();
        assertEquals(List.of(false, false, true, false, false, false, false), heavy);
        assertEquals(Theme.ICON, screen.header.getComponent(2).getForeground());
        assertTrue(Arrays.stream(Snap.pixels(Snap.paint((JComponent) screen.header.getComponent(2), 80, 24)))
                .anyMatch(p -> p == Theme.DAY_SELECTED.getRGB()));
        data.setWeekStart(DayOfWeek.SUNDAY);
        screen.refresh();
        assertEquals(List.of("일 15", "월 16", "화 17", "수 18", "목 19", "금 20", "토 21"), header());
        screen.next.doClick();
        assertEquals(List.of(), Arrays.stream(screen.header.getComponents()).filter(c -> c.getFont().equals(Theme.heavy(13))).toList());
    }

    @Test
    void eSch4Weeks() {
        assertEquals(d(16), open().weekStart());
        screen.prev.doClick();
        assertEquals(LocalDate.of(2026, 11, 9), screen.weekStart());
        screen.next.doClick();
        screen.next.doClick();
        assertEquals(d(23), screen.weekStart());
        assertEquals(d(16), open("2026-11-23T03:59").weekStart());
        assertEquals(d(23), open("2026-11-23T04:00").weekStart());
    }

    @Test
    void eSch5Today() {
        open();
        assertEquals(List.of(false, "이번 주를 보고 있어요"), List.of(screen.today.isEnabled(), screen.today.getToolTipText()));
        screen.prev.doClick();
        assertTrue(screen.today.isEnabled());
        assertNull(screen.today.getToolTipText());
        screen.today.doClick();
        assertEquals(List.of(d(16), false), List.of(screen.weekStart(), screen.today.isEnabled()));
    }

    @Test
    void eSch6WeekStartChange() {
        open().next.doClick();
        data.setWeekStart(DayOfWeek.SUNDAY);
        screen.refresh();
        assertEquals(d(22), screen.weekStart());
        data.setWeekStart(DayOfWeek.MONDAY);
        screen.refresh();
        assertEquals(d(16), screen.weekStart());
    }

    @Test
    void eSch7List() {
        open(task("과제", d(18)).task(), task("빨래", d(24)).task(), task("수업", d(18)).at("09:00").task());
        assertEquals(1, screen.untimed.getComponentCount());
        screen.next.doClick();
        assertEquals(1, screen.untimed.getComponentCount());
        screen.next.doClick();
        assertEquals("이번 주에 시각 없는 할 일이 없어요.", ((JLabel) screen.untimed.getComponent(0)).getText());
    }

    /** 목록 줄 둘째 줄의 단추(시계, 연필, 휴지통)와 "자동 배치"를 누르고 시간표 블록을 두 번 누른다. */
    @Test
    void eSch8Hooks() {
        open(task("과제", d(18)).task(), task("수업", d(18)).at("09:00").task());
        JPanel line = (JPanel) ((JComponent) screen.untimed.getComponent(0)).getComponent(3);
        JPanel buttons = (JPanel) line.getComponent(line.getComponentCount() - 1);
        for (Component b : buttons.getComponents()) {
            ((AbstractButton) b).doClick();
        }
        screen.autoPlace.doClick();
        Snap.paint(screen.table, 752, screen.table.getPreferredSize().height);
        screen.table.dispatchEvent(new MouseEvent(screen.table, MouseEvent.MOUSE_CLICKED, 0, 0, 300, 410, 2, false, MouseEvent.BUTTON1));
        assertEquals(List.of("시각 과제 2026-11-18", "수정 과제", "삭제 과제", "자동 배치 2026-11-16", "수정 수업"), heard);
    }

    /** 06 14번: 일정관리 "일정 추가"가 넘기는 날. */
    @Test
    void tDef2to4AddDay() {
        open().add.doClick();
        screen.next.doClick();
        screen.add.doClick();
        screen.move(LocalDate.of(2026, 11, 9));
        screen.add.doClick();
        assertEquals(List.of("추가 2026-11-18", "추가 2026-11-23", "추가 2026-11-09"), heard);
    }

    @Test
    void tDef15SundayAddDay() {
        open();
        data.setWeekStart(DayOfWeek.SUNDAY);
        screen.next.doClick();
        screen.add.doClick();
        assertEquals(List.of(d(22), List.of("추가 2026-11-22")), List.of(screen.weekStart(), heard));
    }

    @Test
    void tAuto8Button() {
        assertFalse(open(task("빨래", d(16)).done(d(16)).task()).autoPlace.isEnabled());
        assertTrue(open(task("과제", d(19)).task()).autoPlace.isEnabled());
    }

    /** 06 19번: 열 때 맨 위는 19:10, 다음 주는 08:00, 데이터가 바뀌어도 그대로, 숨었다 다시 보이면 내린다. */
    @Test
    void tTt8FirstTop() {
        height = 300;
        open("2026-11-18T20:10", task("과제", d(23)).at("09:00").task());
        assertEquals(1150, screen.topMinute());
        screen.next.doClick();
        assertEquals(480, screen.topMinute());
        screen.scrollTo(600);
        data.changed();
        assertEquals(600, screen.topMinute());
        boolean[] on = {false};
        screen.shown = () -> on[0];
        screen.refresh();
        on[0] = true;
        screen.refresh();
        assertEquals(480, screen.topMinute());
    }

    @Test
    void eSch9ScrollEnds() {
        open();
        screen.scrollTo(-30);
        assertEquals(0, screen.topMinute());
        int view = screen.scroll.getViewport().getExtentSize().height;
        screen.scrollTo(5000);
        assertEquals(Math.round((1232 - view) * 60.0 / 44), screen.topMinute());
        screen.scrollTo(61);
        assertEquals(List.of(44, 60), List.of(screen.scroll.getViewport().getViewPosition().y, screen.topMinute()));
    }

    /** 말풍선 글: 폭 150의 줄바꿈 칸에 꺾쇠를 바꾼 글. */
    private static String said(String line) {
        return "<html><div style='width:150px'>" + line.replace("<", "&lt;").replace(">", "&gt;") + "</div></html>";
    }

    private static String hint(int n) {
        return said(n > 0 ? "이번 주 남은 날의 시각 없는 할 일이 " + n + "개 있어. 자동 배치를 눌러 볼래?" : "지금 자동 배치할 할 일은 없어.");
    }

    /** 06 16번 SCHEDULE_HINT의 대상 수 3과 0을 오른쪽 카드 아래 말풍선으로 본다(pet-talk.md E-TALK-31의 화면 몫). 주를 옮겨도 힌트다. */
    @Test
    void eTalk31HintCounts() {
        assertEquals(hint(3), open(task("가", d(18)).task(), task("나", d(19)).task(), task("다", d(20)).task()).bubble.getText());
        screen.next.doClick();
        assertEquals(hint(0), screen.bubble.getText());
        assertEquals(hint(0), open().bubble.getText());
        Card side = (Card) ((BorderLayout) screen.getLayout()).getLayoutComponent(BorderLayout.EAST);
        JPanel corner = (JPanel) ((BorderLayout) side.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
        assertEquals(screen.bubble, ((BorderLayout) corner.getLayout()).getLayoutComponent(BorderLayout.NORTH));
    }

    /** 보이는 중에 새 말이 생기면 그 말, 새 말 없이 바뀌면 힌트다. 다시 쓴 말은 새 말이 아니다(D-39, D-106). */
    @Test
    void eSch10NewLineWhileShown() {
        Task homework = task("과제", d(18)).task();
        open(homework, task("빨래", d(19)).task());
        assertEquals(hint(2), screen.bubble.getText());
        reward.complete(homework);
        assertFalse(app.getBubble().getLine().isBlank());
        assertEquals(said(app.getBubble().getLine()), screen.bubble.getText());
        app.getBubble().retell("오늘 할 일 1개 남았어.");
        data.changed();
        assertEquals(hint(1), screen.bubble.getText());
    }

    /** 숨은 동안은 글을 바꾸지 않고, 다시 보이거나 주를 옮기면 새 말이 있어도 힌트다. */
    @Test
    void eSch11HiddenAndReopen() {
        Task homework = task("과제", d(18)).task();
        open(homework);
        boolean[] on = {false};
        screen.shown = () -> on[0];
        reward.complete(homework);
        assertEquals(hint(1), screen.bubble.getText());
        on[0] = true;
        screen.refresh();
        assertEquals(hint(0), screen.bubble.getText());
        app.say("새 말", null);
        assertEquals(said("새 말"), screen.bubble.getText());
        app.say("또 새 말", null);
        screen.next.doClick();
        assertEquals(hint(0), screen.bubble.getText());
    }

    /** 힌트는 화면을 열거나 주를 옮길 때만 새 말이다. 다시 그린 것은 남지 않는다. */
    @Test
    void hintIsRecorded() {
        open();
        MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-18T10:00"));
        boolean[] on = {true};
        screen.shown = () -> on[0];
        data.changed();
        on[0] = false;
        data.changed();
        assertEquals(List.of(), log.all("pet_spoke"));
        Map<String, Object> hint = Map.of("situation", "schedule_hint", "place", "schedule", "trigger", "screen");
        on[0] = true;
        data.changed();
        data.changed();
        assertEquals(List.of(hint), log.all("pet_spoke"));
        screen.next.doClick();
        assertEquals(List.of(hint, hint), log.all("pet_spoke"));
    }

    /** 말풍선 글의 꺾쇠와 &를 글자로 보인다. */
    @Test
    void eSch12BubbleText() {
        open();
        app.say("<b>안녕</b> & 잘 가", null);
        assertEquals("<html><div style='width:150px'>&lt;b&gt;안녕&lt;/b&gt; &amp; 잘 가</div></html>", screen.bubble.getText());
    }

    /** 펫 칸 80x60을 그린 그림에 색 rgb의 픽셀이 있는가. */
    private boolean petHas(int rgb) {
        return Arrays.stream(Snap.pixels(Snap.paint(screen.pet, 80, 60))).anyMatch(p -> p == rgb);
    }

    /** 펫 칸 80x60을 그린 그림에서 칠한 줄의 수(펫 그림의 높이). */
    private int petHeight() {
        BufferedImage img = Snap.paint(screen.pet, 80, 60);
        return (int) IntStream.range(0, 60).filter(y -> IntStream.range(0, 80).anyMatch(x -> img.getRGB(x, y) >>> 24 > 0)).count();
    }

    /** 말풍선 아래 펫 칸은 고른 펫(고양이, 강아지)을 저장된 자세, 장신구, 단계 그림으로 그린다(D-124). 1단계 그림은 3단계의 약 0.71배 높이다. */
    @Test
    void eSch13PetSpot() {
        open();
        assertEquals(new Dimension(80, 60), screen.pet.getPreferredSize());
        assertEquals(screen.pet, ((JComponent) screen.bubble.getParent()).getComponent(1));
        int[] cat = Snap.pixels(Snap.paint(screen.pet, 80, 60));
        int small = petHeight();
        data.activePet().setExp(990);
        assertEquals(small / 0.72, petHeight(), 2);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.setActiveKind(PetKind.DOG);
        assertFalse(Arrays.equals(cat, Snap.pixels(Snap.paint(screen.pet, 80, 60))), "강아지로 바뀜");
        int bowl = 0xFF9ED9C0;
        assertFalse(petHas(bowl));
        data.activePet().setPose(Pose.EAT);
        assertTrue(petHas(bowl));
        // #715: 저장된 장신구도 그린다. 모자를 씌우면 펫 칸이 바뀌고 벗기면 돌아온다.
        data.activePet().setWear(Map.of());
        int[] bare = Snap.pixels(Snap.paint(screen.pet, 80, 60));
        data.activePet().setWear(Map.of(Slot.HAT, WearId.STRAW_HAT));
        assertFalse(Arrays.equals(bare, Snap.pixels(Snap.paint(screen.pet, 80, 60))));
        data.activePet().setWear(Map.of());
        assertArrayEquals(bare, Snap.pixels(Snap.paint(screen.pet, 80, 60)), "벗기면 모자가 없다");
    }

    /** #721 BR-1, BR-2: 오른쪽 아래 펫이 앱의 Motion 시계 t로 숨쉬고, 보일 때만 그 칸을 다시 그린다. */
    @Test
    void br1PetSpotBreathes() {
        open();
        long[] now = {0};
        Motion m = new Motion(() -> now[0], false);
        assertEquals(0.0, screen.pet.breath.t());
        screen.motion(m);
        boolean[] shown = {true};
        screen.pet.breath.use(m, () -> shown[0]);
        try (Input.Dirty d = Input.dirty()) {
            now[0] = 1_300_000_000L;
            m.tick();
            assertEquals(1.3, screen.pet.breath.t(), 1e-9);
            assertEquals(List.of(new Rectangle(screen.pet.getSize())), d.where());
            shown[0] = false;
            m.seen();
            now[0] = 2_000_000_000L;
            m.tick();
            assertEquals(List.of(0, 1), List.of(m.delay(), d.where().size()));
        }
    }

    /** 06 19번 T-TT-9의 화면 몫: 자동 배치가 09:00에 놓은 A, B를 보이면 맨 위 08:00과 진하게, 2초 뒤 보통이다. 놓인 일이 없으면 그대로다. */
    @Test
    void tTt9ShowPlaced() {
        Task a = task("A", d(18)).at("09:00").minutes(30).task();
        Task b = task("B", d(20)).at("09:00").minutes(60).task();
        open("2026-11-18T09:00", a, b);
        screen.scrollTo(0);
        screen.showPlaced(List.of());
        assertEquals(List.of(0, Set.of()), List.of(screen.topMinute(), screen.table.flashing()));
        screen.showPlaced(List.of(b, a));
        assertEquals(List.of(480, Set.of(a, b)), List.of(screen.topMinute(), screen.table.flashing()));
        screen.table.flashTimer().stop();
        for (ActionListener l : screen.table.flashTimer().getActionListeners()) {
            l.actionPerformed(null);
        }
        assertEquals(Set.of(), screen.table.flashing());
    }

    /**
     * 오른쪽 목록 줄의 글 "줄 앞 날짜 제목 표시". 체크한 줄은 앞에 "v", 취소선 제목은 -제목-, 빨간 표시는 (표시)이고 흐린 줄(끝낸 일, 지난
     * 반복 사본)은 끝에 "흐림"이다.
     */
    private List<String> rows() {
        return Arrays.stream(screen.untimed.getComponents()).map(c -> {
            JPanel row = (JPanel) c;
            JPanel line = (JPanel) row.getComponent(3);
            String marks = line.getComponentCount() == 2 ? " " + ((JLabel) line.getComponent(0)).getText() : "";
            boolean checked = ((AbstractButton) ((JPanel) row.getComponent(0)).getComponent(0)).isSelected();
            boolean dim = ((JPanel) row.getComponent(2)).getComponent(0).getForeground().equals(Theme.INK_DIM);
            return ((checked ? "v " : "") + ((JLabel) row.getComponent(1)).getText() + marks + (dim ? " 흐림" : ""))
                    .replace("<s>", "-").replace("</s>", "-").replaceAll("<font color='" + Theme.hex(Theme.DANGER) + "'>(.*?)</font>", "($1)")
                    .replaceAll("<[^>]+>", "");
        }).toList();
    }

    private static Task period(String title, int first, int due, long seq) {
        return task(title, d(first)).period(d(first), d(due)).seq(seq).task();
    }

    /** 06 7번 T-WEEK-1, T-WEEK-5(D-78)의 화면 몫: 그 주의 시각 없는 할 일만, 끝낸 일은 체크와 취소선이고 "지난 날"이 없다. */
    @Test
    void tWeek1And5Rows() {
        open(task("가", d(15)).task(), task("나", d(16)).done(d(16)).task(), task("다", d(22)).task(), task("라", d(23)).task(),
                task("마", d(18)).at("09:00").task());
        assertEquals(List.of("v 11/16 -나- 흐림", "11/22 다"), rows());
        open(task("과제", d(16)).seq(1).done(d(16)).task(), task("빨래", d(16)).seq(2).task());
        assertEquals(List.of("v 11/16 -과제- 흐림", "11/16 빨래 (지난 날)"), rows());
    }

    /** 06 7번 T-WEEK-2(D-65, D-67, D-93, D-105)의 화면 몫: 기간 할 일은 오늘 줄과 마감 날 줄이다. */
    @Test
    void tWeek2PeriodRows() {
        Task[] tasks = {period("P", 12, 20, 1), period("Q", 10, 17, 2)};
        open(tasks);
        assertEquals(List.of("11/17 Q ~11/17까지 (지난 날)", "11/18 P ~11/20까지", "11/20 P (마감)"), rows());
        open("2026-11-20T10:00", tasks);
        assertEquals(List.of("11/17 Q ~11/17까지 (지난 날)", "11/20 P (오늘 마감)"), rows());
    }

    /** 06 7번 T-WEEK-3(D-93, D-105)의 화면 몫: 첫날이 아니라 오늘 줄이고, 마감이 다음 주면 한 줄이다. */
    @Test
    void tWeek3FirstAndDueDay() {
        open("2026-11-17T10:00", period("P", 16, 20, 1), period("Q", 16, 29, 2),
                task("R", d(16)).period(d(16), d(19)).seq(3).done(d(17)).task());
        assertEquals(List.of("11/17 P ~11/20까지", "11/17 Q ~11/29까지", "v 11/17 -R- ~11/19까지 흐림", "11/20 P (마감)"), rows());
    }

    /** 06 7번 T-WEEK-4(D-69)의 화면 몫: 지난 반복 사본은 "지난 날" 없이 흐리고 체크할 수 있다. */
    @Test
    void tWeek4PastCopies() {
        List<Task> tasks = new ArrayList<>();
        for (int day = 16; day <= 22; day++) {
            tasks.add(task("운동", d(day)).id("r" + day).seq(day).series("s", Repeat.DAILY).task());
        }
        tasks.add(task("과제", d(16)).seq(30).task());
        open(tasks.toArray(Task[]::new));
        assertEquals(List.of("11/16 운동 흐림", "11/16 과제 (지난 날)", "11/17 운동 흐림", "11/18 운동", "11/19 운동", "11/20 운동",
                "11/21 운동", "11/22 운동"), rows());
        ((AbstractButton) ((JPanel) ((JPanel) screen.untimed.getComponent(0)).getComponent(0)).getComponent(0)).doClick();
        assertTrue(tasks.get(0).isDone());
    }

    /** 06 4번 T-EDIT-46(D-105)의 화면 몫: 마감 전 기간 할 일은 오늘 줄이고 날이 바뀌면 따라간다. 지난주와 다음 주도 본다. */
    @Test
    void tEdit46PeriodTodayRow() {
        Task[] tasks = {period("P", 12, 27, 1), period("S", 20, 22, 2), task("빨래", d(18)).seq(3).task()};
        open(tasks);
        assertEquals(List.of("11/18 P ~11/27까지", "11/18 빨래", "11/20 S ~11/22까지", "11/22 S (마감)"), rows());
        screen.move(LocalDate.of(2026, 11, 9));
        assertEquals(List.of("11/15 P ~11/27까지"), rows());
        screen.move(d(23));
        assertEquals(List.of("11/23 P ~11/27까지", "11/27 P (마감)"), rows());
        open("2026-11-19T10:00", tasks);
        assertEquals(List.of("11/18 빨래 (지난 날)", "11/19 P ~11/27까지", "11/20 S ~11/22까지", "11/22 S (마감)"), rows());
    }

    /** 06 4번 T-EDIT-47(D-67, D-102)의 화면 몫: 마감 날에는 하려던 일과 "오늘 마감", 마감이 지나면 "지난 날"만이다. */
    @Test
    void tEdit47PastDuePlan() {
        Task m = task("M", d(17)).at("10:00").period(d(16), d(20)).task();
        open("2026-11-20T10:00", m);
        assertEquals(List.of("11/20 M 17일에 하려던 일 (오늘 마감)"), rows());
        open("2026-11-22T10:00", m);
        assertEquals(List.of("11/20 M ~11/20까지 (지난 날)"), rows());
    }

    /** 목록 스크롤의 "세로 막대가 보이는지, 보기 폭, 목록 폭, 줄 폭들, 둘째 줄 폭들". */
    private String listBar() {
        JScrollPane side = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, screen.untimed);
        List<JPanel> rows = Arrays.stream(screen.untimed.getComponents()).map(c -> (JPanel) c).toList();
        return side.getVerticalScrollBar().isVisible() + " " + side.getViewport().getWidth() + " " + screen.untimed.getWidth() + " "
                + rows.stream().map(r -> r.getWidth()).distinct().toList() + " "
                + rows.stream().map(r -> r.getComponent(3).getWidth()).distinct().toList();
    }

    /** E-SCH-15(S5a 3절): 폭 252 카드의 목록은 줄이 넘칠 때만 세로 막대가 생기고 줄은 보기 폭을 따른다. 막대가 있어도 둘째 줄은 170보다 넓다. */
    @Test
    void eSch15ListScrollBar() {
        open(task("M", d(17)).at("10:00").period(d(16), d(20)).seq(1).task(), task("과제", d(19)).seq(2).task());
        assertEquals(List.of("11/18 M ~11/20까지 17일에 하려던 일", "11/19 과제", "11/20 M 17일에 하려던 일 (마감)"), rows());
        assertEquals("false 220 220 [220] [210]", listBar());
        List<Task> tasks = new ArrayList<>();
        for (int day = 16; day <= 22; day++) {
            tasks.add(task("운동", d(day)).id("r" + day).seq(day).series("s", Repeat.DAILY).task());
        }
        open(tasks.toArray(Task[]::new));
        assertEquals("true 203 203 [203] [193]", listBar());
        assertTrue(((JPanel) screen.untimed.getComponent(0)).getComponent(3).getWidth() > SecondLine.WIDTH);
    }

    /** E-SCH-16(docs/porting/drag.md C2c 2절): "<", "오늘", ">"로 주를 옮기면 놓은 자리 옆 글 상자가 바로 닫힌다. */
    @Test
    void eSch16MoveClosesNote() {
        open();
        for (AbstractButton b : List.of(screen.prev, screen.today, screen.next)) {
            screen.table.note.open("11/18 14:00~14:30에 놓았어요", () -> { }, 300, 500, 250, null);
            b.doClick();
            assertFalse(screen.table.note.isVisible() || screen.table.note.timer.isRunning(), b.getText());
        }
    }

    /** E-SCH-17(drag.md C2c 2절): 보이는 중의 데이터 변경은 글 상자를 두고, 다른 화면으로 가면(보이지 않는 refresh) 닫는다. */
    @Test
    void eSch17HiddenClosesNote() {
        open();
        boolean[] on = {true};
        screen.shown = () -> on[0];
        DropNote note = screen.table.note;
        assertEquals(List.of(screen.table, false), List.of(note.getParent(), note.isVisible()));
        note.open("11/18 14:00~14:30에 놓았어요", () -> { }, 300, 500, 250, null);
        data.changed();
        assertTrue(note.isVisible() && note.timer.isRunning());
        on[0] = false;
        data.changed();
        assertFalse(note.isVisible() || note.timer.isRunning());
    }

    /**
     * #718 고민하는 펫의 모습(design-system.md 11절): 기울기는 140ms 동안 6도로(90ms에는 아직 가는 중), 점 i는 60 + 100i ms부터 120ms 동안 커진다(곡선
     * STANDARD 0.25에 0.607, 0.5에 0.878). 고민 중이 아니면 기울기와 점이 없다. 점이 보이는 때도 그려진다.
     */
    @Test
    void thPetSpotPose() {
        open();
        List<Double> got = new ArrayList<>();
        for (double ms : new double[] {-1, 35, 90, 220, 380}) {
            screen.pet.thinkMs = ms;
            got.add(screen.pet.tilt());
            got.add(screen.pet.dot(0));
            got.add(screen.pet.dot(1));
            got.add(screen.pet.dot(2));
            Snap.paint(screen.pet, 120, 60);
        }
        double[] want = {0, 0, 0, 0, 6 * 0.607, 0, 0, 0, 6 * Motion.standard(90 / 140.0), 0.607, 0, 0, 6, 1, 0.878, 0, 6, 1, 1, 1};
        assertArrayEquals(want, got.stream().mapToDouble(Double::doubleValue).toArray(), 4e-3);
    }

    private final long[] clock = {0}; // #718 고민의 가짜 시계(나노초)
    private final boolean[] seen = {true}; // 일정관리가 보이는지

    /** 놓을 할 일이 있는 화면을 가짜 시계 Motion에 건다. 누르면 "만듦"(누른 때 창 만들기), 고민 뒤 "창"(띄우기)을 적는다. */
    private Motion thinker(boolean reduced) {
        heard.clear();
        clock[0] = 0;
        seen[0] = true;
        open(task("과제", d(19)).task());
        Motion m = new Motion(() -> clock[0], reduced);
        screen.motion(m);
        screen.later = Runnable::run;
        screen.showing = () -> seen[0];
        screen.active = () -> true;
        screen.openAutoPlace = start -> {
            heard.add("만듦");
            screen.think(() -> heard.add("창"));
        };
        return m;
    }

    private void at(Motion m, int ms) {
        clock[0] = ms * 1_000_000L;
        m.tick();
    }

    /** #718 TH-1, TH-2: 누르면 창을 바로 만들고, 140ms에 6도, 479ms에 점 셋이 다 보이고 창은 아직, 480ms에 창 한 번 뒤 쉼 모습이다. */
    @Test
    void th1th2ThinkThenOpen() {
        Motion m = thinker(false);
        screen.autoPlace.doClick();
        List<String> pressed = List.copyOf(heard);
        at(m, 140);
        double tilt = screen.pet.tilt();
        at(m, 479);
        List<Object> dots = List.of(screen.pet.dot(0), screen.pet.dot(1), screen.pet.dot(2), heard.size());
        at(m, 480);
        assertEquals(List.of(List.of("만듦"), 6.0, List.of(1.0, 1.0, 1.0, 1), List.of("만듦", "창"), 0.0, 0.0, 0),
                List.of(pressed, tilt, dots, heard, screen.pet.tilt(), screen.pet.dot(2), m.delay()));
    }

    /** #718 TH-6: 움직임 줄이기이면 고민 없이 누른 때 창이 뜬다. */
    @Test
    void th6ReducedOpensAtOnce() {
        thinker(true);
        screen.autoPlace.doClick();
        assertEquals(List.of(List.of("만듦", "창"), 0.0, 0.0), List.of(heard, screen.pet.tilt(), screen.pet.dot(0)));
    }

    /** #718 TH-4(D-122): 고민 중에 다시 누르면 무시한다. 창은 처음 누른 때부터 480ms에 한 번이다. */
    @Test
    void th4PressAgainIgnored() {
        Motion m = thinker(false);
        screen.autoPlace.doClick();
        at(m, 200);
        screen.autoPlace.doClick();
        at(m, 479);
        List<String> before = List.copyOf(heard);
        at(m, 480);
        at(m, 1000);
        assertEquals(List.of(List.of("만듦"), List.of("만듦", "창")), List.of(before, heard));
    }

    /** #718 TH-5(D-122 C1): 고민 중에 일정관리가 안 보이거나, 다음 주로 옮기거나, 데이터가 바뀌면 그때 멈추고 창을 띄우지 않는다. */
    @Test
    void th5StopOnChange() {
        List<Runnable> changes = List.of(() -> seen[0] = false, () -> screen.next.doClick(), () -> data.changed());
        List<Object> got = new ArrayList<>();
        for (Runnable change : changes) {
            Motion m = thinker(false);
            screen.autoPlace.doClick();
            at(m, 200);
            change.run();
            at(m, 216);
            double tilt = screen.pet.tilt();
            at(m, 1000);
            got.add(List.of(tilt, screen.pet.dot(0), List.copyOf(heard), m.delay()));
        }
        assertEquals(Collections.nCopies(3, List.of(0.0, 0.0, List.of("만듦"), 0)), got);
    }

    /** #718 TH-2, TH-5의 단추: 고민 동안 자동 배치 단추가 다 눌린 채(p 1)이고, 창을 띄우거나 안 보임, 데이터 변경, 주 옮김으로 멈추면 160ms 동안 돌아온다. */
    @Test
    void thButtonHeld() {
        try (PressClock pc = new PressClock()) {
            open(task("과제", d(19)).task());
            Press q = Press.watch(screen.autoPlace);
            screen.motion(pc.motion);
            List<Runnable> later = new ArrayList<>(); // 앱의 invokeLater처럼 틱이 끝난 뒤 부른다.
            screen.later = later::add;
            screen.showing = () -> seen[0];
            screen.active = () -> true;
            screen.openAutoPlace = start -> screen.think(() -> heard.add("창"));
            List<Runnable> stops = List.of(() -> { }, () -> seen[0] = false, () -> data.changed(), () -> screen.next.doClick());
            List<Object> got = new ArrayList<>();
            for (int k = 0; k < stops.size(); k++) { // 처음은 480ms 뒤 창, 나머지는 200ms에 멈춤
                int t = 1000 * k;
                seen[0] = true;
                PressClock.hold(screen.autoPlace);
                pc.at(t + 80);
                screen.autoPlace.getModel().setPressed(false); // 놓으면 액션이 불려 고민이 시작된다.
                pc.at(t + 200);
                got.add(q.value());
                stops.get(k).run();
                pc.at(t + (k == 0 ? 560 : 216));
                later.forEach(Runnable::run);
                later.clear();
                pc.at(t + (k == 0 ? 720 : 376));
                got.add(q.value());
            }
            assertEquals(List.of(List.of(1.0, 0.0, 1.0, 0.0, 1.0, 0.0, 1.0, 0.0), List.of("창")), List.of(got, heard));
        }
    }

    /** #718 TH-8(#718 QA S-1): 고민 중에 앱 창이 활성 창이 아니게 되면(앱이 띄운 일정 추가 같은 다른 창, 다른 앱) 멈추고 창을 띄우지 않는다. */
    @Test
    void th8StopWhenWindowInactive() {
        Motion m = thinker(false);
        boolean[] active = {true};
        screen.active = () -> active[0];
        screen.autoPlace.doClick();
        at(m, 200);
        active[0] = false;
        at(m, 216);
        double tilt = screen.pet.tilt();
        at(m, 1000);
        assertEquals(List.of(0.0, List.of("만듦"), 0), List.of(tilt, heard, m.delay()));
    }
}
