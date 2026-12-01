package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.Color;
import java.awt.Component;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** 디자인 시스템 5절의 버튼. 모양은 빈 글 단추를 160x40으로 그려 프로토타입 그림과 맞춘다. 번호는 docs/porting/theme.md 2절. */
class RoundButtonUITest {
    /** 프로토타입은 Theme.install 뒤에 만든다. install은 #397이라 UI와 단추 글꼴을 따로 건다. */
    private static <B extends AbstractButton> B round(B b) {
        b.setUI(new RoundButtonUI());
        b.setFont(Theme.bold(14));
        return b;
    }

    private static JButton button(Object... marks) {
        JButton b = round(new JButton(""));
        for (Object mark : marks) {
            b.putClientProperty(mark, true);
        }
        return b;
    }

    private static void press(AbstractButton b) {
        b.getModel().setArmed(true);
        b.getModel().setPressed(true);
    }

    private static void looks(String name, AbstractButton b) throws IOException {
        Snap.assertLooksLikePrototype("btn-" + name, b, 160, 40);
    }

    /** 단추가 글을 그릴 때 쓰는 색. */
    private static Color ink(AbstractButton b) {
        Graphics2D g = new BufferedImage(160, 40, BufferedImage.TYPE_INT_ARGB).createGraphics();
        ((RoundButtonUI) b.getUI()).paintText(g, b, new Rectangle(0, 0, 160, 40), "저장");
        g.dispose();
        return g.getColor();
    }

    @Test
    void eBtn1Plain() throws IOException {
        JButton b = round(new JButton("저장"));
        assertEquals(new Insets(8, 12, 8, 12), b.getInsets());
        assertFalse(b.isOpaque());
        assertEquals("48x34", b.getPreferredSize().width + "x" + b.getPreferredSize().height);
        assertEquals(Theme.INK, ink(b));
        looks("plain", button());
    }

    @Test
    void eBtn4MouseOver() throws IOException {
        JButton b = button();
        b.getModel().setRollover(true);
        looks("over", b);
    }

    @Test
    void eBtn5Pressed() throws IOException {
        JButton b = button();
        press(b);
        looks("pressed", b);
        b = button();
        b.getModel().setRollover(true);
        press(b);
        looks("over-pressed", b);
    }

    @Test
    void eBtn6PressedAndDraggedOut() throws IOException {
        JButton b = button();
        b.getModel().setPressed(true);
        looks("pressed-not-armed", b);
    }

    @Test
    void eBtn7Disabled() throws IOException {
        JButton b = button();
        b.setEnabled(false);
        b.getModel().setRollover(true);
        looks("disabled", b);
        assertEquals(Theme.INK_DIM, ink(b));
    }

    @Test
    void eBtn8Primary() throws IOException {
        JButton b = button(RoundButtonUI.PRIMARY);
        looks("primary", b);
        assertEquals(Theme.ON_PRIMARY, ink(b));
    }

    @Test
    void eBtn9PrimaryOverAndPressed() throws IOException {
        JButton b = button(RoundButtonUI.PRIMARY);
        b.getModel().setRollover(true);
        looks("primary-over", b);
        b = button(RoundButtonUI.PRIMARY);
        press(b);
        looks("primary-pressed", b);
    }

    @Test
    void eBtn10PrimaryDisabled() throws IOException {
        JButton b = button(RoundButtonUI.PRIMARY);
        b.setEnabled(false);
        looks("primary-disabled", b);
        assertEquals(Theme.INK_DIM, ink(b));
    }

    @Test
    void eBtn11Toggle() throws IOException {
        JToggleButton on = round(new JToggleButton("", true));
        JToggleButton off = round(new JToggleButton("", false));
        looks("toggle-on", on);
        looks("toggle-off", off);
        assertEquals(List.of(Theme.ON_PRIMARY, Theme.INK), List.of(ink(on), ink(off)));
    }

