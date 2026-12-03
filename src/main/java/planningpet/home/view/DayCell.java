package planningpet.home.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.function.Consumer;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.model.CellPreview;

/**
 * 홈 달력의 날짜 칸 하나(05 홈 "달력", D-86, 06 26번).
 * 글(getText)은 숫자, 일의 수, 마감 표시의 HTML이고 그림은 깔끔한 모던 달력 칸으로 그린다.
 */
final class DayCell extends JLabel {
    private final LocalDate date;
    private final CellPreview preview;
    private final boolean today;
    private final boolean picked;
    private boolean over;
    private boolean blank;

    DayCell(LocalDate date, CellPreview preview, boolean today, boolean picked, Consumer<LocalDate> onPick) {
        super("", SwingConstants.CENTER);
        this.date = date;
        this.preview = preview;
        this.today = today;
        this.picked = picked;
        String day = picked ? "<b>" + date.getDayOfMonth() + "</b>" : String.valueOf(date.getDayOfMonth());
        String count = preview.text();
        String countHex = preview.open() ? Theme.hex(Theme.TASK_TEXT) : Theme.hex(Theme.INK_SUB);
        setText("<html><center>" + day + (count.isEmpty() ? "" : "<br><font size='2' color='"
                + countHex + "'>" + count + "</font>")
                + (preview.due().isEmpty() ? "" : " <font size='2' color='" + Theme.hex(Theme.DANGER) + "'>마감</font>")
                + "</center></html>");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (!preview.due().isEmpty()) {
            setToolTipText(String.join(", ", preview.due().stream().map(t -> t + " 마감").toList()));
        }
        Press.watchMouse(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                over = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                over = false;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                onPick.accept(date);
            }
        });
    }

    void blankText() {
        blank = true;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        int r = 10;
        Press press = Press.of(this);
        press.apply(g); // 칸 바탕과 숫자, 글이 함께 준다(design-system.md 11절)
        if (today || over || press.value() > 0) {
            Color clear = new Color(Theme.MINT_SOFT.getRGB() & 0xFFFFFF, true);
            g.setColor(press.mix(today ? Theme.DAY_TODAY : over ? Theme.DAY : clear, Theme.MINT_SOFT));
            g.fillRoundRect(2, 1, w - 4, h - 2, r, r);
        }
        if (picked) {
            g.setColor(Theme.MINT);
            g.setStroke(new BasicStroke(1.8f));
            g.drawRoundRect(2, 1, w - 5, h - 3, r, r);
        }
        g.setFont(today || picked ? Theme.bold(13) : Theme.font(13));
        FontMetrics fm = g.getFontMetrics();
        String count = preview.text();
        String n = blank ? "" : String.valueOf(date.getDayOfMonth());
        int numY = count.isEmpty() ? (h + fm.getAscent() - fm.getDescent()) / 2 : h / 2 - 1;
        int dow = date.getDayOfWeek().getValue() % 7;
        g.setColor(dow == 0 ? Theme.SUNDAY : dow == 6 ? Theme.SATURDAY : Theme.INK);
        int numW = fm.stringWidth(n);
        int numX = (w - numW) / 2;
        g.drawString(n, numX, numY);
        if (!preview.due().isEmpty()) {
            g.setColor(Theme.DANGER);
            g.fillOval(Math.min(w - 8, numX + numW + 2), numY - fm.getAscent(), 5, 5);
        }
        if (!count.isEmpty() && !blank) {
            g.setFont(Theme.bold(10));
            FontMetrics cm = g.getFontMetrics();
            String shown = Ui.fit(count, cm, w - 6);
            g.setColor(preview.open() ? Theme.TASK_TEXT : Theme.INK_DIM);
            g.drawString(shown, (w - cm.stringWidth(shown)) / 2, h / 2 + cm.getAscent() + 1);
        }
        g.dispose();
    }
}
