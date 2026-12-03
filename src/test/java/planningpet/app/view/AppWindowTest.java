package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Motion;
import planningpet.common.view.NavRail;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.view.PetArt;

/**
 * 앱의 창 틀. 번호는 docs/porting/frame.md 2절. 기준 그림은 프로토타입 App을 Theme.install 뒤에 만들어 글을 모두 비우고
 * 그렸다. 창(JFrame)은 headless 검사에서 만들 수 없어 창 내용과 창 아이콘을 그려 맞춘다.
 */
class AppWindowTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private LocalDateTime now = LocalDateTime.of(2026, 11, 16, 10, 0);
    private final AppData data = new AppData(new Clock() {
        public ZoneId getZone() { return ZONE; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return now.atZone(ZONE).toInstant(); }
    });

    private final List<String> errors = new ArrayList<>();
    private boolean failing;
    private final AppController app = new AppController(data, new DataStore() {
        public LoadResult load() { return LoadResult.firstRun(); }
        public void save(AppData d) throws IOException {
            if (failing) {
                throw new IOException("디스크가 찼다");
            }
        }
    }, errors::add);

    private AppWindow window() {
        return new AppWindow(data, app);
    }

    private static List<Object> shown(AppWindow w) {
        return List.of(w.streak.getText(), w.points.getText(), w.attend.getText(), w.attend.isEnabled());
    }

    private static List<Object> shown(String streak, String points, String attend, boolean enabled) {
        return List.of("<html>연속 접속 <b>" + streak + "</b></html>", "<html>보유 <b>" + points + "</b></html>", attend, enabled);
    }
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

    /** 프로토타입 기준 그림처럼 Main.create의 clear를 걸고 모든 글을 비운 뒤 그린다. install은 검사마다 되돌린다. */
    private static void looksLikePrototype(String name, AppWindow w, int width, int height) throws IOException {
        Theme.clear(w.root());
        w.streak.set("", "");
        w.points.set("", "");
        Snap.blank(w.root());
        Snap.assertLaidOutLooksLikePrototype(name, w.root(), width, height);
    }
    @Test
    void eWin4BeforeFirstNotice() {
        assertEquals(List.of("", "", "", true), shown(window()));
    }

    @Test
    void eWin5ValueTexts() {
        AppWindow w = window();
        int[][] cases = {{0, 0}, {1, 1}, {365, 1234567}, {Integer.MAX_VALUE, Integer.MAX_VALUE}, {1, -10}, {1, Integer.MIN_VALUE}};
        String[][] want = {{"0일", "0P"}, {"1일", "1P"}, {"365일", "1,234,567P"}, {"2147483647일", "2,147,483,647P"},
            {"1일", "-10P"}, {"1일", "-2,147,483,648P"}};
        for (int i = 0; i < cases.length; i++) {
            data.setStreak(cases[i][0]);
            data.setPoints(cases[i][1]);
            data.changed();
            assertEquals(shown(want[i][0], want[i][1], "출석 +20P", true), shown(w));
        }
    }

    @Test
    void eWin6AttendanceDay() throws IOException {
        AppWindow w = window();
        data.setAttendanceDay(LocalDate.of(2026, 11, 15));
        data.changed();
        assertEquals(shown("0일", "0P", "출석 +20P", true), shown(w));
        data.setAttendanceDay(LocalDate.of(2026, 11, 17));
        data.changed();
        assertEquals(shown("0일", "0P", "출석 +20P", true), shown(w));
        data.setAttendanceDay(LocalDate.of(2026, 11, 16));
        data.changed();
        assertEquals(shown("0일", "0P", "출석 완료", false), shown(w));
        looksLikePrototype("frame-attended", w, 1000, 680);
    }

    @Test
    void eWin7PressAttend() {
        data.addPet(new PetState(PetKind.CAT, "나비"));
        AppWindow w = window();
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        w.attend.doClick();
        assertEquals(List.of(20, LocalDate.of(2026, 11, 16), "출석했어! +20P", 1),
                List.of(data.getPoints(), data.getAttendanceDay(), app.getBubble().getLine(), heard[0]));
        assertEquals(shown("0일", "20P", "출석 완료", false), shown(w));
    }

    @Test
    void eWin10AttendNotSaved() {
        data.addPet(new PetState(PetKind.CAT, "나비"));
        AppWindow w = window();
        data.setPoints(30);
        data.changed();
        failing = true;
        w.attend.doClick();
        assertEquals(List.of(30, List.of("출석 저장에 실패해서 바꾸기 전으로 돌렸어요.")), List.of(data.getPoints(), errors));
        assertEquals(null, data.getAttendanceDay());
        assertEquals(shown("0일", "30P", "출석 +20P", true), shown(w));
    }

    @Test
    void eWin8EndOfAppDay() {
        AppWindow w = window();
        data.setAttendanceDay(LocalDate.of(2026, 11, 16));
        now = LocalDateTime.of(2026, 11, 17, 3, 59);
        data.changed();
        assertEquals(shown("0일", "0P", "출석 완료", false), shown(w));
        now = LocalDateTime.of(2026, 11, 17, 4, 0);
        data.changed();
        assertEquals(shown("0일", "0P", "출석 +20P", true), shown(w));
    }

    @Test
    void eWin9RedrawWithoutNotice() {
        AppWindow w = window();
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        data.setStreak(3);
        w.redraw();
        assertEquals(List.of(shown("3일", "0P", "출석 +20P", true), 0), List.of(shown(w), heard[0]));
    }

    private static Component at(Component c, int... path) {
        for (int i : path) {
            c = ((Container) c).getComponent(i);
        }
        return c;
    }

    @Test
    void eWin1Bounds() {
        AppWindow w = window();
        assertEquals(new Dimension(AppWindow.DEFAULT_WIDTH, AppWindow.DEFAULT_HEIGHT), w.root().getPreferredSize());
        w.root().setSize(1000, 680);
        w.root().doLayout();
        assertEquals(new Rectangle(10, 10, AppWindow.SIDEBAR_WIDTH, 660), at(w.root(), 0).getBounds());
        assertEquals(new Rectangle(198, 10, 792, 660), at(w.root(), 1).getBounds());
        assertEquals(new Dimension(38, 38), at(w.root(), 0, 0, 0).getPreferredSize());
    }

    @Test
    void eWin1UsualWindow() throws IOException {
        looksLikePrototype("frame-1000x680", window(), 1000, 680);
    }

    @Test
    void eWin2LargerAndSmallerWindow() throws IOException {
        looksLikePrototype("frame-1366x768", window(), 1366, 768);
        looksLikePrototype("frame-2560x1440", window(), 2560, 1440);
        looksLikePrototype("frame-600x400", window(), 600, 400);
    }

    /** 사이드바 로고 얼굴 자리(38x38)는 둥근 MINT_PALE 엠블럼 안에 PetArt.drawLogo를 그린다. */
    @Test
    void eLogo6SidebarFace() {
        Component face = at(window().root(), 0, 0, 0);
        face.setSize(38, 38);
        BufferedImage got = new BufferedImage(38, 38, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = got.createGraphics();
        face.paint(g);
        g.dispose();
        BufferedImage want = new BufferedImage(38, 38, BufferedImage.TYPE_INT_ARGB);
        Graphics2D wg = want.createGraphics();
        wg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        wg.setColor(Theme.MINT_PALE);
        wg.fillRoundRect(0, 0, 38, 38, 10, 10);
        wg.setColor(Theme.MINT_LINE);
        wg.drawRoundRect(0, 0, 37, 37, 10, 10);
        PetArt.drawLogo(wg, 3, 3.0, 32, 32);
        wg.dispose();
        assertArrayEquals(Snap.pixels(want), Snap.pixels(got));
    }

    @Test
    void eWin3ZeroSize() throws IOException {
        looksLikePrototype("frame-0x0", window(), 0, 0);
    }

    @Test
    void eWin12LogoWordsAndAttendButton() {
        AppWindow w = window();
        JLabel name = (JLabel) at(w.root(), 0, 0, 1, 0);
        JLabel en = (JLabel) at(w.root(), 0, 0, 1, 1);
        assertEquals(List.of("플래닝펫", Theme.heavy(16), Theme.INK, SwingConstants.LEFT),
                List.of(name.getText(), name.getFont(), name.getForeground(), name.getHorizontalAlignment()));
        assertEquals(List.of("Planning Pet", Theme.font(11), Theme.INK_SUB, SwingConstants.LEFT),
                List.of(en.getText(), en.getFont(), en.getForeground(), en.getHorizontalAlignment()));
        assertEquals(List.of(Boolean.TRUE, Theme.bold(12), new java.awt.Insets(6, 12, 7, 12)),
                List.of(w.attend.getClientProperty(RoundButtonUI.PRIMARY), w.attend.getFont(), w.attend.getInsets()));
    }

    /** 05 창 구조의 메뉴 다섯에 아이콘 표에 없는 이름 하나를 더한 창. */
    private AppWindow withScreens() {
        AppWindow w = window();
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정", "모름")) {
            w.addScreen(name, "", new JPanel());
        }
        return w;
    }

    private static int[] pixels(Icon icon) {
        BufferedImage img = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        icon.paintIcon(null, img.getGraphics(), 0, 0);
        return img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
    }

    @Test
    void eWin13AddScreens() {
        AppWindow w = withScreens();
        Component[] nav = ((Container) at(w.root(), 0, 1, 0)).getComponents();
        assertEquals(6, nav.length);
        for (int i = 0; i < nav.length; i++) {
            JToggleButton b = (JToggleButton) nav[i];
            assertEquals(List.of(i == 0, i == 0 ? Theme.bold(15) : Theme.font(15), 10, 19), List.of(b.isSelected(), b.getFont(), b.getIconTextGap(),
                    b.getIcon().getIconWidth()), b.getText());
        }
        assertEquals("홈", w.current());
        assertArrayEquals(pixels(Icons.icon(Icons.Kind.GEAR, 19, Theme.ICON)), pixels(((JToggleButton) nav[4]).getIcon()));
        assertArrayEquals(pixels(Icons.icon(Icons.Kind.PAW, 19, Theme.ICON)), pixels(((JToggleButton) nav[5]).getIcon()));
    }

    /** 프로토타입 기준 그림과 같은 창: 부제는 빈 글, 나의 방은 200x62 카드, 통계는 빈 패널을 오른쪽에 둔다. */
    private AppWindow pictured(String shown) {
        AppWindow w = window();
        w.addScreen("홈", "", new JPanel());
        w.addScreen("일정관리", "", new JPanel());
        Card room = new Card(new java.awt.BorderLayout(), 18);
        room.setPreferredSize(new Dimension(200, 62));
        w.addScreen("나의 방", "", new JPanel(), room);
        w.addScreen("통계", "", new JPanel(), new JPanel());
        w.addScreen("설정", "", new JPanel());
        data.changed();
        w.show(shown);
        return w;
    }

    private static Component visible(Component cards) {
        for (Component c : ((Container) cards).getComponents()) {
            if (c.isVisible()) {
                return c;
            }
        }
        return null;
    }

    @Test
    void eWin14ShowScreen() throws IOException {
        looksLikePrototype("frame-home", pictured("홈"), 1000, 680);
        looksLikePrototype("frame-room", pictured("나의 방"), 1000, 680);
        AppWindow w = withScreens();
        JPanel room = new JPanel();
        w.addScreen("방 카드", "", new JPanel(), room);
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        Component[] nav = ((Container) at(w.root(), 0, 1, 0)).getComponents();
        ((JToggleButton) nav[6]).doClick();
        assertEquals(List.of("방 카드", 0, room), List.of(w.current(), heard[0], at(visible(at(w.root(), 1, 0, 1)), 0)));
        for (int i = 0; i < nav.length; i++) {
            assertEquals(i == 6, ((JToggleButton) nav[i]).isSelected());
        }
        ((JToggleButton) nav[1]).doClick(); // 자기 카드가 없는 화면은 공통 카드 둘(연속 접속, 보유)로 돌아온다.
        assertEquals(List.of("일정관리", 2), List.of(w.current(), ((Container) visible(at(w.root(), 1, 0, 1))).getComponentCount()));
    }

    /** NAV-1, NAV-6(docs/porting/frame.md "사이드바 움직임(#719)"). 고른 상태와 본문은 누른 순간 바뀐다. 같은 메뉴는 onShow만 부른다. */
    @Test
    void nav1ChoiceAndBodyChangeAtOnce() {
        AppWindow w = withScreens();
        int[] shownHome = {0};
        w.onShow("홈", () -> shownHome[0]++);
        Component[] nav = ((Container) at(w.root(), 0, 1, 0)).getComponents();
        ((JToggleButton) nav[0]).doClick();
        assertEquals(List.of(1, 2.0, "홈"), List.of(shownHome[0], NavRail.lift((JToggleButton) nav[0]), w.current()));
        ((JToggleButton) nav[3]).doClick();
        assertEquals(List.of("통계", true, false), List.of(w.current(), ((JToggleButton) nav[3]).isSelected(),
                ((JToggleButton) nav[0]).isSelected()));
        assertEquals(visible(at(w.root(), 1, 1)), ((Container) at(w.root(), 1, 1)).getComponent(3));
    }

    /** NAV-7: 단축키(ActionMap의 "nav-4")로 옮겨도 메뉴를 누른 것과 같이 미끄러진다. */
    @Test
    void nav7ShortcutSlides() {
        long[] clock = {0};
        AppWindow w = new AppWindow(data, app, new Motion(() -> clock[0], false));
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            w.addScreen(name, "", new JPanel());
        }
        Snap.layOut(w.root(), 1000, 680);
        NavRail rail = (NavRail) at(w.root(), 0, 1, 0);
        rail.shown = () -> true;
        w.root().getActionMap().get("nav-4").actionPerformed(null);
        Component[] nav = rail.getComponents();
        assertEquals(List.of("통계", (double) nav[0].getY()), List.of(w.current(), rail.pillY()));
        clock[0] = 90_000_000L;
        w.motion().tick();
        assertEquals(nav[0].getY() + (nav[3].getY() - nav[0].getY()) * Motion.standard(90.0 / 240), rail.pillY(), 1e-9);
        assertEquals(Theme.bold(15), nav[3].getFont());
    }

    @Test
    void eWin15UnknownScreen() {
        AppWindow w = withScreens();
        w.show("나의 방");
        Component screen = visible(at(w.root(), 1, 1));
        w.show("없는 화면");
        Component[] nav = ((Container) at(w.root(), 0, 1, 0)).getComponents();
        assertEquals(List.of("없는 화면", true, false, screen), List.of(w.current(), ((JToggleButton) nav[2]).isSelected(),
                ((JToggleButton) nav[0]).isSelected(), visible(at(w.root(), 1, 1))));
    }

    @Test
    void eWin16SubtitleWidth() {
        String text = "나만의 공간을 꾸미고, 반려동물과 함께 시간을 보내요!";
        String two = "<html>나만의 공간을 꾸미고,<br>반려동물과 함께 시간을 보내요!</html>";
        AppWindow w = window();
        w.addScreen("나의 방", text, new JPanel());
        JLabel sub = (JLabel) at(w.root(), 1, 0, 0, 0, 1, 1);
        int full = sub.getFontMetrics(Theme.font(13)).stringWidth(text);
        int small = sub.getFontMetrics(Theme.font(12)).stringWidth(text);
        Object[][] want = {{full, text, 13}, {full - 1, text, 12}, {small, text, 12},
            {small - 1, two, 12}, {0, two, 12}, {full, text, 13}};
        for (Object[] row : want) {
            sub.setBounds(0, 0, (int) row[0], 20);
            assertEquals(List.of(row[1], row[2], false), List.of(sub.getText(), sub.getFont().getSize(), sub.getIcon() != null),
                    "폭 " + row[0]);
        }
    }

    @Test
    void eWin17TwoLines() {
        String[][] want = {{"", ""}, {"가", "가"}, {"가 나", "<html>가<br>나</html>"}, {"띄어쓰기없는부제", "띄어쓰기없는부제"},
            {" 앞", "<html><br>앞</html>"}, {"뒤 ", "<html>뒤<br></html>"}, {"가 나 다 라", "<html>가 나<br>다 라</html>"}};
        for (String[] row : want) {
            assertEquals(row[1], AppWindow.twoLines(row[0]), row[0]);
        }
    }

    /** docs/porting/pick.md의 E-SFAIL-1. 창은 headless에서 띄울 수 없어 창 내용과 제목을 본다. */
    @Test
    void eSfail1SaveFailedPane() {
        String text = "반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요.";
        JOptionPane pane = AppWindow.savePane(text);
        assertEquals(List.of(text, JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION, List.of("확인"), "확인"),
                List.of(pane.getMessage(), pane.getMessageType(), pane.getOptionType(), List.of(pane.getOptions()),
                        pane.getInitialValue()));
        assertEquals("저장하지 못했어요", AppWindow.SAVE_FAILED);
    }

    @Test
    void eWin11WindowIcon() throws IOException {
        Snap.assertLooksLikePrototype("frame-icon", AppIcon.image(64));
    }

    /** 창 닫기 버튼의 close가 부른 일(docs/porting/tray.md E-CLOSE-4~6). */
    private List<String> close(boolean... traySupported) {
        List<String> got = new ArrayList<>();
        app.setQuit(() -> got.add("끝내기"));
        AppWindow w = window();
        for (boolean tray : traySupported) {
            w.close(tray, () -> got.add("숨기기"), () -> got.add("안내"));
        }
        return got;
    }

    @Test
    void eClose4FirstCloseHidesWithNotice() {
        assertEquals(List.of("숨기기", "안내"), close(true));
    }

    @Test
    void eClose5SecondCloseHidesOnly() {
        assertEquals(List.of("숨기기", "안내", "숨기기"), close(true, true));
    }

    @Test
    void eClose6NoTrayQuits() {
        assertEquals(List.of("끝내기"), close(false));
    }

    /** 둘러보는 중에만 "설정" 바로 아래에 같은 줄 모양의 단추가 있다. 메뉴 고르기는 전과 같다(D-153). */
    @Test
    void E_TOUR_6_endButton() {
        AppWindow w = window();
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            w.addScreen(name, "", new JPanel());
        }
        Snap.layOut(w.root(), 1000, 680);
        assertFalse(w.tourEnd.getParent().isVisible());
        int[] pressed = {0};
        w.onTourEnd = () -> pressed[0]++;
        w.touring = () -> true;
        data.changed();
        for (String name : List.of("홈", "일정관리", "나의 방", "통계", "설정")) {
            w.show(name);
            Snap.layOut(w.root(), 1000, 680);
            JToggleButton last = settingsMenu(w.root());
            Rectangle row = SwingUtilities.convertRectangle(last.getParent(), last.getBounds(), w.root());
            Rectangle end = SwingUtilities.convertRectangle(w.tourEnd.getParent(), w.tourEnd.getBounds(), w.root());
            assertEquals(new Rectangle(row.x, row.y + row.height + 4, row.width, row.height), end);
            assertTrue(w.tourEnd.getPreferredSize().width <= end.width, "글이 잘리지 않는다");
            assertEquals(name, w.current());
        }
        w.tourEnd.doClick();
        assertEquals(List.of(1, "설정"), List.of(pressed[0], w.current()));
        w.touring = () -> false;
        data.changed();
        assertFalse(w.tourEnd.getParent().isVisible());
    }

    /** 메뉴의 마지막 줄 "설정". */
    private static JToggleButton settingsMenu(Container c) {
        for (Component k : c.getComponents()) {
            JToggleButton b = k instanceof JToggleButton t && t.getText().equals("설정") ? t
                    : k instanceof Container n ? settingsMenu(n) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }
}
