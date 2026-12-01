package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.RepaintManager;
import org.junit.jupiter.api.Test;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetKind;

/** 홈 펫 카드 누르기와 상태 테두리. 번호는 docs/porting/home.md S3p 2절. 기준 그림은 proto/petcard-press-*.png이고 글 띠를 덮었다. */
class PetCardPressTest {
    private static final int STANDARD = KeyEvent.KEY_LOCATION_STANDARD;
    private static final int PRESS = MouseEvent.MOUSE_PRESSED;
    private static final int RELEASE = MouseEvent.MOUSE_RELEASED;
    private static final int ENTER = MouseEvent.MOUSE_ENTERED;
    private static final int EXIT = MouseEvent.MOUSE_EXITED;
    private int presses;

    private PetCard card() {
        return new PetCard(PetCardTest.data(PetKind.CAT, 0), new Bubble(), () -> presses++);
    }

    private static int count(InputMap m) {
        return m.allKeys() == null ? 0 : m.allKeys().length;
    }

    /** 키를 누르고 떼어 "누른 뒤 알린 수, 뗀 뒤 알린 수, 누름 사건을 먹었는지"를 낸다. */
    private String key(int code, int mods, char ch, int where) {
        PetCard c = card();
        presses = 0;
        KeyboardFocusManager focus = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyEvent press = new KeyEvent(c, KeyEvent.KEY_PRESSED, 0, mods, code, ch, where);
        focus.redispatchEvent(c, press);
        int pressed = presses;
        focus.redispatchEvent(c, new KeyEvent(c, KeyEvent.KEY_RELEASED, 0, mods, code, ch, where));
        return pressed + " " + presses + " " + press.isConsumed();
    }

