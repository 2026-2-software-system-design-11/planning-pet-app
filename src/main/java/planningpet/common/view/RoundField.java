package planningpet.common.view;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * 모던 라운드 입력칸(디자인 시스템 5절). 카드 바탕에 CARD_LINE 가장자리, 왼쪽 선 아이콘, 비었을 때 흐린 예시 글.
 * 마우스를 올리면 MINT_LINE, 글을 쓰는 중(초점)이면 MINT 1.5px다. 홈 빠른 추가와 반려동물 이름 칸이 쓴다.
 */
public final class RoundField extends JTextField {
    private final Icons.Kind kind;
    private final String placeholder;
    private boolean over;
    /** 0이 아니면 칸 안 오른쪽에 "글자 수 / count"를 보인다. */
    private int count;

    public RoundField(Icons.Kind kind, String placeholder) {
        this.kind = kind;
        this.placeholder = placeholder;
        setOpaque(false);
        setFont(Theme.font(14));
        setForeground(Theme.INK);
        setCaretColor(Theme.INK);
        setBorder(BorderFactory.createEmptyBorder(8, kind == null ? 14 : 38, 8, 14));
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
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    /** 칸 안 오른쪽에 친 글자 수와 최대("3 / 10")를 보인다(반려동물 이름 칸). 글을 칠 때마다 다시 센다. */
    public RoundField count(int max) {
        count = max;
        Insets in = getBorder().getBorderInsets(this);
        setBorder(BorderFactory.createEmptyBorder(in.top, in.left, in.bottom, 14 + 52));
        getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                repaint();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                repaint();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                repaint();
            }
        });
        return this;
    }

    /** 칸이 비었을 때 보이는 안내 글. */
    public String placeholder() {
        return placeholder;
    }

    /** 칸 안 글자 수 표시. 세지 않는 칸이면 빈 글이다. */
    public String countText() {
        String t = getText();
        return count == 0 ? "" : t.codePointCount(0, t.length()) + " / " + count;
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(d.width, Math.max(d.height, 40));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth() - 1;
        int h = getHeight() - 2;
        int arc = Math.min(h, 2 * Theme.BUTTON_RADIUS);
        boolean focus = isFocusOwner();
        g.setColor(isEnabled() ? Theme.CARD_TOP : Theme.BTN_DISABLED);
        g.fillRoundRect(0, 0, w, h, arc, arc);
        g.setColor(focus ? Theme.MINT : over ? Theme.MINT_LINE : Theme.CARD_LINE);
        g.setStroke(new BasicStroke(focus ? 1.8f : 1f));
        g.drawRoundRect(focus ? 1 : 0, focus ? 1 : 0, w - (focus ? 2 : 0), h - (focus ? 2 : 0), arc, arc);
        int s = 17;
        if (kind != null) {
            Icons.draw(g, kind, 13, (h - s) / 2, s, focus ? Theme.ICON : Theme.INK_SUB);
        }
        if (count > 0) {
            g.setColor(Theme.INK_SUB);
            g.setFont(Theme.font(12));
            FontMetrics cm = g.getFontMetrics();
            String c = countText();
            g.drawString(c, w - 14 - cm.stringWidth(c), (h + cm.getAscent() - cm.getDescent()) / 2);
        }
        if (getText().isEmpty() && placeholder != null) {
            g.setColor(Theme.INK_DIM);
            g.setFont(getFont());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(placeholder, getInsets().left, (h + fm.getAscent() - fm.getDescent()) / 2);
        }
        g.dispose();
        super.paintComponent(graphics);
    }
}
