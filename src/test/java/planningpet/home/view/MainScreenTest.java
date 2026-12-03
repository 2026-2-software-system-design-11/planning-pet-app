package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.home.controller.HomeController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.view.TaskRows;

/** 홈 화면. 번호는 docs/porting/home.md S3ab, S3ad 2절. 기준 그림 proto/home-*.png는 글을 비우고 펫 카드 오른쪽 열과 빠른 추가 칸 글 자리를 덮었다. */
class MainScreenTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private final List<Task> tasks = new ArrayList<>();
    private AppData data;

    private Runnable failed;

    @BeforeEach
    void install() {
        Theme.install();
    }

    @AfterEach
    void undoInstall() {
        for (Object key : List.copyOf(UIManager.getLookAndFeelDefaults().keySet())) {
            UIManager.put(key, null);
        }
        UIManager.put("swing.boldMetal", null);
    }

    private void task(String title, int month, int day, String start, int minutes, boolean done) {
        LocalDate d = LocalDate.of(2026, month, day);
        tasks.add(new Task("id" + tasks.size(), tasks.size() + 1, Kind.TASK, title, d, start == null ? null : LocalTime.parse(start),
                minutes, "", false, Category.OTHER, null, null, null, null, done, done ? d : null, 0, 0, null, null));
    }

    /** 1절의 일정: 11-14에 보고서 10:00 60분, 시각 없는 토익 공부, 끝낸 빨래, 11-18에 가. */
    private void base() {
        task("보고서", 11, 14, "10:00", 60, false);
        task("토익 공부", 11, 14, null, 30, false);
        task("빨래", 11, 14, null, 30, true);
        task("가", 11, 18, null, 30, false);
    }

    /** 오늘 11-14 15:23, 고른 고양이 나비의 홈 화면. Main처럼 데이터 변경 알림에 refresh와 Theme.clear를 건다. failed를 넣으면 저장이 늘 실패하고 저장 실패 창 대신 부른다. */
    private MainScreen screen() {
        data = new AppData(Clock.fixed(LocalDateTime.of(2026, 11, 14, 15, 23).atZone(ZONE).toInstant(), ZONE), tasks, List.of());
        data.setNextSeq(tasks.size() + 1);
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.CAT);
        AppController app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) throws IOException {
                if (failed != null) {
                    throw new IOException("디스크가 찼다");
                }
            }
        }, e -> failed.run());
        MainScreen m = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));
        data.onChange(m::refresh);
        data.onChange(() -> Theme.clear(m));
        return m;
    }

    private static String parts(MainScreen m, int w, int h) {
        m.setSize(w, h);
        m.doLayout();
        List<String> out = new ArrayList<>();
        for (Component c : m.getComponents()) {
            out.add(at(c.getBounds()));
        }
        return String.join(" | ", out);
    }

    private static String at(Rectangle r) {
        return r.x + "," + r.y + " " + r.width + "x" + r.height;
    }

    /** c의 자리를 할 일 카드 좌표로. */
    private static String inList(MainScreen m, Component c) {
        return at(SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), m.getComponent(2)));
    }

    /** 목록의 줄마다 체크와 제목, 라벨과 단추는 글. */
    private static String rows(TaskRows rows) {
        List<String> out = new ArrayList<>();
        for (Component c : rows.getComponents()) {
            if (c instanceof JLabel l) {
                out.add(l.getText());
            } else if (c instanceof AbstractButton b) {
                out.add(b.getText());
            } else {
                JCheckBox b = (JCheckBox) ((JPanel) ((JPanel) c).getComponent(0)).getComponent(0);
                out.add((b.isSelected() ? "[x] " : "[ ] ") + ((Task) b.getClientProperty(Task.class)).getTitle());
            }
        }
        return String.join(" / ", out);
    }

    private static void press(MainScreen m, int day) {
        for (Component k : m.calendar.grid.getComponents()) {
            if (k instanceof DayCell d && d.getText().matches("<html><center>(<b>)?" + day + "(</b>)?(<br>.*)?</center></html>")) {
                for (MouseListener l : d.getMouseListeners()) {
                    l.mouseClicked(new MouseEvent(d, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false));
                }
                return;
            }
        }
        throw new AssertionError(day);
    }

    @Test
    void eScreen1Cards() {
        MainScreen m = screen();
        assertEquals(3, m.getComponentCount());
        assertSame(m.pet, m.getComponent(0));
        assertSame(m.calendar, ((Container) m.getComponent(1)).getComponent(0));
        assertEquals(new Insets(12, 14, 12, 14), ((JComponent) m.getComponent(1)).getInsets());
        assertEquals(new Insets(14, 16, 16, 16), ((JComponent) m.getComponent(2)).getInsets());
    }

    @Test
    void eScreen1Layout() {
        assertEquals("0,0 300x156 | 0,168 300x386 | 312,0 492x554", parts(screen(), 804, 554));
    }

    @Test
    void eScreen2Edges() {
        MainScreen m = screen();
        assertEquals("0,0 300x156 | 0,168 300x389 | 312,0 545x557", parts(m, 857, 557));
        assertEquals("0,0 301x157 | 0,169 301x392 | 313,0 547x561", parts(m, 860, 561));
        assertEquals("0,0 389x183 | 0,195 389x462 | 401,0 713x657", parts(m, 1114, 657));
        assertEquals("0,0 390x184 | 0,196 390x462 | 402,0 713x658", parts(m, 1115, 658));
        assertEquals("0,0 390x184 | 0,196 390x1004 | 402,0 1598x1200", parts(m, 2000, 1200));
    }

    @Test
    void eScreen3TinyPane() {
        MainScreen m = screen();
        assertEquals("0,0 300x156 | 0,168 300x32 | 312,0 0x200", parts(m, 300, 200));
        assertEquals("0,0 300x156 | 0,168 300x0 | 312,0 0x0", parts(m, 0, 0));
    }

    @Test
    void eScreen4ListCard() {
        base();
        MainScreen m = screen();
        data.changed();
        Snap.layOut(m, 804, 554);
        JComponent head = (JComponent) m.listTitle.getParent();
        assertEquals(new Insets(0, 0, 8, 0), head.getInsets());
        assertEquals(16, SwingUtilities.convertRectangle(head.getParent(), head.getBounds(), m.getComponent(2)).x);
        assertEquals(14, SwingUtilities.convertRectangle(head.getParent(), head.getBounds(), m.getComponent(2)).y);
        assertEquals(Theme.heavy(19) + " 20 8", m.listTitle.getFont() + " "
                + m.listTitle.getIcon().getIconWidth() + " " + m.listTitle.getIconTextGap());
        assertEquals(Theme.bold(13) + " 14 6 " + new Insets(7, 13, 7, 14) + " true",
                m.addButton.getFont() + " " + m.addButton.getIcon().getIconWidth() + " " + m.addButton.getIconTextGap() + " "
                        + m.addButton.getInsets() + " " + m.addButton.getClientProperty(RoundButtonUI.PRIMARY));
        assertFalse(m.sampleBar.isVisible());
        JScrollPane scroll = (JScrollPane) m.rows.getParent().getParent();
        Rectangle scrollBox = SwingUtilities.convertRectangle(scroll.getParent(), scroll.getBounds(), m.getComponent(2));
        assertEquals("16 460 20 31 " + new Insets(0, 0, 0, 0), scrollBox.x + " " + scrollBox.width + " "
                + scroll.getVerticalScrollBarPolicy() + " " + scroll.getHorizontalScrollBarPolicy() + " " + scroll.getInsets());
        assertTrue(scrollBox.height > 100);
        assertFalse(m.quickButton.isEnabled());
        assertEquals(Boolean.TRUE, m.quickButton.getClientProperty(RoundButtonUI.PRIMARY));
        assertEquals(new Insets(8, 16, 8, 16), m.quickButton.getInsets());
        assertEquals(4, m.quickButton.getParent().getComponentCount());
        assertTrue(m.quick.getWidth() > 0 && m.quick.getHeight() >= 40);
        JLabel hint = (JLabel) m.quick.getParent().getComponent(2);
        assertEquals("Enter로 바로 추가, 시간 칩으로 예상 소요 시간을 원클릭 선택 " + Theme.font(11) + " " + Theme.INK_SUB + " 4",
                hint.getText().replace(". 예: 내일 오후 3시 팀 회의", "") + " " + hint.getFont() + " " + hint.getForeground() + " "
                        + hint.getInsets().left);
    }

    @Test
    void eScreen5BeforeNotice() {
        base();
        MainScreen m = screen();
        assertEquals("", m.listTitle.getText());
        assertEquals(0, m.rows.getComponentCount());
        assertTrue(m.sampleBar.isVisible() && m.sampleButton.isVisible());
        assertFalse(m.quickButton.isEnabled());
    }

    @Test
    void eScreen6Titles() {
        MainScreen m = screen();
        data.changed();
        List<String> got = new ArrayList<>(List.of(m.listTitle.getText()));
        for (int day : new int[] {15, 16, 1, 30, 18}) {
            press(m, day);
            got.add(m.listTitle.getText());
        }
        m.calendar.next.doClick();
        press(m, 1);
        got.add(m.listTitle.getText());
        m.calendar.next.doClick();
        press(m, 3);
        got.add(m.listTitle.getText());
        assertEquals(List.of("11월 14일 (토) 할 일, 오늘", "11월 15일 (일) 할 일", "11월 16일 (월) 할 일", "11월 1일 (일) 할 일",
                "11월 30일 (월) 할 일", "11월 18일 (수) 할 일", "12월 1일 (화) 할 일", "1월 3일 (일) 할 일"), got);
    }

    @Test
    void eScreen7PickRedraws() {
        base();
        MainScreen m = screen();
        data.changed();
        String first = rows(m.rows);
        assertEquals("[ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / 끝낸 일 1개 / [x] 빨래", first);
        press(m, 18);
        assertEquals("시각 없는 할 일 / [ ] 가", rows(m.rows));
        press(m, 15);
        assertEquals("아직 일정이 없어요. 작은 계획을 추가해 보세요.", rows(m.rows));
        m.calendar.next.doClick();
        assertEquals("11월 15일 (일) 할 일 아직 일정이 없어요. 작은 계획을 추가해 보세요.", m.listTitle.getText() + " " + rows(m.rows));
        m.calendar.prev.doClick();
        press(m, 14);
        assertEquals("11월 14일 (토) 할 일, 오늘 " + first, m.listTitle.getText() + " " + rows(m.rows));
    }

    /** 일정 시작 알림을 누르면 Tray가 부르는 날 고르기. 그 날의 달로 옮기고 목록을 그 날로 바꾼다(docs/porting/tray.md E-TRAY-3). */
    @Test
    void eTray3ShowDayMovesMonth() {
        base();
        MainScreen m = screen();
        data.changed();
        m.showDay(LocalDate.of(2026, 12, 2));
        assertEquals(List.of(LocalDate.of(2026, 12, 2), "2026년 12월", "12월 2일 (수) 할 일"),
                List.of(m.calendar.selected(), m.calendar.title.getText(), m.listTitle.getText()));
    }

    @Test
    void eScreen8DataChange() {
        base();
        MainScreen m = screen();
        data.changed();
        data.getBook().add(new TaskDraft(Kind.TASK, "새 일", Category.OTHER, LocalDate.of(2026, 11, 14), null, null, 30, "", null,
                null, false, null, null, false));
        data.changed();
        assertEquals("[ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / [ ] 새 일 / 끝낸 일 1개 / [x] 빨래", rows(m.rows));
        DayCell cell = (DayCell) m.calendar.grid.getComponent(19);
        assertEquals("<html><center><b>14</b><br><font size='2' color='" + Theme.hex(Theme.TASK_TEXT) + "'>4개</font></center></html>",
                cell.getText());
    }

    /** 목록 안에서 불투명한 부품 수. */
    private static int opaque(Component root) {
        int n = 0;
        ArrayDeque<Component> left = new ArrayDeque<>(List.of(root));
        while (!left.isEmpty()) {
            Component c = left.pop();
            n += c instanceof JComponent j && j.isOpaque() ? 1 : 0;
            if (c instanceof Container k) {
                left.addAll(List.of(k.getComponents()));
            }
        }
        return n;
    }

    private static BufferedImage paint(MainScreen m) {
        BufferedImage img = new BufferedImage(808, 558, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        m.paint(g);
        g.dispose();
        return img;
    }

    @Test
    void eScreen9Resort() {
        base();
        task("새 일", 11, 14, null, 30, false);
        task("C", 11, 14, null, 30, false);
        MainScreen m = screen();
        data.changed();
        JCheckBox c = (JCheckBox) ((JPanel) ((JPanel) m.rows.getComponent(4)).getComponent(0)).getComponent(0);
        c.doClick();
        m.rows.settle();
        assertEquals("11월 14일 (토) 할 일, 오늘 [ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / [ ] 새 일 / 끝낸 일 2개 / [x] 빨래 / [x] C",
                m.listTitle.getText() + " " + rows(m.rows));
        assertEquals(0, opaque(m.rows));
        noText(m);
        BufferedImage settled = paint(m);
        Theme.clear(m);
        BufferedImage cleared = paint(m);
        assertArrayEquals(Snap.pixels(cleared), Snap.pixels(settled));
        m.rows.doneHead.doClick();
        assertEquals("[ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / [ ] 새 일 / 끝낸 일 2개", rows(m.rows));
    }

    private static void filter(MainScreen m, String name) {
        pill(m, name).doClick();
    }

    private static JToggleButton pill(MainScreen m, String name) {
        ArrayDeque<Component> left = new ArrayDeque<>(List.of(m));
        while (!left.isEmpty()) {
            Component c = left.pop();
            if (c instanceof JToggleButton b && b.getText().startsWith(name)) {
                return b;
            }
            if (c instanceof Container k) {
                left.addAll(List.of(k.getComponents()));
            }
        }
        throw new AssertionError(name);
    }

    /** 거르기를 바꾼 뒤에도 줄에 네모 바탕이 없다(E-SCREEN-9, #803). */
    @Test
    void eScreen9Filter() {
        base();
        MainScreen m = screen();
        data.changed();
        for (String name : List.of("미완료", "마감 임박", "전체")) {
            filter(m, name);
            assertEquals(0, opaque(m.rows), name);
        }
    }

    /** 목록에 보이는 그 할 일의 체크를 누른다. */
    private static void check(MainScreen m, String title) {
        for (Component c : m.rows.getComponents()) {
            if (c instanceof JPanel row && row.getComponent(0) instanceof JPanel p && p.getComponent(0) instanceof JCheckBox b
                    && ((Task) b.getClientProperty(Task.class)).getTitle().equals(title)) {
                b.doClick();
                return;
            }
        }
        throw new AssertionError(title + " 줄이 없다: " + rows(m.rows));
    }

    private void period(String title, int day, int due) {
        period(title, day, due, null);
    }

    private void period(String title, int day, int due, LocalTime at) {
        LocalDate d = LocalDate.of(2026, 11, day);
        tasks.add(new Task("id" + tasks.size(), tasks.size() + 1, Kind.TASK, title, d, at, 30, "", false, Category.OTHER, null, null,
                LocalDate.of(2026, 11, due), d, false, null, 0, 0, null, null));
    }

    /** 06 T-LIST-11: 체크한 줄은 거르기를 켜도 체크하기 전 자리에 머물고 풀 수 있으며, 다 머물면 빠진다(D-88, D-94, #803). */
    @Test
    void tList11CheckedRowStaysUnderFilter() {
        base();
        period("마감", 10, 14);
        period("기간", 10, 17);
        MainScreen m = screen();
        data.changed();
        filter(m, "미완료");
        String open = "[ ] 마감 / [ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / 기간 안에 할 일 / [ ] 기간";
        assertEquals(open, rows(m.rows));
        for (String t : List.of("마감", "보고서", "토익 공부", "기간")) {
            check(m, t);
            assertEquals(open.replace("[ ] " + t, "[x] " + t), rows(m.rows));
            check(m, t);
            assertEquals(open + " false", rows(m.rows) + " " + m.rows.settling());
        }
        check(m, "토익 공부");
        check(m, "기간");
        m.rows.settle();
        assertEquals("[ ] 마감 / [ ] 보고서", rows(m.rows));
    }

    /** 머무는 동안 거르기를 오가도 그 거르기에 든 줄은 체크하기 전 자리에 있다(T-LIST-11). */
    @Test
    void tList11SwitchFilterWhileSettling() {
        base();
        period("마감", 10, 14);
        period("기간", 10, 17);
        MainScreen m = screen();
        data.changed();
        check(m, "토익 공부");
        check(m, "기간");
        filter(m, "마감 임박");
        assertEquals("[ ] 마감 / [x] 기간", rows(m.rows));
        check(m, "마감");
        String due = "[x] 마감 / [x] 기간";
        assertEquals(due, rows(m.rows));
        filter(m, "미완료");
        assertEquals("[x] 마감 / [ ] 보고서 / 시각 없는 할 일 / [x] 토익 공부 / 기간 안에 할 일 / [x] 기간", rows(m.rows));
        filter(m, "마감 임박");
        assertEquals(due, rows(m.rows));
        filter(m, "미완료");
        m.rows.settle();
        assertEquals("[ ] 보고서", rows(m.rows));
        filter(m, "전체");
        assertEquals("[ ] 보고서 / 끝낸 일 4개 / [x] 토익 공부 / [x] 빨래 / [x] 마감 / [x] 기간", rows(m.rows));
    }

    /** 다른 날을 보며 끝낸 기간 할 일은 "미완료"를 켜도 그 목록에서 바로 빠진다(D-66). "마감 임박"은 그날 목록이 아니라 머문다(T-LIST-13). */
    @Test
    void tList11OtherDayPeriodLeaves() {
        period("기간", 10, 17);
        MainScreen m = screen();
        m.showDay(LocalDate.of(2026, 11, 16));
        filter(m, "미완료");
        check(m, "기간");
        assertFalse(rows(m.rows).contains("기간"), rows(m.rows));
    }

    private static List<String> filterTexts(MainScreen m) {
        return List.of("전체", "미완료", "마감 임박").stream().map(n -> pill(m, n).getText()).toList();
    }

    /** 06 T-LIST-12: "마감 임박"은 마감이 오늘부터 사흘 안인 것이고 시각을 정한 것도 든다(D-133, S312). 다른 날을 골라도 오늘부터다. */
    @Test
    void tList12DueSoon() {
        period("A", 14, 14, LocalTime.of(16, 0));
        period("B", 10, 16);
        period("C", 10, 23);
        period("E", 10, 17);
        period("F", 10, 18);
        period("지남", 10, 13);
        task("D", 11, 14, null, 30, false);
        MainScreen m = screen();
        data.changed();
        assertEquals(List.of("전체 6", "미완료 6", "마감 임박 3"), filterTexts(m));
        filter(m, "마감 임박");
        for (int day : new int[] {14, 16, 18, 13}) {
            m.showDay(LocalDate.of(2026, 11, day));
            assertEquals("마감 임박 3 [ ] A / [ ] B / [ ] E", pill(m, "마감 임박").getText() + " " + rows(m.rows));
        }
    }

    /** 막대의 글 가운데 name으로 시작하는 것. 남은 할 일과 예상은 한 줄의 두 글이다. */
    private static String bar(Container c, String name) {
        for (Component k : c.getComponents()) {
            String text = k instanceof JLabel l && l.getText() != null && l.getText().startsWith(name) ? l.getText()
                    : k instanceof Container in ? bar(in, name) : "";
            if (!text.isEmpty()) {
                return text;
            }
        }
        return "";
    }

    private static List<String> counts(MainScreen m) {
        return List.of(bar(m, "남은 할 일 "), bar(m, "예상 "), bar(m, "달성 "), pill(m, "전체").getText(), pill(m, "미완료").getText());
    }

    /** 06 T-LIST-16: 막대의 남은 할 일과 예상은 "기간 안에 할 일"도 센다(D-151). 시각을 정한 기간 할 일은 한 번만 센다. */
    @Test
    void tList16CountsPeriod() {
        for (int i = 0; i < 7; i++) {
            task("할 일" + i, 11, 14, i == 0 ? "09:00" : null, 30, false);
        }
        tasks.add(Tasks.task("놓음", d(14)).seq(8).at("16:00").minutes(30).period(d(10), d(17)).task());
        for (int i = 0; i < 3; i++) {
            task("끝" + i, 11, 14, null, 30, true);
            task("뒤" + i, 11, 16, null, 30, false);
        }
        for (String title : List.of("기간", "기간 둘")) {
            tasks.add(Tasks.task(title, d(10)).seq(tasks.size() + 1).minutes(60).period(d(10), d(17)).task());
        }
        MainScreen m = screen();
        data.changed();
        assertEquals(List.of("남은 할 일 10건", "예상 6시간", "달성 3/11 (27%)", "전체 13", "미완료 10"), counts(m));
        m.showDay(d(16));
        assertEquals(List.of("남은 할 일 5건", "예상 3시간 30분", "달성 0/3 (0%)", "전체 5", "미완료 5"), counts(m));
    }

    /** 06 T-LIST-17: 그날 일이 시각 없는 기간 할 일뿐이면 막대 오른쪽이 비고, 하나도 없으면 "일정 없음"이다(D-151). */
    @Test
    void tList17OnlyPeriod() {
        for (String title : List.of("기간", "기간 둘")) {
            tasks.add(Tasks.task(title, d(10)).seq(tasks.size() + 1).minutes(60).period(d(10), d(17)).task());
        }
        MainScreen m = screen();
        data.changed();
        for (int day : new int[] {14, 15}) {
            m.showDay(d(day));
            assertEquals(List.of("남은 할 일 2건", "예상 2시간", "", "전체 2", "미완료 2"), counts(m));
            assertEquals("", bar(m, "일정 없음"));
        }
        m.showDay(d(25));
        assertEquals(List.of("남은 할 일 0건", "예상 0분", "", "전체 0", "미완료 0"), counts(m));
        assertEquals("일정 없음", bar(m, "일정 없음"));
    }

    /** "마감 임박"을 누르고 마감이 가까운 기간 할 일 둘 가운데 하나를 끝내 내려보낸 홈 화면. */
    private MainScreen dueOneDone() {
        period("B", 10, 16);
        period("E", 10, 17);
        MainScreen m = screen();
        data.changed();
        filter(m, "마감 임박");
        check(m, "E");
        m.rows.settle();
        return m;
    }

    /** 06 T-LIST-12: "마감 임박"의 수는 끝낸 일을 세지 않는다. */
    @Test
    void tList12CountSkipsDone() {
        assertEquals("마감 임박 1", pill(dueOneDone(), "마감 임박").getText());
    }

    /** 06 T-LIST-12: "마감 임박"의 목록은 끝낸 일을 보이지 않는다. */
    @Test
    void tList12RowsSkipDone() {
        assertEquals("[ ] B", rows(dueOneDone().rows));
    }

    /** 06 T-LIST-12: 거르기에 맞는 것이 없으면 거르기의 글이다(S310, S325). 일정이 없는 날의 "마감 임박"도 같다(S368). */
    @Test
    void tList12EmptyTexts() {
        period("C", 10, 23);
        task("D", 11, 14, null, 30, false);
        MainScreen m = screen();
        data.changed();
        filter(m, "마감 임박");
        assertEquals("마감이 가까운 할 일이 없어요", rows(m.rows));
        filter(m, "미완료");
        check(m, "C");
        check(m, "D");
        assertTrue(rows(m.rows).contains("[x] D"), rows(m.rows));
        m.rows.settle();
        assertEquals("남은 할 일이 없어요", rows(m.rows));
        m.showDay(LocalDate.of(2026, 11, 24));
        for (String name : List.of("전체", "미완료")) {
            filter(m, name);
            assertEquals("아직 일정이 없어요. 작은 계획을 추가해 보세요.", rows(m.rows));
        }
        filter(m, "마감 임박");
        assertEquals("마감이 가까운 할 일이 없어요", rows(m.rows));
    }

    /** T-LIST-13의 네 일과 빨래. 오늘이 11-14라 날마다 나흘 이르다. */
    private MainScreen dueScreen() {
        period("과제", 10, 17);
        period("보고서", 15, 16, LocalTime.of(14, 0));
        period("발표 자료", 15, 16);
        period("독후감", 10, 16);
        task("빨래", 11, 14, null, 30, false);
        MainScreen m = screen();
        data.changed();
        filter(m, "마감 임박");
        return m;
    }

    /** 줄의 글자를 놓인 순서로. HTML은 글만 남긴다. */
    private static String face(Container row) {
        StringBuilder b = new StringBuilder();
        for (Component c : row.getComponents()) {
            String text = c instanceof JLabel l ? l.getText() : c instanceof AbstractButton k ? k.getText() : null;
            if (text != null && !text.isEmpty()) {
                b.append(text.replaceAll("<[^>]*>", "")).append("|");
            } else if (c instanceof Container k) {
                b.append(face(k));
            }
        }
        return b.toString();
    }

    /** 06 T-LIST-13: 고른 날과 관계없이 마감이 가까운 것부터이고 오늘 목록에 없는 일은 정한 날과 시각이나 기간을 보인다(D-140). */
    @Test
    void tList13AnyDay() {
        MainScreen m = dueScreen();
        for (int day : new int[] {14, 15, 21}) {
            m.showDay(LocalDate.of(2026, 11, day));
            assertEquals("마감 임박 4 [ ] 독후감 / [ ] 보고서 / [ ] 발표 자료 / [ ] 과제", pill(m, "마감 임박").getText() + " " + rows(m.rows));
            assertEquals(List.of("독후감|시각 정하기|30분|~11/16까지|", "보고서|11/15 14:00|30분|~11/16까지|",
                    "발표 자료|시각 정하기|30분|11/15~11/16|", "과제|시각 정하기|30분|~11/17까지|"),
                    List.of(m.rows.getComponents()).stream().map(c -> face((Container) c)).toList());
        }
    }

    /** 06 T-LIST-13: 못 끝낸 계획(D-67)은 오늘 줄이고 시각 알약에 지난 시각이 없다. 오늘로 정한 것은 시각이 있다. */
    @Test
    void tList13MissedPlanHasNoTime() {
        period("놓친 계획", 13, 17, LocalTime.of(10, 0));
        period("오늘 계획", 14, 17, LocalTime.of(10, 0));
        MainScreen m = screen();
        data.changed();
        filter(m, "마감 임박");
        List<String> faces = List.of(m.rows.getComponents()).stream().map(c -> face((Container) c)).toList();
        assertEquals(List.of("오늘 계획|10:00~10:30", "놓친 계획|시각 정하기"),
                faces.stream().map(f -> String.join("|", List.of(f.split("[|]")).subList(0, 2))).toList());
    }

    /** 06 T-LIST-14: 오늘이 아닌 날을 고르면 오늘 일의 시각 알약에도 날이 보이고 오늘로 돌아오면 없다(D-142). 다른 글은 그대로다. */
    @Test
    void tList14OtherDayShowsToday() {
        period("통계 과제", 14, 16, LocalTime.of(10, 0));
        LocalDate today = LocalDate.of(2026, 11, 14);
        tasks.add(new Task("id1", 2, Kind.TASK, "밤 공부", today, LocalTime.of(0, 30), 30, "", true, Category.OTHER, null, null,
                LocalDate.of(2026, 11, 16), today, false, null, 0, 0, null, null));
        period("보고서", 15, 16, LocalTime.of(14, 0));
        period("놓친 계획", 13, 16, LocalTime.of(9, 0));
        period("독후감", 10, 16);
        MainScreen m = screen();
        data.changed();
        filter(m, "마감 임박");
        for (int day : new int[] {14, 21, 13, 14}) {
            m.showDay(LocalDate.of(2026, 11, day));
            List<String> faces = List.of(m.rows.getComponents()).stream().map(c -> face((Container) c)).toList();
            boolean now = day == 14;
            assertEquals(List.of("통계 과제|" + (now ? "10:00~10:30" : "11/14 10:00"),
                    "밤 공부|" + (now ? "00:30~01:00(다음 날)" : "11/14 00:30(다음 날)"), "놓친 계획|시각 정하기", "독후감|시각 정하기",
                    "보고서|11/15 14:00"), faces.stream().map(f -> String.join("|", List.of(f.split("[|]")).subList(0, 2))).toList());
            assertEquals("놓친 계획|시각 정하기|30분|~11/16까지 13일에 하려던 일|", faces.get(2));
        }
    }

    /** 06 T-LIST-13: 다른 날을 고른 채 체크하면 바로 저장되고 1.5초 머문 뒤 빠지며 그 사이에 풀 수 있다(S360, S367). */
    @Test
    void tList13CheckStays() {
        MainScreen m = dueScreen();
        m.showDay(LocalDate.of(2026, 11, 21));
        String open = rows(m.rows);
        check(m, "보고서");
        assertEquals("마감 임박 3 " + open.replace("[ ] 보고서", "[x] 보고서"), pill(m, "마감 임박").getText() + " " + rows(m.rows));
        assertEquals(LocalDate.of(2026, 11, 14), tasks.get(1).getDoneDay());
        check(m, "보고서");
        assertEquals("마감 임박 4 " + open, pill(m, "마감 임박").getText() + " " + rows(m.rows));
        check(m, "보고서");
        m.rows.settle();
        assertEquals(open.replace(" / [ ] 보고서", ""), rows(m.rows));
        m.showDay(LocalDate.of(2026, 11, 14));
        filter(m, "전체");
        assertTrue(rows(m.rows).endsWith("끝낸 일 1개 / [x] 보고서"), rows(m.rows));
    }

    /** "전체"로 다른 날을 보다 "마감 임박"에서 오늘로 옮겨 체크한 줄도 "전체"로 돌아가면 그날 목록의 체크하기 전 자리에 머문다. 지워진 일은 다시 그릴 때 빠진다. */
    @Test
    void tList13BackToAllAndDeleted() {
        MainScreen m = dueScreen();
        filter(m, "전체");
        m.showDay(LocalDate.of(2026, 11, 21));
        filter(m, "마감 임박");
        m.showDay(LocalDate.of(2026, 11, 14));
        check(m, "과제");
        filter(m, "전체");
        assertEquals("시각 없는 할 일 / [ ] 빨래 / 기간 안에 할 일 / [x] 과제 / [ ] 독후감", rows(m.rows));
        filter(m, "마감 임박");
        data.getBook().delete(tasks.get(1), DeleteScope.ONLY_THIS);
        data.changed();
        assertEquals("마감 임박 2 [ ] 독후감 / [ ] 발표 자료 / [x] 과제", pill(m, "마감 임박").getText() + " " + rows(m.rows));
    }

    /** 06 T-LIST-13: 시각 알약은 줄의 날(오늘 목록에 있으면 오늘, 아니면 정한 날이나 기간 첫날)로 연다. */
    @Test
    void tList13TimePillDay() {
        MainScreen m = dueScreen();
        m.showDay(LocalDate.of(2026, 11, 21));
        List<String> opened = new ArrayList<>();
        m.onTime = (t, day, at, by) -> opened.add(t.getTitle() + " " + day.getDayOfMonth());
        for (Component row : m.rows.getComponents()) {
            ((AbstractButton) ((Container) ((Container) row).getComponent(2)).getComponent(0)).doClick();
        }
        assertEquals(List.of("독후감 14", "보고서 15", "발표 자료 15", "과제 14"), opened);
    }

    /** 06 T-SAVE-7: 저장 실패 창이 뜰 때 뒤 목록은 체크하기 전 모습이다(D-135, S317). */
    @Test
    void tSave7RevertedBehindErrorWindow() {
        base();
        MainScreen m = screen();
        data.changed();
        String before = rows(m.rows);
        List<String> seen = new ArrayList<>();
        failed = () -> seen.add(rows(m.rows));
        for (Component c : m.rows.getComponents()) {
            if (c instanceof JPanel row && row.getComponent(0) instanceof JPanel p && p.getComponent(0) instanceof JCheckBox b
                    && ((Task) b.getClientProperty(Task.class)).getTitle().equals("토익 공부")) {
                b.doClick();
            }
        }
        assertEquals(List.of(before), seen);
        assertEquals(before, rows(m.rows));
    }

    /** 운영체제마다 픽셀이 다른 글을 빼려고 배치한 뒤 라벨과 버튼의 글을 비우고 줄 제목 칸을 감추고 달력 칸 글을 뺀다. */
    private static void noText(MainScreen m) {
        Snap.layOut(m, 804, 554);
        Snap.blank(m);
        for (Component c : m.rows.getComponents()) {
            if (c instanceof JPanel row) {
                row.getComponent(1).setVisible(false);
            }
        }
        for (Component c : m.calendar.grid.getComponents()) {
            if (c instanceof DayCell d) {
                d.blankText();
            }
        }
    }

    /** 글을 빼고 그린 뒤 펫 카드 오른쪽 열과 빠른 추가 칸 글 자리를 덮어 기준 그림과 견준다. */
    private static void looks(String name, MainScreen m) throws IOException {
        noText(m);
        BufferedImage img = paint(m);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xFF00FF));
        Rectangle f = new Rectangle(1, 1, m.pet.getWidth() - 2, m.pet.getHeight() - 4);
        Rectangle tile = PetCardArt.avatarRect(f);
        int x = tile.x + tile.width + PetCardArt.GAP;
        g.fillRect(x, f.y, f.x + f.width - x, f.height);
        Rectangle q = SwingUtilities.convertRectangle(m.quick.getParent(), m.quick.getBounds(), m);
        g.fillRect(q.x + 38, q.y + 4, q.width - 52, q.height - 11);
        g.dispose();
        Snap.assertLooksLikePrototype("home-" + name, img);
    }

    @Test
    void eScreen10Pictures() throws IOException {
        base();
        MainScreen m = screen();
        data.changed();
        Snap.layOut(m, 804, 554);
        Rectangle mainScroll = SwingUtilities.convertRectangle(m.rows.getParent().getParent().getParent(),
                m.rows.getParent().getParent().getBounds(), m.getComponent(2));
        looks("main", m);
        MainScreen s = screen();
        s.samples = () -> true;
        data.changed();
        Snap.layOut(s, 804, 554);
        assertTrue(s.sampleBar.isVisible() && s.sampleButton.isVisible());
        assertEquals(Theme.bold(12) + " " + new Insets(4, 10, 5, 10), s.sampleButton.getFont() + " " + s.sampleButton.getInsets());
        Rectangle sampleScroll = SwingUtilities.convertRectangle(s.rows.getParent().getParent().getParent(),
                s.rows.getParent().getParent().getBounds(), s.getComponent(2));
        assertTrue(sampleScroll.y > mainScroll.y && sampleScroll.height < mainScroll.height);
        looks("sample", s);
    }

    @Test
    void eScreen11QuickLimit() {
        MainScreen m = screen();
        List<String> got = new ArrayList<>();
        for (String in : new String[] {"a".repeat(101), "가".repeat(101), "😀".repeat(101)}) {
            m.quick.setText(in);
            got.add(m.quick.getText().codePointCount(0, m.quick.getText().length()) + " " + m.quick.getText().length());
        }
        m.quick.setText("a".repeat(100));
        m.quick.setCaretPosition(50);
        m.quick.replaceSelection("b");
        got.add(m.quick.getText().contains("b") + "");
        m.quick.setText("a".repeat(98));
        m.quick.setCaretPosition(98);
        m.quick.replaceSelection("xyz");
        got.add(m.quick.getText().substring(95));
        m.quick.setText("a".repeat(100));
        m.quick.select(10, 20);
        m.quick.replaceSelection("가나다");
        got.add(m.quick.getText().length() + " " + m.quick.getText().substring(8, 15));
        assertEquals(List.of("100 100", "100 100", "100 200", "false", "aaaxy", "93 aa가나다aa"), got);
    }

    @Test
    void eScreen12AddDims() {
        MainScreen m = screen();
        List<Boolean> got = new ArrayList<>();
        for (String in : new String[] {"", " ", " \t ", "\u3000", "\n", "가", " 가 ", ""}) {
            m.quick.setText(in);
            got.add(m.quickButton.isEnabled());
        }
        assertEquals(List.of(false, false, false, false, false, true, true, false), got);
    }

    /** 넣는 일과 그 경계는 QuickAddTest(docs/porting/quick-add.md C4a)가 본다. 처음 함수는 넣지 않는다. */
    @Test
    void eScreen13QuickListeners() {
        base();
        MainScreen m = screen();
        data.changed();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        m.quickButton.doClick();
        assertEquals("새 일 1 1 " + "[ ] 보고서 / 시각 없는 할 일 / [ ] 토익 공부 / 끝낸 일 1개 / [x] 빨래", m.quick.getText() + " "
                + m.quick.getActionListeners().length + " " + m.quickButton.getActionListeners().length + " " + rows(m.rows));
    }

    @Test
    void eScreen14Functions() {
        base();
        MainScreen m = screen();
        data.changed();
        JPanel east = (JPanel) ((JPanel) m.rows.getComponent(0)).getComponent(2);
        Runnable all = () -> {
            for (int i : new int[] {2, 3, 0}) {
                ((AbstractButton) east.getComponent(i)).doClick();
            }
            m.sampleButton.doClick();
            m.pet.getActionMap().get("open").actionPerformed(null);
            m.addButton.doClick();
        };
        all.run();
        List<String> heard = new ArrayList<>();
        m.onEdit = (t, by) -> heard.add("수정 " + t.getTitle());
        m.onDelete = (t, by) -> heard.add("삭제 " + t.getTitle());
        m.onTime = (t, day, at, by) -> heard.add("시각 " + t.getTitle() + " " + day + " " + (at == east.getComponent(0)));
        m.clearSamples = () -> heard.add("예시 지우기");
        m.openCharacter = () -> heard.add("캐릭터 창");
        m.openAdd = (day, from) -> heard.add("일정 추가 " + day);
        all.run();
        press(m, 18);
        m.addButton.doClick();
        assertEquals(List.of("수정 보고서", "삭제 보고서", "시각 보고서 2026-11-14 true", "예시 지우기", "캐릭터 창", "일정 추가 2026-11-14",
                "일정 추가 2026-11-18"), heard);
    }

    @Test
    void quickAddPlaceholderMatchesOsShortcut() {
        base();
        String prev = System.getProperty("os.name");
        try {
            System.setProperty("os.name", "Mac OS X");
            assertEquals("할 일을 쓰고 Enter (⌘K)", screen().quick.placeholder());
            System.setProperty("os.name", "Windows 11");
            assertEquals("할 일을 쓰고 Enter (Ctrl+K)", screen().quick.placeholder());
            System.setProperty("os.name", "Linux");
            assertEquals("할 일을 쓰고 Enter (Ctrl+K)", screen().quick.placeholder());
        } finally {
            if (prev == null) {
                System.clearProperty("os.name");
            } else {
                System.setProperty("os.name", prev);
            }
        }
    }
}