    @Test
    void ePpress1Properties() {
        PetCard c = card();
        assertTrue(c.isFocusable());
        KeyStroke enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
        KeyStroke space = KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0);
        assertEquals(Set.of(enter, space), Set.of(c.getInputMap().allKeys()));
        assertEquals(c.getInputMap().get(enter), c.getInputMap().get(space));
        assertNotNull(c.getActionMap().get(c.getInputMap().get(enter)));
        assertEquals(List.of(0, 0), List.of(count(c.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)),
                count(c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW))));
    }

    @Test
    void ePpress2Keys() {
        assertEquals("1 1 true", key(KeyEvent.VK_ENTER, 0, '\n', STANDARD));
        assertEquals("1 1 true", key(KeyEvent.VK_SPACE, 0, ' ', STANDARD));
        assertEquals("1 1 true", key(KeyEvent.VK_ENTER, 0, '\n', KeyEvent.KEY_LOCATION_NUMPAD));
        assertEquals("0 0 false", key(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK, '\n', STANDARD));
        assertEquals("0 0 false", key(KeyEvent.VK_SPACE, InputEvent.CTRL_DOWN_MASK, ' ', STANDARD));
        assertEquals("0 0 false", key(KeyEvent.VK_ENTER, InputEvent.META_DOWN_MASK, '\n', STANDARD));
        assertEquals("0 0 false", key(KeyEvent.VK_A, 0, 'a', STANDARD));
        assertEquals("0 0 false", key(KeyEvent.VK_ESCAPE, 0, KeyEvent.CHAR_UNDEFINED, STANDARD));
        PetCard held = card();
        presses = 0;
        for (int i = 0; i < 3; i++) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(held,
                    new KeyEvent(held, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n'));
        }
        assertEquals(3, presses, "떼지 않고 되풀이된 누름");
    }

    /** 마우스 사건. 누름 사건에는 그 단추의 눌림 표시를, 뗌 사건에는 단추 번호만 넣는다. */
    static MouseEvent event(Component c, int id, int button, int x, int y) {
        int mods = id == PRESS ? InputEvent.getMaskForButton(button) : 0;
        return new MouseEvent(c, id, 0, mods, x, y, 1, false, button);
    }

    /** 360x240 카드에 {사건, 단추, x, y}를 차례로 보내고 알린 수를 낸다. */
    private int mouse(int[]... seq) {
        PetCard c = card();
        c.setSize(360, 240);
        presses = 0;
        for (int[] s : seq) {
            c.dispatchEvent(event(c, s[0], s[1], s[2], s[3]));
        }
        return presses;
    }

    @Test
    void ePpress3LeftButton() {
        assertEquals(Cursor.HAND_CURSOR, card().getCursor().getType());
        assertEquals(1, mouse(new int[] {PRESS, 1, 180, 120}, new int[] {RELEASE, 1, 180, 120}));
        assertEquals(1, mouse(new int[] {PRESS, 1, 0, 0}, new int[] {RELEASE, 1, 0, 0}), "틀 밖 그림자 자리");
        assertEquals(1, mouse(new int[] {PRESS, 1, 359, 239}, new int[] {RELEASE, 1, 359, 239}));
        for (int[] off : new int[][] {{360, 239}, {359, 240}, {400, 120}, {-1, 0}}) {
            assertEquals(0, mouse(new int[] {PRESS, 1, 180, 120}, new int[] {RELEASE, 1, off[0], off[1]}), off[0] + "," + off[1]);
        }
        assertEquals(0, mouse(new int[] {RELEASE, 1, 180, 120}));
        assertEquals(1, mouse(new int[] {PRESS, 1, 180, 120}, new int[] {RELEASE, 1, 180, 120}, new int[] {RELEASE, 1, 180, 120}));
        int[] click = {MouseEvent.MOUSE_CLICKED, 1, 180, 120};
        assertEquals(2, mouse(new int[] {PRESS, 1, 180, 120}, new int[] {RELEASE, 1, 180, 120}, click, new int[] {PRESS, 1, 180, 120},
                new int[] {RELEASE, 1, 180, 120}, click), "두 번 누르기");
    }

    @Test
    void ePpress4OtherButtons() {
        assertEquals(0, mouse(new int[] {PRESS, 3, 180, 120}, new int[] {RELEASE, 3, 180, 120}));
        assertEquals(0, mouse(new int[] {PRESS, 2, 180, 120}, new int[] {RELEASE, 2, 180, 120}));
        assertEquals(0, mouse(new int[] {PRESS, 1, 180, 120}, new int[] {PRESS, 3, 180, 120}, new int[] {RELEASE, 3, 180, 120},
                new int[] {RELEASE, 1, 180, 120}), "오른쪽 뗌이 누름을 푼다");
        assertEquals(1, mouse(new int[] {PRESS, 3, 180, 120}, new int[] {PRESS, 1, 180, 120}, new int[] {RELEASE, 1, 180, 120}));
    }

    @Test
    void ePpress5LeaveAndBack() {
        int[] exit = {MouseEvent.MOUSE_EXITED, 0, 400, 120};
        assertEquals(0, mouse(new int[] {PRESS, 1, 180, 120}, exit, new int[] {RELEASE, 1, 180, 120}));
        assertEquals(0, mouse(new int[] {PRESS, 1, 180, 120}, exit, new int[] {MouseEvent.MOUSE_ENTERED, 0, 180, 120},
                new int[] {RELEASE, 1, 180, 120}));
    }

    /** 창 없이 초점을 주려고 setGlobalFocusOwner를 연다(S3c CircleButtonTest와 같다). 검사 동안만 건다. */
    private static final class Focus extends DefaultKeyboardFocusManager {
        void own(Component c) {
            setGlobalFocusOwner(c);
        }
    }

    /** 카드의 (5, 5)에 사건들을 차례로 보낸다. 누름과 뗌은 왼쪽 단추다. */
    private static PetCard at(PetCard c, int... ids) {
        for (int id : ids) {
            c.dispatchEvent(event(c, id, id == PRESS || id == RELEASE ? 1 : 0, 5, 5));
        }
        return c;
    }

    @Test
    void ePpress6Borders() throws IOException {
        for (int[] s : new int[][] {{360, 240}, {300, 210}, {800, 500}}) {
            String n = s[0] + "x" + s[1];
            PetCard c = card();
            PetCardTest.assertCovered("size-" + n, c, s[0], s[1]);
            PetCardTest.assertCovered("press-over-" + n, at(c, ENTER), s[0], s[1]);
            PetCardTest.assertCovered("press-down-" + n, at(c, PRESS), s[0], s[1]);
        }
        PetCardTest.assertCovered("press-down-360x240", at(card(), PRESS), 360, 240);
        PetCard right = at(card(), ENTER);
        right.dispatchEvent(event(right, PRESS, 3, 5, 5));
        PetCardTest.assertCovered("press-down-360x240", right, 360, 240);
        PetCard back = at(card(), ENTER, PRESS, RELEASE);
        PetCardTest.assertCovered("press-over-360x240", back, 360, 240);
        PetCardTest.assertCovered("size-360x240", at(back, EXIT), 360, 240);
    }

    @Test
    void ePpress6FocusRing() throws IOException {
        Focus focus = new Focus();
        KeyboardFocusManager.setCurrentKeyboardFocusManager(focus);
        try {
            for (int[] s : new int[][] {{360, 240}, {300, 210}, {800, 500}, {0, 0}, {4, 8}, {20, 20}, {120, 60}}) {
                String n = s[0] + "x" + s[1];
                PetCard f = card();
                focus.own(f);
                if (s[0] >= 300) {
                    PetCardTest.assertCovered("press-focus-" + n, f, s[0], s[1]);
                }
                PetCardTest.assertCovered("press-focus-down-" + n, at(f, ENTER, PRESS), s[0], s[1]);
            }
        } finally {
            KeyboardFocusManager.setCurrentKeyboardFocusManager(null);
        }
    }

    @Test
    void ePpress6Repaint() {
        PetCard c = card();
        c.setSize(360, 240);
        List<String> asked = new ArrayList<>();
        RepaintManager before = RepaintManager.currentManager(c);
        RepaintManager.setCurrentManager(new RepaintManager() {
            @Override
            public void addDirtyRegion(JComponent x, int a, int b, int w, int h) {
                asked.add((x == c) + " " + a + "," + b + "," + w + "," + h);
            }
        });
        try {
            at(c, ENTER, PRESS, RELEASE, EXIT);
            for (FocusListener l : c.getFocusListeners()) {
                l.focusGained(new FocusEvent(c, FocusEvent.FOCUS_GAINED));
                l.focusLost(new FocusEvent(c, FocusEvent.FOCUS_LOST));
            }
        } finally {
            RepaintManager.setCurrentManager(before);
        }
        // 누름과 뗌은 누름 반응(#720, design-system.md 11절)이 한 번씩 더 청한다. 같은 영역이라 한 번에 그려진다.
        assertEquals(Collections.nCopies(8, "true 0,0,360,240"), asked);
    }
}
