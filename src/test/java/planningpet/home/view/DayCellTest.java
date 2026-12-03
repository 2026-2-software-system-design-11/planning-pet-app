package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingConstants;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Input;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetKind;
import planningpet.schedule.model.CellPreview;

/**
 * 홈 달력의 날짜 칸. 번호는 docs/porting/home.md S3e 2절. 기준 그림 proto/cell-*.png는 숫자와 수를 빈 글로 그린 프로토타입 사본이
 * 그렸고, 글이 든 배치는 투명 바탕에 그린 잉크의 자리, 색, 굵기로 본다.
 */
class DayCellTest {
    private static final CellPreview NONE = new CellPreview(0, true, List.of());
    private static final CellPreview TWO = new CellPreview(2, true, List.of());
    private static final CellPreview DUE_TWO = new CellPreview(2, true, List.of("E사 지원서", "F사 서류"));
    private static final CellPreview DUE_ONLY = new CellPreview(0, true, List.of("P"));
    private final List<LocalDate> picks = new ArrayList<>();

    private static LocalDate d(int day) {
        return LocalDate.of(2026, 11, day);
    }

    private DayCell cell(int day, CellPreview preview, boolean today, boolean picked) {
        return new DayCell(d(day), preview, today, picked, picks::add);
    }

    private static void looks(String name, DayCell c, int w, int h) throws IOException {
        c.blankText();
        Snap.assertLaidOutLooksLikePrototype("cell-" + name + "-" + w + "x" + h, c, w, h);
    }

    private static BufferedImage paint(DayCell c, int w, int h) {
        c.setSize(w, h);
        BufferedImage img = new BufferedImage(w + 4, h + 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        c.paint(g);
        g.dispose();
        return img;
    }

    /** 줄 from부터 to 앞까지에서 색 c에 가까운 잉크: {왼쪽, 위, 오른쪽, 아래, 수, 가장 큰 알파, 꽉 찬 수}. 없으면 수가 0이다. */
    private static int[] ink(BufferedImage img, Color c, int from, int to) {
        int[] box = {9999, 9999, -1, -1, 0, 0, 0};
        for (int y = from; y < to; y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                int dist = Math.abs((p >> 16 & 255) - c.getRed()) + Math.abs((p >> 8 & 255) - c.getGreen())
                        + Math.abs((p & 255) - c.getBlue());
                if (p >>> 24 == 0 || dist > 24) {
                    continue;
                }
                box = new int[] {Math.min(box[0], x), Math.min(box[1], y), Math.max(box[2], x), Math.max(box[3], y),
                    box[4] + 1, Math.max(box[5], p >>> 24), box[6] + (p == c.getRGB() ? 1 : 0)};
            }
        }
        return box;
    }

    @Test
    void eCell1Backgrounds() throws IOException {
        for (int[] s : new int[][] {{46, 44}, {60, 56}, {20, 30}, {0, 0}}) {
            looks("plain", cell(18, NONE, false, false), s[0], s[1]);
            looks("today", cell(18, NONE, true, false), s[0], s[1]);
            looks("picked", cell(18, NONE, false, true), s[0], s[1]);
            looks("today-picked", cell(18, NONE, true, true), s[0], s[1]);
        }
    }

    private static void mouse(DayCell c, int id) {
        MouseEvent e = new MouseEvent(c, id, 0, 0, 5, 5, 1, false);
        for (MouseListener l : c.getMouseListeners()) {
            switch (id) {
                case MouseEvent.MOUSE_ENTERED -> l.mouseEntered(e);
                case MouseEvent.MOUSE_EXITED -> l.mouseExited(e);
                default -> l.mouseClicked(e);
            }
        }
    }

    @Test
    void eCell2Hover() throws IOException {
        DayCell c = cell(18, NONE, false, false);
        mouse(c, MouseEvent.MOUSE_ENTERED);
        looks("over", c, 46, 44);
        mouse(c, MouseEvent.MOUSE_EXITED);
        looks("plain", c, 46, 44);
        c = cell(18, NONE, true, false);
        mouse(c, MouseEvent.MOUSE_ENTERED);
        looks("today", c, 46, 44);
        c = cell(18, NONE, false, true);
        mouse(c, MouseEvent.MOUSE_ENTERED);
        looks("over-picked", c, 46, 44);
    }

