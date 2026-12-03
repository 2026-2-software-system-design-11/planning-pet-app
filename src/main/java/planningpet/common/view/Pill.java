package planningpet.common.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JToggleButton;

/**
 * 알약 모양 탭(캐릭터 창의 펫 탭과 상태, 꾸미기, 정보 탭, 나의 방의 분류 탭과 펫 칩). 고르면 민트로 채우고 흰 글자, 아니면 흰 바탕에 옅은
 * 테두리다. 그림(펫 얼굴)이나 아이콘을 글자 앞에 둘 수 있고, 글자 옆 작은 글(펫 종류)과 둘째 줄(레벨)을 둘 수 있다. docs/porting/character.md S8d.
 */
public class Pill extends JToggleButton {
    private final Icons.Kind kind;
    private BufferedImage picture;
    private String second;
    /** 첫 줄 글자 옆의 작은 글("고양이"). null이면 없다(D-81). */
    private String small;
    private boolean smallBelow;
    /** 두 줄 알약을 6 낮게 둔다(낮은 펫 패널의 펫 탭, D-155). */
    private boolean dense;
    private final int size;
    /** 좁은 자리에서 아이콘이나 그림을 빼고 글자만 보인다(그림은 나의 방 펫 칩, docs/porting/room.md S7i O3). */
    private boolean showIcon = true;
    /** 글 양옆 여백의 합. 좁은 줄(나의 방 분류 탭, D-155)에서 줄인다. */
    private int pad;

    public Pill(String text, Icons.Kind kind, int size) {
        super(text);
        this.kind = kind;
        this.size = size;
        pad = fullPad();
        setFont(Theme.bold(size));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Press.watch(this);
    }

    /** 글자 앞 그림(펫 얼굴). */
    public Pill picture(BufferedImage im) {
        this.picture = im;
        revalidate();
        repaint();
        return this;
    }

    /** 둘째 줄 글자("Lv. 5"). null이면 한 줄이다. */
    public Pill second(String text) {
        this.second = text;
        revalidate();
        repaint();
        return this;
    }

    /** 첫 줄 글자 옆 작은 글("고양이", D-81). null이면 없다. */
    public Pill small(String text) {
        this.small = text;
        revalidate();
        repaint();
        return this;
    }

    /** 작은 글을 이름 옆이 아니라 둘째 줄 글 옆에 둔다(캐릭터 창의 펫 탭, D-155). */
    public Pill smallBelow() {
        smallBelow = true;
        revalidate();
        repaint();
        return this;
    }

    public String small() {
        return small;
    }

    /** 넣은 둘째 줄 글(없으면 null). */
    public String second() {
        return second;
    }

    /** 줄이지 않은 양옆 여백의 합. */
    public int fullPad() {
        return size * 2 + 6;
    }

    /** 글 양옆 여백의 합을 바꾼다. */
    public void pad(int px) {
        if (pad != px) {
            pad = px;
            revalidate();
            repaint();
        }
    }

    public void dense(boolean on) {
        if (dense != on) {
            dense = on;
            revalidate();
            repaint();
        }
    }

    private Font smallFont() {
        return Theme.font(Math.max(10, size - 3));
    }

    /** 첫 줄(글자와 작은 글)의 폭. */
    private int firstLine(FontMetrics fm) {
        return firstLine(fm, getText());
    }

    private int firstLine(FontMetrics fm, String text) {
        return fm.stringWidth(text) + (smallBelow ? 0 : smallWidth());
    }

    /** 둘째 줄의 폭. */
    private int secondLine() {
        return getFontMetrics(Theme.bold(size - 1)).stringWidth(second) + (smallBelow ? smallWidth() : 0);
    }

    /** 글 뒤 작은 글의 폭(사이 5까지). 없으면 0이다. */
    private int smallWidth() {
        return small == null ? 0 : 5 + getFontMetrics(smallFont()).stringWidth(small);
    }

    /** 글자 앞 표시(그림이나 아이콘)의 폭. 그림이 아이콘보다 앞선다. */
    private int mark() {
        return !showIcon ? 0 : picture != null ? size * 2 + 6 : kind != null ? size + 4 : 0;
    }