    /** w x h 단추에 그려지는 글(BasicButtonUI가 자리에 맞게 줄인 글). */
    private static String shown(String text, int w, int h) {
        JButton b = round(new JButton(text));
        b.setSize(w, h);
        Insets in = b.getInsets();
        Rectangle view = new Rectangle(in.left, in.top, w - in.left - in.right, h - in.top - in.bottom);
        return SwingUtilities.layoutCompoundLabel(b, b.getFontMetrics(b.getFont()), text, null, SwingConstants.CENTER,
                SwingConstants.CENTER, SwingConstants.CENTER, SwingConstants.TRAILING, view, new Rectangle(),
                new Rectangle(), b.getIconTextGap());
    }

    @Test
    void eBtn15KeyboardFocus() throws IOException {
        class Focus extends DefaultKeyboardFocusManager {
            void own(Component c) {
                setGlobalFocusOwner(c);
            }
        }
        Focus focus = new Focus();
        KeyboardFocusManager.setCurrentKeyboardFocusManager(focus);
        try {
            JButton b = button();
            focus.own(b);
            looks("focus", b);
            b = button();
            b.setEnabled(false);
            focus.own(b);
            looks("focus-disabled", b);
            b = button(RoundButtonUI.PRIMARY);
            focus.own(b);
            looks("focus-primary", b);
            JToggleButton chosen = menu(true);
            focus.own(chosen);
            looks("focus-nav", chosen);
        } finally {
            KeyboardFocusManager.setCurrentKeyboardFocusManager(null);
        }
    }

    private static JToggleButton menu(boolean selected) {
        JToggleButton t = round(new JToggleButton("", selected));
        t.putClientProperty(RoundButtonUI.NAV, true);
        return t;
    }

    @Test
    void eBtn12Menu() throws IOException {
        JToggleButton over = menu(false);
        over.getModel().setRollover(true);
        JToggleButton chosen = menu(true);
        chosen.putClientProperty(RoundButtonUI.PRIMARY, true);
        JToggleButton off = menu(false);
        off.setEnabled(false);
        looks("nav", menu(false));
        looks("nav-over", over);
        looks("nav-selected-primary", chosen);
        looks("nav-disabled", off);
        assertEquals(List.of(Theme.INK, Theme.INK, Theme.INK_DIM), List.of(ink(menu(false)), ink(chosen), ink(off)));
    }

    @Test
    void eBtn2EmptyText() throws IOException {
        JButton b = round(new JButton(""));
        assertEquals("24x16", b.getPreferredSize().width + "x" + b.getPreferredSize().height);
        looks("plain", b);
    }

    @Test
    void eBtn3VeryLongText() {
        String text = "일정 입력 창에서 아주 긴 제목을 넣어 단추보다 길어진 글";
        Dimension pref = round(new JButton(text)).getPreferredSize();
        assertEquals("327x34", pref.width + "x" + pref.height);
        assertEquals(List.of("일정 입력 창에서 아주 ...", "..."), List.of(shown(text, 160, 40), shown("저장", 40, 10)));
    }

    @Test
    void eBtn13DimText() {
        assertEquals(Theme.INK_DIM, ink(button(RoundButtonUI.DIM)));
    }

    @Test
    void eBtn14OwnTextColor() {
        JButton own = button();
        own.setForeground(Theme.TASK_TEXT);
        JButton primary = button(RoundButtonUI.PRIMARY);
        primary.setForeground(Theme.TASK_TEXT);
        JButton off = button();
        off.setForeground(Theme.TASK_TEXT);
        off.setEnabled(false);
        assertEquals(List.of(Theme.TASK_TEXT, Theme.ON_PRIMARY, Theme.INK_DIM), List.of(ink(own), ink(primary), ink(off)));
    }

    @Test
    void eBtn16RadiusLimit() throws IOException {
        Snap.assertLooksLikePrototype("btn-plain-160x49", button(), 160, 49);
        Snap.assertLooksLikePrototype("btn-plain-160x50", button(), 160, 50);
    }

    @Test
    void eBtn17ZeroAndTinySize() throws IOException {
        Snap.assertLooksLikePrototype("btn-plain-0x0", button(), 0, 0);
        Snap.assertLooksLikePrototype("btn-plain-4x5", button(), 4, 5);
        Snap.assertLooksLikePrototype("btn-plain-40x10", button(), 40, 10);
    }
}
