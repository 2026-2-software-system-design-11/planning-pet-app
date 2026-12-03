package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** 짧은 글(06 36번). 창 없이 창 내용 1000x680에 두고 시계를 손으로 옮긴다. */
@ExtendWith(ThemeOn.class)
class ShortNotesTest {
    private static final String DELETED = "다른 창에서 지운 할 일이에요";
    private static final String TIME = "다른 창에서 15:00으로 바꾼 것을 16:00으로 바꿨어요";
    private static final String PLACED = "다른 창에서 지워서 놓을 할 일이 없어요";
    private static final String MOVED = "그 사이 다른 창에서 17:00으로 바꿔서 되돌리지 않았어요";
    private final List<String> heard = new ArrayList<>();
    private long now = 7_000_000_000L;
    private final ShortNotes notes = new ShortNotes(() -> now);
    private final JRootPane root = new JRootPane();

    ShortNotesTest() {
        // 이벤트 스레드가 검사와 함께 글을 바꾸지 않게, 시간은 after만 옮기고 처음 크기는 듣기 전에 잡는다.
        notes.timer.setInitialDelay(Integer.MAX_VALUE);
        Snap.layOut(root, 1000, 680);
        notes.on(root);
    }

    /** 지금부터 seconds초 뒤. */
    private void after(double seconds) {
        now += Math.round(seconds * 1e9);
        notes.tick();
    }

    /** 보이는 글, 아래부터. 놓인 자리가 가운데이고 바로 위인지도 본다. */
    private List<String> texts() {
        int bottom = root.getHeight() - 12;
        for (ShortNotes.Note n : notes.notes) {
            int w = n.getPreferredSize().width;
            int h = n.getPreferredSize().height;
            assertEquals(List.of((root.getWidth() - w) / 2, bottom - h, w, h), List.of(n.getX(), n.getY(), n.getWidth(), n.getHeight()));
            bottom -= h;
        }
        assertEquals(notes.notes.size() + 1, root.getLayeredPane().getComponentCount(), "창 내용과 글뿐이다");
        assertEquals(!notes.notes.isEmpty(), notes.timer.isRunning());
        return notes.notes.stream().map(n -> n.text.getText()).toList();
    }

    @Test
    void T_SN_1_place() throws Exception {
        notes.show(DELETED);
        assertEquals(List.of(DELETED), texts());
        assertEquals(668, notes.notes.get(0).getBounds().getMaxY());
        Snap.layOut(root, 1201, 720);
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(List.of(DELETED), texts());
        assertEquals(708, notes.notes.get(0).getBounds().getMaxY());
    }

    @Test
    void T_SN_2_time() {
        assertTrue(notes.timer.getDelay() <= 100, "0.1초 안에 없어진다");
        notes.show(DELETED);
        after(4.999);
        assertEquals(List.of(DELETED), texts());
        after(0.001);
        assertEquals(List.of(), texts());
        button(TIME);
        after(9.999);
        assertEquals(List.of(TIME), texts());
        after(0.001);
        assertEquals(List.of(), texts());
    }

    /** 앱의 글은 흐르는 시계로 센다. */
    @Test
    void T_SN_2_appClock() {
        long before = System.nanoTime();
        long read = new ShortNotes().nanos.getAsLong();
        assertTrue(before <= read && read <= System.nanoTime());
    }

    /** 누르면 그때 보이는 글의 수를 적는 단추 있는 글. */
    private Runnable button(String text) {
        return notes.show(text, "되돌리기", () -> heard.add(text + " " + notes.notes.size()));
    }

