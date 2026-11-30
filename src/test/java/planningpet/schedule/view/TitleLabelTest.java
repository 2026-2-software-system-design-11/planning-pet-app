package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;

/**
 * 목록 줄의 제목 칸. 번호는 docs/porting/task-rows.md S3t 2절. 그림은 모두 글이라 기준 그림 대신 같은 글꼴로 정한 자리에 그린 그림과
 * 견준다.
 */
class TitleLabelTest {
    static final String LONG = "졸업 작품 기획서 마무리하고 교수님께 메일 보내기";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 16);

    static TaskRows.TitleLabel label(String title, String memo, boolean done, int w, int h) {
        Task t = new Task("a", 1, Kind.TASK, title, DAY, null, 30, memo, false, Category.OTHER, null, null, null, null, done,
                done ? DAY : null, 0, 0, null, null);
        TaskRows.TitleLabel l = new TaskRows.TitleLabel(t, "", false);
        l.setSize(w, h);
        return l;
    }

    /** 칸이 text를 그리는지, 그림이 text를 (0, y)에, strike가 0 이상이면 그 줄에 취소선을, memo면 그 뒤 5에 "메모"를 그린 것과 같은지 본다. */
    static void draws(TaskRows.TitleLabel l, String text, int y, int strike, boolean memo) {
        assertEquals(text, l.shown());
        int w = l.getWidth();
        int h = l.getHeight();
        BufferedImage got = new BufferedImage(w + 4, h + 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = got.createGraphics();
        l.paint(g);
        g.dispose();
        BufferedImage want = new BufferedImage(w + 4, h + 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D e = want.createGraphics();
        e.clipRect(0, 0, w, h);
        e.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        e.setFont(Theme.font(14));
        e.setColor(strike >= 0 ? Theme.INK_DIM : Theme.INK);
        e.drawString(text, 0, y);
        int tw = e.getFontMetrics().stringWidth(text);
        if (strike >= 0) {
            e.fillRect(0, strike, tw, 1);
        }
        if (memo) {
            e.setFont(Theme.font(11));
            e.setColor(Theme.INK_DIM);
            e.drawString("메모", tw + 5, y);
        }
        e.dispose();
        int differ = 0;
        for (int yy = 0; yy < got.getHeight(); yy++) {
            for (int x = 0; x < got.getWidth(); x++) {
                differ += got.getRGB(x, yy) == want.getRGB(x, yy) ? 0 : 1;
            }
        }
        assertEquals(0, differ, text + "에서 다른 픽셀 수");
    }

    /** 일정관리 목록의 줄 앞 날짜 date를 단 폭 200의 "토익 공부" 칸(docs/porting/schedule.md S5a). dim이면 흐린 글이다. */
    private static TaskRows.TitleLabel dated(String date, String memo, boolean dim) {
        Task t = new Task("a", 1, Kind.TASK, "토익 공부", DAY, null, 30, memo, false, Category.OTHER, null, null, null, null, false, null,
                0, 0, null, null);
        TaskRows.TitleLabel l = new TaskRows.TitleLabel(t, date, dim);
        l.setSize(200, 24);
        return l;
    }

    /** 칸을 그린 그림에서 가장 진한 픽셀의 알파. 흐린 글(INK_DIM)은 그 알파를 넘지 않는다. */
    private static int darkest(TaskRows.TitleLabel l) {
        return Arrays.stream(Snap.pixels(Snap.paint(l))).map(p -> p >>> 24).max().orElse(0);
    }

    @Test
    void eWrow1DateAndTitleWidth() {
        TaskRows.TitleLabel l = dated("11/19 ", "단어", false);
        assertEquals("<html>11/19 토익 공부 <font size='2' color='" + Theme.hex(Theme.INK_SUB) + "'>메모</font></html>", l.getText());
        FontRenderContext frc = l.getFontMetrics(l.getFont()).getFontRenderContext();
        int date = Ui.width("11/19 ", l.getFont(), frc);
        int whole = date + Ui.width("토익 공부", l.getFont(), frc) + l.getFontMetrics(Theme.font(11)).stringWidth("메모") + 5;
        l.setSize(whole, 24);
        assertEquals("토익 공부", l.shown());
        l.setSize(whole - 1, 24);
        assertTrue(l.shown().endsWith("…"));
        // 날짜는 줄이지 않는다. 날짜 폭뿐이면 제목이 한 글자와 "…"다.
        l.setSize(date, 24);
        assertEquals("토…", l.shown());
        assertEquals("<html>12/1 토익 공부</html>", dated("12/1 ", "", false).getText());
    }

    @Test
    void eWrow2Dim() {
        assertEquals(Theme.INK_DIM.getAlpha(), darkest(dated("11/16 ", "", true)));
        assertEquals(255, darkest(dated("11/16 ", "", false)));
    }

    @Test
    void eTitle1Fits() {
        TaskRows.TitleLabel l = label("토익 공부", "", false, 200, 24);
        draws(l, "토익 공부", 17, -1, false);
        assertEquals("<html>토익 공부</html>", l.getText());
        assertEquals(new Dimension(40, 24), l.getPreferredSize());
        assertEquals(new Dimension(0, 0), l.getMinimumSize());
        assertEquals(Theme.font(14), l.getFont());
        assertFalse(l.isOpaque());
    }

    @Test
    void eTitle2Long() {
        draws(label(LONG, "", false, 120, 24), "졸업 작품 기획서 마…", 17, -1, false);
        TaskRows.TitleLabel wide = label(LONG, "", false, 600, 24);
        draws(wide, LONG, 17, -1, false);
        assertEquals("<html>" + LONG + "</html>", wide.getText());
    }

    @Test
    void eTitle3Memo() {
        TaskRows.TitleLabel l = label("토익 공부", "단어 50개", false, 200, 24);
        draws(l, "토익 공부", 17, -1, true);
        assertEquals("<html>토익 공부 <font size='2' color='" + Theme.hex(Theme.INK_SUB) + "'>메모</font></html>", l.getText());
        draws(label(LONG, "단어 50개", false, 120, 24), "졸업 작품 기획…", 17, -1, true);
    }

    @Test
    void eTitle4BlankMemo() {
        TaskRows.TitleLabel l = label("토익 공부", "   ", false, 200, 24);
        draws(l, "토익 공부", 17, -1, false);
        assertEquals("<html>토익 공부</html>", l.getText());
    }

    @Test
    void eTitle5Done() {
        TaskRows.TitleLabel l = label("토익 공부", "", true, 200, 24);
        draws(l, "토익 공부", 17, 12, false);
        assertEquals("<html><s>토익 공부</s></html>", l.getText());
        draws(label(LONG, "", true, 120, 24), "졸업 작품 기획서 마…", 17, 12, false);
        TaskRows.TitleLabel memo = label("토익 공부", "단어", true, 200, 24);
        draws(memo, "토익 공부", 17, 12, true);
        assertEquals("<html><s>토익 공부</s> <font size='2' color='" + Theme.hex(Theme.INK_SUB) + "'>메모</font></html>", memo.getText());
    }

    @Test
    void eTitle6Html() {
        TaskRows.TitleLabel l = label("<b>A&B</b>", "", false, 200, 24);
        draws(l, "<b>A&B</b>", 17, -1, false);
        assertEquals("<html>&lt;b&gt;A&amp;B&lt;/b&gt;</html>", l.getText());
    }

    @Test
    void eTitle7Narrow() {
        draws(label(LONG, "", false, 20, 24), "졸…", 17, -1, false);
        draws(label(LONG, "", false, 0, 24), "졸…", 17, -1, false);
        draws(label(LONG, "m", false, 10, 24), "졸…", 17, -1, true);
        draws(label("가", "", false, 5, 24), "가…", 17, -1, false);
        Task t = new Task("a", 1, Kind.TASK, "토익 공부", DAY, null, 30, "", false, Category.OTHER, null, null, null, null, false, null,
                0, 0, null, null);
        assertEquals("토…", new TaskRows.TitleLabel(t, "", false).shown());
    }

    @Test
    void eTitle8Height() {
        draws(label("토익 공부", "", true, 200, 40), "토익 공부", 25, 20, false);
        draws(label("토익 공부", "", true, 200, 10), "토익 공부", 10, 5, false);
    }

    /** 프로토타입과 일부러 다름(06 읽는 법, #450). 프로토타입은 폭 5에서 이모지의 앞 반쪽과 "…"였다. */
    @Test
    void eTitle9Emoji() {
        draws(label("😀공부", "", false, 5, 24), "😀…", 17, -1, false);
        draws(label("😀공부", "", false, 30, 24), "😀…", 17, -1, false);
        draws(label("가나😀다라", "", false, 48, 24), "가나…", 17, -1, false);
        draws(label("가나😀다라", "", false, 49, 24), "가나😀…", 17, -1, false);
    }

    /**
     * E-TITLE-10(#502): 같은 이름과 크기의 HTML 라벨을 먼저 재어도 제목 칸은 그리는 글꼴 자신의 글자로 잰다. Linux에서는 이모지 없는 HTML
     * 라벨(달력 날짜 칸 같은 것)이 대체 글꼴 붙은 합성 글꼴로 FontMetrics 캐시 자리를 먼저 잡는다. 다른 검사가 쓰지 않는 크기 15로 본다.
     */
    @Test
    void eTitle10OwnFont() {
        JLabel html = new JLabel("<html>가나다라</html>");
        html.setFont(Theme.font(15));
        html.getPreferredSize();
        TaskRows.TitleLabel narrow = label("가나😀다라", "", false, 52, 24);
        TaskRows.TitleLabel wide = label("가나😀다라", "", false, 53, 24);
        narrow.setFont(Theme.font(15));
        wide.setFont(Theme.font(15));
        assertEquals(List.of("가나…", "가나😀…"), List.of(narrow.shown(), wide.shown()));
    }
}
