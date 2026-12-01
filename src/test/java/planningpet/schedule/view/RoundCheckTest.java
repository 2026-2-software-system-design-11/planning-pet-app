package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.io.IOException;
import javax.swing.JCheckBox;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;

/** 목록 줄의 둥근 체크. 번호는 docs/porting/task-rows.md S3r 2절. 기준 그림은 proto/rchk-*.png이고 글이 없다. */
class RoundCheckTest {
    private static JCheckBox box(boolean on) {
        JCheckBox b = RoundCheck.style(new JCheckBox());
        b.setSelected(on);
        return b;
    }

    private static JCheckBox over(boolean on) {
        JCheckBox b = box(on);
        b.getModel().setRollover(true);
        return b;
    }

    private static void looks(String name, JCheckBox b, int w, int h) throws IOException {
        Snap.assertLaidOutLooksLikePrototype("rchk-" + name, b, w, h);
    }

    @Test
    void eRchk1OffAndOn() throws IOException {
        looks("off", box(false), 24, 24);
        looks("on", box(true), 24, 24);
    }

    @Test
    void eRchk2Over() throws IOException {
        looks("over", over(false), 24, 24);
        looks("on", over(true), 24, 24);
    }

    @Test
    void eRchk3PressedAndDisabled() throws IOException {
        // 누름은 #720부터 눌린 모습(design-system.md 11절)이라 checkAndTimePillShrinkWhilePressed가 본다.
        JCheckBox b = box(false);
        b.setEnabled(false);
        looks("off", b, 24, 24);
        b = box(true);
        b.setEnabled(false);
        looks("on", b, 24, 24);
    }

    @Test
    void eRchk4KeyboardFocus() throws IOException {
        class Focus extends DefaultKeyboardFocusManager {
            void own(Component c) {
                setGlobalFocusOwner(c);
            }
        }
        Focus focus = new Focus();
        KeyboardFocusManager.setCurrentKeyboardFocusManager(focus);
        try {
            String[] names = {"focus", "focus-on", "focus-over"};
            JCheckBox[] boxes = {box(false), box(true), over(false)};
            for (int i = 0; i < boxes.length; i++) {
                focus.own(boxes[i]);
                looks(names[i], boxes[i], 24, 24);
            }
        } finally {
            KeyboardFocusManager.setCurrentKeyboardFocusManager(null);
        }
    }

    @Test
    void eRchk5OtherSizes() throws IOException {
        looks("40x30", box(true), 40, 30);
        looks("10x10", box(true), 10, 10);
        looks("0x0", box(true), 0, 0);
    }

    @Test
    void eRchk6Properties() {
        JCheckBox plain = new JCheckBox();
        JCheckBox b = RoundCheck.style(plain);
        assertSame(plain, b);
        assertEquals(new Dimension(24, 24), b.getPreferredSize());
        assertEquals(new Insets(2, 2, 2, 2), b.getInsets());
        assertEquals(RoundCheck.SIZE, b.getIcon().getIconWidth());
        assertEquals(20, b.getIcon().getIconHeight());
        assertFalse(b.isOpaque());
        assertFalse(b.isFocusPainted());
        assertTrue(b.isRolloverEnabled());
        assertEquals(Cursor.HAND_CURSOR, b.getCursor().getType());
        assertEquals("", b.getText());
    }

    @Test
    void eRchk7Click() {
        JCheckBox b = box(false);
        int[] fired = {0};
        b.addActionListener(e -> fired[0]++);
        b.doClick(0);
        assertTrue(b.isSelected());
        assertEquals(1, fired[0]);
        b.doClick(0);
        assertFalse(b.isSelected());
        assertEquals(2, fired[0]);
    }

    /** design-system.md 11절: 체크는 20 네모가 0.92로, 시각 알약(약 110x28)은 그 크기로 줄고 눌린 색으로 간다. 체크는 놓을 때 그대로 바뀐다. */
    @Test
    void checkAndTimePillShrinkWhilePressed() {
        try (PressClock clock = new PressClock()) {
            JCheckBox b = box(false);
            TimePill pill = new TimePill("10:00~11:00", false, false, "");
            PressClock.hold(b);
            PressClock.hold(pill);
            clock.at(80);
            assertEquals(0.92, Press.of(b).scale(RoundCheck.SIZE, RoundCheck.SIZE), 1e-9);
            assertEquals(Motion.pressScale(110, 28), Press.of(pill).scale(110, 28), 1e-9);
            b.getModel().setPressed(false);
            assertTrue(b.isSelected());
            clock.at(240);
            assertEquals(0, Press.of(b).value(), 1e-9);
        }
    }

    /** "목록 누르기"의 doClick(0)이 연 시각 고치기 창(액션 안에서 시간이 흐름) 동안 알약이 눌린 채 남지 않는다(QA D1). */
    @Test
    void timePillClickedByCodeIsNotPressedWhileItsDialogIsOpen() {
        try (PressClock clock = new PressClock()) {
            TimePill pill = new TimePill("10:00~11:00", false, false, "");
            double[] seen = {-1};
            pill.addActionListener(e -> {
                clock.at(300);
                seen[0] = Press.of(pill).value();
            });
            pill.doClick(0);
            assertEquals(0, seen[0], 1e-9);
        }
    }
}