    @Test
    void eCell3NumberAndCountPlace() {
        for (int[] s : new int[][] {{46, 44}, {60, 56}}) {
            int w = s[0];
            int h = s[1];
            int[] alone = ink(paint(cell(18, NONE, false, false), w, h), Theme.INK, 0, h);
            assertTrue(Math.abs(alone[1] - (h - 1 - alone[3])) <= 2, "가운데 높이");
            assertTrue(Math.abs(alone[0] - (w - 1 - alone[2])) <= 2, "가운데 폭");
            BufferedImage img = paint(cell(18, TWO, false, false), w, h);
            int[] number = ink(img, Theme.INK, 0, h);
            int[] count = ink(img, Theme.TASK_TEXT, 0, h);
            assertTrue(number[3] <= h / 2 && number[1] < alone[1], "숫자는 위로 올라 바닥선 h/2-1");
            assertTrue(count[1] - number[3] >= 2 && count[1] - number[3] <= 6 && count[3] < h, "수는 숫자 아래");
            assertTrue(Math.abs(count[0] - (w - 1 - count[2])) <= 2, "수도 가로 가운데");
        }
    }

    @Test
    void eCell4CountColor() {
        int[] open = ink(paint(cell(18, TWO, false, false), 46, 44), Theme.TASK_TEXT, 23, 44);
        assertTrue(open[4] > 0 && open[5] > Theme.INK_DIM.getAlpha());
        BufferedImage done = paint(cell(18, new CellPreview(1, false, List.of()), false, false), 46, 44);
        int[] dim = ink(done, Theme.INK_DIM, 23, 44);
        assertTrue(dim[4] > 0 && dim[5] <= Theme.INK_DIM.getAlpha(), "INK_DIM 알파 이하");
        assertEquals(0, ink(done, Theme.TASK_TEXT, 0, 44)[4]);
    }

    @Test
    void eCell5Bold() {
        int plain = ink(paint(cell(18, NONE, false, false), 46, 44), Theme.INK, 0, 44)[6];
        int picked = ink(paint(cell(18, NONE, false, true), 46, 44), Theme.INK, 0, 44)[6];
        int today = ink(paint(cell(18, NONE, true, false), 46, 44), Theme.INK, 0, 44)[6];
        assertTrue(picked > plain && today > plain, "굵은 숫자는 꽉 찬 픽셀이 많다");
        assertEquals(picked, today);
    }

    @Test
    void eCell6Text() {
        String open = Theme.hex(Theme.TASK_TEXT);
        String done = Theme.hex(Theme.INK_SUB);
        String due = Theme.hex(Theme.DANGER);
        assertEquals("<html><center>18</center></html>", cell(18, NONE, false, false).getText());
        assertEquals("<html><center><b>18</b></center></html>", cell(18, NONE, false, true).getText());
        assertEquals("<html><center>18<br><font size='2' color='" + open + "'>2개</font></center></html>",
                cell(18, TWO, false, false).getText());
        assertEquals("<html><center>18<br><font size='2' color='" + done + "'>1개</font></center></html>",
                cell(18, new CellPreview(1, false, List.of()), true, false).getText());
        assertEquals("<html><center>20<br><font size='2' color='" + open + "'>2개</font> <font size='2' color='" + due + "'>마감</font>"
                + "</center></html>", cell(20, new CellPreview(2, true, List.of("E사 지원서", "F사 서류")), false, false).getText());
        assertEquals("<html><center><b>21</b><br><font size='2' color='" + open + "'>3개</font> <font size='2' color='" + due + "'>마감"
                + "</font></center></html>", cell(21, new CellPreview(3, true, List.of("G사")), false, true).getText());
    }

    @Test
    void eCell7NarrowCount() {
        CellPreview twelve = new CellPreview(12, true, List.of());
        int[] wide = ink(paint(cell(18, twelve, false, false), 46, 44), Theme.TASK_TEXT, 22, 44);
        int[] narrow = ink(paint(cell(18, twelve, false, false), 20, 30), Theme.TASK_TEXT, 15, 30);
        assertTrue(narrow[2] - narrow[0] < wide[2] - wide[0], "줄인 글");
        assertTrue(narrow[0] >= 2 && narrow[2] <= 20 - 3, "칸 안 여백 3");
    }

    @Test
    void eCell8WeekdayColors() {
        BufferedImage sunday = paint(cell(15, new CellPreview(1, true, List.of()), false, false), 46, 44);
        assertTrue(ink(sunday, Theme.SUNDAY, 0, 22)[4] > 0);
        assertEquals(0, ink(sunday, Theme.INK, 0, 44)[4]);
        assertTrue(ink(sunday, Theme.TASK_TEXT, 22, 44)[4] > 0);
        BufferedImage saturday = paint(cell(21, NONE, false, false), 46, 44);
        assertTrue(ink(saturday, Theme.SATURDAY, 0, 44)[4] > 0);
        assertEquals(0, ink(saturday, Theme.INK, 0, 44)[4]);
        BufferedImage wednesday = paint(cell(18, NONE, false, false), 46, 44);
        assertTrue(ink(wednesday, Theme.INK, 0, 44)[4] > 0);
        assertEquals(0, ink(wednesday, Theme.SUNDAY, 0, 44)[4] + ink(wednesday, Theme.SATURDAY, 0, 44)[4]);
    }