    @Test
    void T_SN_3_stack() {
        button(TIME);
        after(3);
        notes.show(DELETED);
        after(1);
        notes.show(PLACED);
        assertEquals(List.of(TIME, DELETED, PLACED), texts());
        after(4);
        assertEquals(List.of(TIME, PLACED), texts());
        after(1);
        assertEquals(List.of(TIME), texts());
        button(PLACED);
        after(1);
        assertEquals(List.of(PLACED), texts());
        after(9);
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_4_lowerGoesFirst() {
        button(TIME);
        after(8);
        notes.show(DELETED);
        after(1.999);
        assertEquals(List.of(TIME, DELETED), texts());
        after(0.001);
        assertEquals(List.of(DELETED), texts());
        after(2.999);
        assertEquals(List.of(DELETED), texts());
        after(0.001);
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_5_sameText() {
        notes.show(DELETED);
        notes.show(PLACED);
        after(2);
        notes.show(DELETED);
        assertEquals(List.of(DELETED, PLACED), texts());
        after(3);
        assertEquals(List.of(DELETED), texts());
        after(2);
        assertEquals(List.of(), texts());
        button(DELETED);
        button(DELETED);
        notes.show(DELETED);
        assertEquals(List.of(DELETED, DELETED, DELETED), texts());
    }

    @Test
    void T_SN_6_mouse() {
        notes.show(DELETED);
        notes.show(PLACED);
        button(TIME);
        after(3);
        ShortNotes.Note under = notes.notes.get(0);
        Input.mouse(under, MouseEvent.MOUSE_ENTERED);
        Input.mouse(notes.notes.get(2).button, MouseEvent.MOUSE_ENTERED);
        after(12);
        assertEquals(List.of(DELETED, TIME), texts());
        Input.mouse(under, MouseEvent.MOUSE_EXITED);
        Input.mouse(notes.notes.get(1).button, MouseEvent.MOUSE_EXITED);
        after(4.999);
        assertEquals(List.of(DELETED, TIME), texts());
        after(0.001);
        assertEquals(List.of(TIME), texts());
        after(5);
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_8_hold() {
        button(TIME);
        after(3);
        notes.hold(() -> {
            after(10);
            assertEquals("답", notes.hold(() -> "답"));
            assertTrue(notes.held());
            after(10);
        });
        assertFalse(notes.held());
        assertThrows(IllegalStateException.class, () -> notes.hold((Runnable) () -> {
            after(20);
            throw new IllegalStateException();
        }));
        after(6.999);
        assertEquals(List.of(TIME), texts());
        after(0.001);
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_10_paintsOnlyTheNote() {
        int[] before = Snap.pixels(Snap.paint(root));
        notes.show(DELETED);
        Snap.layOut(root, 1000, 680);
        int[] after = Snap.pixels(Snap.paint(root));
        Rectangle box = notes.notes.get(0).getBounds();
        int width = root.getWidth() + 4;
        long changed = IntStream.range(0, before.length).filter(i -> before[i] != after[i]).count();
        long inside = IntStream.range(0, before.length).filter(i -> before[i] != after[i] && box.contains(i % width, i / width)).count();
        assertTrue(changed > box.width * 10);
        assertEquals(changed, inside);
    }

    @Test
    void T_SN_11_thinButton() {
        button(TIME);
        notes.show(DELETED);
        Snap.layOut(root, 1000, 680);
        ShortNotes.Note note = notes.notes.get(0);
        assertEquals(List.of(27, 27), notes.notes.stream().map(ShortNotes.Note::getHeight).toList());
        assertEquals(middle(notes.notes.get(1)), middle(note));
        Rectangle card = new Rectangle(1, 1, note.getWidth() - 2, note.getHeight() - 4);
        List<Runnable> states = List.of(() -> { }, () -> note.button.getModel().setRollover(true), () -> {
            note.button.getModel().setArmed(true);
            note.button.getModel().setPressed(true);
        });
        for (Runnable state : states) {
            state.run();
            // 잘라내지 않고 카드보다 사방 10 넓은 데에 그린다.
            BufferedImage img = new BufferedImage(note.getWidth() + 20, note.getHeight() + 20, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.translate(10 + note.button.getX(), 10 + note.button.getY());
            note.button.paint(g);
            g.dispose();
            int[] px = Snap.pixels(img);
            List<Integer> inked = IntStream.range(0, px.length).filter(i -> px[i] >>> 24 != 0).boxed().toList();
            assertTrue(inked.size() > 100);
            assertTrue(inked.stream().allMatch(i -> card.contains(i % img.getWidth() - 10, i / img.getWidth() - 10)));
        }
    }

    /** 첫 줄 글의 가운데 높이. */
    private static int middle(ShortNotes.Note n) {
        return SwingUtilities.convertPoint(n.text, 0, n.text.getHeight() / 2, n).y;
    }

    @Test
    void T_SN_7_button() {
        button(TIME);
        button(PLACED);
        notes.show(DELETED);
        assertEquals(List.of("되돌리기", "되돌리기"), notes.notes.stream().filter(n -> n.button.getParent() != null).map(n -> n.button.getText()).toList());
        JButton first = notes.notes.get(0).button;
        first.doClick(0);
        first.doClick(0);
        assertEquals(List.of(PLACED, DELETED), texts());
        assertEquals(List.of(TIME + " 2"), heard);
    }

    @Test
    void T_SN_12_clear() {
        notes.show(DELETED);
        button(TIME);
        notes.clear();
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_13_brief() {
        notes.brief(MOVED);
        notes.show(DELETED);
        assertNull(notes.notes.get(0).button.getParent());
        assertEquals(27, notes.notes.get(0).getHeight());
        after(2);
        notes.hold(() -> after(10));
        after(0.999);
        assertEquals(List.of(MOVED, DELETED), texts());
        after(0.001);
        assertEquals(List.of(DELETED), texts());
        after(1.999);
        assertEquals(List.of(DELETED), texts());
        after(0.001);
        assertEquals(List.of(), texts());
    }

    @Test
    void T_SN_14_briefAgainAndMouse() {
        notes.brief(MOVED);
        after(2);
        notes.brief(MOVED);
        button(MOVED);
        after(2.999);
        assertEquals(List.of(MOVED, MOVED), texts());
        Input.mouse(notes.notes.get(0), MouseEvent.MOUSE_ENTERED);
        after(6);
        Input.mouse(notes.notes.get(0), MouseEvent.MOUSE_EXITED);
        after(1.001);
        assertEquals(List.of(MOVED), texts());
        assertEquals("", notes.notes.get(0).button.getText());
        after(1.998);
        assertEquals(List.of(MOVED), texts());
        after(0.001);
        assertEquals(List.of(), texts());
        notes.brief(DELETED);
        notes.show(DELETED);
        assertEquals(List.of(DELETED), texts());
        after(3);
        assertEquals(List.of(), texts());
    }

    /** 손잡이는 그 글만 없애고 act를 부르지 않는다. 없어진 뒤에는 같은 글이 새로 보여도 건드리지 않는다. */
    @Test
    void T_SN_15_handle() {
        Runnable first = button(TIME);
        Runnable second = button(TIME);
        notes.show(DELETED);
        after(1);
        first.run();
        assertEquals(List.of(TIME, DELETED), texts());
        first.run();
        assertEquals(List.of(TIME, DELETED), texts());
        second.run();
        after(3.999);
        assertEquals(List.of(DELETED), texts());
        after(0.001);
        assertEquals(List.of(), texts());
        second.run();
        Runnable pressed = button(TIME);
        Runnable late = button(PLACED);
        notes.notes.get(0).button.doClick(0);
        after(10);
        button(TIME);
        button(PLACED);
        pressed.run();
        late.run();
        assertEquals(List.of(TIME, PLACED), texts());
        assertEquals(List.of(TIME + " 1"), heard);
    }

    /** 제목에서 온 글과 단추 글은 꾸밈으로 읽지 않고 적힌 글자를 그대로 그린다. */
    @Test
    void T_SN_16_htmlAsIs() {
        String title = "<html><b>과제</b>";
        notes.show(title);
        notes.brief(title + "2");
        notes.show(title, title + "로 되돌리기", () -> { });
        Snap.layOut(root, 1000, 680);
        assertEquals(List.of(27, 27, 27), notes.notes.stream().map(ShortNotes.Note::getHeight).toList());
        for (ShortNotes.Note n : notes.notes) {
            assertNull(n.text.getClientProperty(BasicHTML.propertyKey));
            assertNull(n.button.getClientProperty(BasicHTML.propertyKey));
            assertEquals(n.text.getFontMetrics(n.text.getFont()).stringWidth(n.text.getText()), n.text.getPreferredSize().width);
        }
    }

    /** 한 줄 글은 카드와 라벨과 얇은 단추만으로 그린 것과 픽셀까지 같다. */
    @Test
    void T_SN_17_oneLineLooksTheSame() {
        notes.show(DELETED);
        button(TIME);
        Snap.layOut(root, 1000, 680);
        for (ShortNotes.Note n : notes.notes) {
            boolean plain = n.button.getParent() == null;
            Card want = new Card(new BorderLayout(8, 0), Theme.BUBBLE_RADIUS);
            want.setBorder(BorderFactory.createEmptyBorder(plain ? 6 : 2, 10, plain ? 6 : 2, 6));
            JLabel text = new JLabel(plain ? DELETED : TIME);
            text.setFont(Theme.font(12));
            want.add(text);
            if (!plain) {
                JButton b = new JButton("되돌리기");
                b.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
                b.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
                b.setFont(Theme.bold(12));
                b.setForeground(Theme.TASK_TEXT);
                want.add(b, BorderLayout.EAST);
            }
            assertEquals(want.getPreferredSize(), n.getSize());
            Snap.layOut(want, n.getWidth(), n.getHeight());
            assertArrayEquals(Snap.pixels(Snap.paint(want)), Snap.pixels(Snap.paint(n)));
        }
    }

    private static final List<String> THREE = List.of("제목: 통계 과제 2장을 통계 과제 3장으로", "시작 시각: 15:00을 16:00으로",
            "걸리는 시간: 90분을 120분으로");

    private ShortNotes.Note lines(List<String> lines) {
        notes.show(lines, "되돌리기", () -> heard.add(lines.size() + "줄"));
        return notes.notes.get(notes.notes.size() - 1);
    }

    /** 줄마다 라벨 하나이고 왼쪽 위부터 차례다. 단추는 오른쪽에 하나다. */
    @Test
    void T_SN_18_lines() {
        ShortNotes.Note note = lines(THREE);
        lines(THREE.subList(1, 3));
        Snap.layOut(root, 1000, 680);
        texts();
        int line = note.text.getPreferredSize().height;
        assertEquals(List.of(3 * line + 12, 2 * line + 12), notes.notes.stream().map(ShortNotes.Note::getHeight).toList());
        assertEquals(THREE, note.labels.stream().map(JLabel::getText).toList());
        for (int i = 0; i < 3; i++) {
            JLabel l = note.labels.get(i);
            assertEquals(new Point(10, 6 + i * line), SwingUtilities.convertPoint(l, 0, 0, note));
            assertEquals(Theme.font(12), l.getFont());
        }
        JButton b = note.button;
        assertEquals(note.getWidth() - 6, b.getX() + b.getWidth());
        assertEquals(10 + note.labels.get(0).getPreferredSize().width + 8, b.getX());
        after(9.999);
        b.doClick(0);
        assertEquals(List.of("3줄"), heard);
        assertEquals(1, notes.notes.size());
        after(0.001);
        assertEquals(List.of(), texts());
    }

    /** 줄 하나짜리 목록은 한 줄 글과 같은 그림이다. 여러 줄의 손잡이와 마우스와 같은 글도 한 줄 글과 같다. */
    @Test
    void T_SN_19_linesActTheSame() {
        button(TIME);
        lines(List.of(TIME));
        Runnable gone = notes.show(THREE, "되돌리기", () -> heard.add("안 부른다"));
        lines(THREE);
        Snap.layOut(root, 1000, 680);
        assertArrayEquals(Snap.pixels(Snap.paint(notes.notes.get(0))), Snap.pixels(Snap.paint(notes.notes.get(1))));
        gone.run();
        assertEquals(3, notes.notes.size());
        Input.mouse(notes.notes.get(2), MouseEvent.MOUSE_ENTERED);
        after(12);
        assertEquals(List.of(THREE.get(0)), texts());
        Input.mouse(notes.notes.get(0), MouseEvent.MOUSE_EXITED);
        notes.hold(() -> after(20));
        after(10);
        assertEquals(List.of(), texts());
        assertEquals(List.of(), heard);
    }

    private static final Rectangle CARD = new Rectangle(187, 300, 297, 353);
    /** 홈의 달력 카드. 다른 화면이면 null이다. */
    private Rectangle card = CARD;

    /** 글의 왼쪽 끝. 가운데면 "가운데"다. 아래부터이고 첫 글은 창 맨 아래에서 12 위, 다음 글은 바로 위다. */
    private List<Object> lefts() {
        int bottom = root.getHeight() - 12;
        List<Object> lefts = new ArrayList<>();
        for (ShortNotes.Note n : notes.notes) {
            assertEquals(n.getPreferredSize().height, n.getHeight());
            assertEquals(bottom, n.getY() + n.getHeight());
            bottom = n.getY();
            lefts.add(n.getX() == (root.getWidth() - n.getWidth()) / 2 ? "가운데" : n.getX());
        }
        return lefts;
    }

    /** 여러 줄은 홈에서 달력 카드의 왼쪽 끝, 다른 화면에서 가운데다. 화면을 옮겨도 시간은 그대로 간다. */
    @Test
    void T_SN_20_besideTheCalendar() {
        lines(THREE);
        assertEquals(List.of("가운데"), lefts());
        notes.beside(() -> card);
        notes.place();
        assertEquals(List.of(187), lefts());
        after(3);
        card = null;
        notes.place();
        assertEquals(List.of("가운데"), lefts());
        after(6.999);
        card = new Rectangle(190, 300, 297, 353);
        notes.place();
        assertEquals(List.of(190), lefts());
        after(0.001);
        assertEquals(List.of(), lefts());
        lines(THREE.subList(1, 3));
        assertEquals(List.of(190), lefts());
        notes.clear();
        button(TIME);
        notes.show(DELETED);
        assertEquals(List.of("가운데", "가운데"), lefts());
    }

    /** 왼쪽 글 위에 온 글은 왼쪽이다. 왼쪽 글이 먼저 없어지면 자기 자리로 간다. 아래의 한 줄 글은 가운데 그대로다. */
    @Test
    void T_SN_21_stackBesideTheCalendar() {
        notes.beside(() -> card);
        notes.show(PLACED);
        lines(THREE);
        after(3);
        notes.show(DELETED);
        lines(THREE.subList(0, 2));
        assertEquals(List.of("가운데", 187, 187, 187), lefts());
        after(2);
        assertEquals(List.of(187, 187, 187), lefts());
        notes.notes.get(0).button.doClick(0);
        assertEquals(List.of("가운데", 187), lefts());
        after(3);
        assertEquals(List.of(187), lefts());
        assertEquals(CARD.x, notes.notes.get(0).getX());
        card = null;
        notes.place();
        notes.show(DELETED);
        assertEquals(List.of("가운데", "가운데"), lefts());
    }

    private static final String LONG = "통계 과제 2장 연습문제 1번부터 10번까지 풀고 검산하기";
    private static final List<String> LONG_THREE = List.of(
            "제목: " + LONG + "를 " + LONG.replace("2장", "3장") + "로", THREE.get(1), THREE.get(2));

    /** 그려지는 글. 접은 글은 줄 바꿈 자리가 빈칸이다. */
    private static String drawn(String text) {
        return !text.startsWith("<html><font") ? text
                : text.replace("<br>", " ").replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    private void drawnWhole(ShortNotes.Note n, String button) {
        assertEquals(n.lines, n.labels.stream().map(l -> drawn(l.getText())).toList());
        assertEquals(button, drawn(n.button.getText()));
        for (JLabel l : n.labels) {
            assertTrue(l.getWidth() >= l.getPreferredSize().width && l.getHeight() >= l.getPreferredSize().height, l.getText());
        }
        assertTrue(n.button.getWidth() >= n.button.getPreferredSize().width && n.button.getHeight() >= n.button.getPreferredSize().height);
    }

    /** 긴 제목은 다 적고 접는다. 홈에서는 달력 카드의 폭, 다른 화면에서는 창 폭의 절반이다. */
    @Test
    void T_SN_22_foldLongTitle() {
        notes.beside(() -> card);
        ShortNotes.Note note = lines(LONG_THREE);
        int line = note.labels.get(1).getPreferredSize().height;
        Snap.layOut(root, 1000, 680);
        assertEquals(new Rectangle(187, 668 - 5 * line - 12, 297, 5 * line + 12), note.getBounds());
        drawnWhole(note, "되돌리기");
        card = null;
        notes.place();
        Snap.layOut(root, 1000, 680);
        assertEquals(new Rectangle(250, 668 - 4 * line - 12, 500, 4 * line + 12), note.getBounds());
        drawnWhole(note, "되돌리기");
    }

    /** 줄이 폭에 꼭 맞으면 접지 않고 1픽셀이라도 넓으면 접는다. 넓어지면 다시 편다. */
    @Test
    void T_SN_23_foldEdge() throws Exception {
        notes.beside(() -> card);
        ShortNotes.Note note = lines(THREE);
        int wide = note.getWidth();
        card = new Rectangle(187, 300, wide, 353);
        notes.place();
        assertEquals(List.of(wide, THREE), List.of(note.getWidth(), note.labels.stream().map(JLabel::getText).toList()));
        card = new Rectangle(187, 300, wide - 1, 353);
        notes.place();
        assertEquals(wide - 1, note.getWidth());
        assertTrue(note.text.getText().contains("<br>"));
        notes.clear();
        card = null;
        ShortNotes.Note one = lines(List.of(TIME));
        int full = one.getWidth();
        for (int w : List.of(2 * full, 2 * full - 1, 2 * full)) {
            Snap.layOut(root, w, 680);
            SwingUtilities.invokeAndWait(() -> { });
            assertEquals(w == 2 * full ? TIME : "접음", one.text.getText().contains("<br>") ? "접음" : one.text.getText());
            assertEquals(w == 2 * full ? 27 : 2 * one.labels.get(0).getFontMetrics(one.text.getFont()).getHeight() + 12, one.getHeight());
        }
    }

    /** 제목이 길면 단추도 접고, 접어도 제목의 꾸밈과 빈칸 없는 글을 적힌 대로 다 그린다. 왼쪽 글 위의 한 줄 글도 카드 폭에서 접는다. */
    @Test
    void T_SN_24_foldButtonAndHtml() {
        notes.beside(() -> card);
        String title = "<html><b>과제</b> & " + LONG + "가".repeat(60);
        String one = "다른 창에서 " + title + "로 바꿨어요";
        notes.show(one, title + "로 되돌리기", () -> heard.add("되돌림"));
        notes.show(MOVED.repeat(2));
        for (Rectangle at : new Rectangle[] {CARD, null}) {
            card = at;
            notes.place();
            Snap.layOut(root, 1000, 680);
            assertEquals(at == null ? List.of("가운데", "가운데") : List.of(187, 187), lefts());
            ShortNotes.Note long1 = notes.notes.get(0);
            assertEquals(one, drawnLetters(long1.text.getText()));
            assertEquals(title + "로 되돌리기", drawnLetters(long1.button.getText()));
            assertTrue(long1.button.getWidth() <= (at == null ? 250 : 148), "단추는 폭의 절반까지다");
            assertTrue(long1.getPreferredSize().width <= long1.getWidth() && long1.getPreferredSize().height <= long1.getHeight());
            assertTrue(notes.notes.get(1).getWidth() <= (at == null ? 500 : 297));
            assertEquals(MOVED.repeat(2), drawn(notes.notes.get(1).text.getText()));
        }
        notes.notes.get(0).button.doClick(0);
        assertEquals(List.of("되돌림"), heard);
    }

    /** 빈칸 없이 긴 글은 글자에서 끊긴다. 끊긴 자리에는 빈칸이 없다. */
    private static String drawnLetters(String text) {
        return drawn(text.replaceAll("가<br>가", "가가"));
    }
}