    /**
     * 그릴 첫 줄 글자. 알맞은 폭보다 좁아 첫 줄이 들어가지 않으면 글자 끝을 "…"로 줄이고 작은 글은 그대로 둔다(Ui.fit). 프로토타입과
     * 일부러 다름(칸 밖으로 넘쳐 잘렸다, docs/porting/README.md 4절 S8e, 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
     */
    String shown() {
        FontMetrics fm = getFontMetrics(getFont());
        int room = getWidth() - (mark() + (mark() > 0 ? 8 : 0) + pad);
        if (firstLine(fm) <= room) {
            return getText();
        }
        return Ui.fit(getText(), fm, room - (smallBelow ? 0 : smallWidth()));
    }

    public void showIcon(boolean on) {
        if (showIcon != on) {
            showIcon = on;
            revalidate();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int text = firstLine(fm);
        if (second != null) {
            text = Math.max(text, secondLine());
        }
        int h = second != null ? size * 3 + (dense ? 4 : 10) : size + 18;
        int gap = mark() > 0 ? 8 : 0;
        return new Dimension(text + mark() + gap + pad, Math.max(h, picture != null ? size * 2 + 14 : 0));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int w = getWidth() - 1;
        int h = getHeight() - 3;
        int r = second != null || picture != null ? 14 : Math.min(h, 2 * Theme.BUTTON_RADIUS);
        boolean on = isSelected();
        Press press = Press.of(this);
        press.apply(g);
        Card.shadow(g, 0, 0, w, h, r);
        if (on) {
            g.setPaint(new GradientPaint(0, 0, press.mix(Theme.MINT_TOP, Theme.MINT_DEEP), 0, h, Theme.MINT_DEEP));
        } else {
            g.setColor(press.mix(getModel().isRollover() ? Theme.MINT_PALE : Theme.CARD_TOP, Theme.MINT_SOFT));
        }
        g.fillRoundRect(0, 0, w, h, r, r);
        g.setColor(on ? Theme.MINT_DEEP : Theme.CARD_EDGE);
        g.drawRoundRect(0, 0, w, h, r, r);
        Color ink = on ? Theme.ON_PRIMARY : Theme.INK;
        if (!isEnabled()) {
            ink = Theme.INK_DIM;
        }
        FontMetrics fm = g.getFontMetrics(getFont());
        String text = shown();
        int textW = firstLine(fm, text);
        if (second != null) {
            textW = Math.max(textW, secondLine());
        }
        int gap = mark() > 0 ? 8 : 0;
        int x = (w - (mark() + gap + textW)) / 2;
        if (picture != null && showIcon) {
            Images.fit(g, picture, x, 4, mark(), h - 8);
        } else if (kind != null && showIcon) {
            Color line = !isEnabled() ? Theme.INK_DIM : on ? Theme.ON_PRIMARY : Theme.ICON;
            Icons.draw(g, kind, x, (h - size - 2) / 2, size + 2, line);
        }
        int tx = x + mark() + gap;
        g.setColor(ink);
        g.setFont(getFont());
        int base = second == null ? (h + fm.getAscent() - fm.getDescent()) / 2 : h / 2 - 2;
        g.drawString(text, tx, base);
        if (small != null) {
            g.setFont(smallFont());
            Color subOn = new Color(Theme.ON_PRIMARY.getRed(), Theme.ON_PRIMARY.getGreen(), Theme.ON_PRIMARY.getBlue(), 210);
            g.setColor(!isEnabled() ? Theme.INK_DIM : on ? subOn : Theme.INK_SUB);
            int before = smallBelow ? g.getFontMetrics(Theme.bold(size - 1)).stringWidth(second) : fm.stringWidth(text);
            g.drawString(small, tx + before + 5, smallBelow ? h / 2 + size + 1 : base);
            g.setColor(ink);
        }
        if (second != null) {
            g.setFont(Theme.bold(size - 1));
            g.drawString(second, tx, h / 2 + size + 1);
        }
        g.dispose();
    }
}