    @Test
    void eCell9PickAndProperties() {
        DayCell c = cell(18, NONE, false, false);
        mouse(c, MouseEvent.MOUSE_ENTERED);
        mouse(c, MouseEvent.MOUSE_EXITED);
        assertEquals(List.of(), picks);
        mouse(c, MouseEvent.MOUSE_CLICKED);
        mouse(c, MouseEvent.MOUSE_CLICKED);
        assertEquals(List.of(d(18), d(18)), picks);
        mouse(cell(16, NONE, true, true), MouseEvent.MOUSE_CLICKED);
        assertEquals(List.of(d(18), d(18), d(16)), picks);
        assertEquals(Cursor.HAND_CURSOR, c.getCursor().getType());
        assertFalse(c.isOpaque());
        assertEquals(SwingConstants.CENTER, c.getHorizontalAlignment());
        assertNull(c.getToolTipText());
    }

    @Test
    void eCell10DueDot() throws IOException {
        for (int[] s : new int[][] {{46, 44}, {60, 56}, {20, 30}}) {
            looks("due-count", cell(20, DUE_TWO, false, false), s[0], s[1]);
            looks("due-only", cell(22, DUE_ONLY, false, false), s[0], s[1]);
        }
        Color due = Theme.DANGER;
        BufferedImage img = paint(cell(20, DUE_TWO, false, false), 46, 44);
        int[] number = ink(img, Theme.INK, 0, 44);
        int[] dot = ink(img, due, 0, 44);
        assertTrue(dot[0] > number[2] && dot[0] - number[2] <= 5, "숫자 오른쪽");
        assertTrue(Math.abs(dot[1] - (number[1] - 3)) <= 3, "숫자 위");
        assertEquals(4, dot[2] - dot[0]);
        assertEquals(4, dot[3] - dot[1]);
        assertTrue(ink(paint(cell(22, DUE_ONLY, false, false), 46, 44), due, 0, 44)[1] > dot[1], "수가 없으면 숫자와 함께 내려온다");
    }

    @Test
    void eCell11DueTooltip() {
        assertEquals("E사 지원서 마감, F사 서류 마감", cell(20, DUE_TWO, false, false).getToolTipText());
        assertEquals("P 마감", cell(22, DUE_ONLY, false, false).getToolTipText());
        assertNull(cell(18, TWO, false, false).getToolTipText());
    }

    /** design-system.md 11절: 달력 칸과 홈 펫 카드는 왼쪽 단추를 누르는 동안 눌리고 떼면 돌아온다. 칸 바탕은 MINT_SOFT로 간다. 고르기는 지금처럼 누름 끝에. */
    @Test
    void cellAndPetCardPressWithTheMouse() {
        try (PressClock clock = new PressClock()) {
            DayCell c = cell(18, TWO, true, false);
            PetCard card = new PetCard(PetCardTest.data(PetKind.CAT, 0), new Bubble(), () -> { });
            Input.mouse(c, MouseEvent.MOUSE_PRESSED);
            Input.mouse(card, MouseEvent.MOUSE_PRESSED);
            clock.at(80);
            // 칸이 눌린 색을 실제로 쓰고(왼쪽 가운데 (6, 20)) 0.9로 줄어 왼쪽 끝 (3, 20)이 비는지 그림의 숫자로 본다.
            BufferedImage down = paint(c, 40, 40);
            assertEquals(List.of(Theme.MINT_SOFT.getRGB(), true), List.of(down.getRGB(6, 20), down.getRGB(3, 20) >>> 24 < 255));
            assertEquals(1, Press.of(card).value(), 1e-9);
            Input.mouse(c, MouseEvent.MOUSE_RELEASED);
            Input.mouse(card, MouseEvent.MOUSE_EXITED);
            Input.mouse(c, MouseEvent.MOUSE_CLICKED);
            clock.at(240);
            assertEquals(List.of(0.0, 0.0), List.of(Press.of(c).value(), Press.of(card).value()));
            assertEquals(List.of(d(18)), picks);
            BufferedImage up = paint(c, 40, 40);
            assertEquals(List.of(Theme.DAY_TODAY.getRGB(), 255), List.of(up.getRGB(6, 20), up.getRGB(3, 20) >>> 24));
        }
    }
}
