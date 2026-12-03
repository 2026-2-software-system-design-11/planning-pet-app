package planningpet.common.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JToggleButton;

/**
 * 켜고 끄는 스위치(디자인 시스템 5절, D-82). 하나만 눌리는 탭과 모양이 달라야 해서 알약 바탕 없이 아이콘, 글자, 오른쪽 트랙과 손잡이로
 * 그린다. 켜면 트랙이 민트이고 손잡이가 오른쪽, 끄면 TRACK 회색이고 왼쪽이다. 동작은 JToggleButton 그대로다(누르면 켜짐과 꺼짐이 바뀐다).
 */
public final class Switch extends JToggleButton {
    static final int TRACK_W = 36;
    static final int TRACK_H = 20;
    /** 초점 고리. Theme.FOCUS_RING을 따른다. */
    static final Color FOCUS = Theme.FOCUS_RING;
    private final Icons.Kind kind;
    /** 손잡이 자리. 0은 왼쪽(꺼짐), 1은 오른쪽(켜짐)이고 바뀌면 RELEASE 동안 미끄러진다(design-system.md 11절). */
    private double side, sideFrom, sideTo;
    private long sideAt;
    private boolean sliding;

    public Switch(String text, Icons.Kind kind, boolean on) {
        super(text, on);
        this.kind = kind;
        setFont(Theme.bold(13));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        side = sideTo = on ? 1 : 0;
        Press.watch(this);
        addItemListener(e -> slide());
    }

    private void slide() {
        sideFrom = side;
        sideTo = isSelected() ? 1 : 0;
        sideAt = Press.motion().now();
        if (!sliding) {
            sliding = true;
            Press.motion().play(now -> {
                double x = Press.shown(this) ? (now - sideAt) / (Motion.RELEASE * 1e6) : 1;
                side = sideFrom + (sideTo - sideFrom) * Motion.standard(x);
                repaint();
                sliding = side != sideTo;
                return sliding;
            });
        }
    }

    /** 트랙 왼쪽에서 잰 손잡이의 x와 폭. 누르는 동안 트랙 가운데 쪽으로 늘어난다(움직임 줄이기이면 늘지 않는다). */
    double[] knob() {
        double stretch = Press.motion().reduced() ? 0 : Motion.SWITCH_KNOB_STRETCH * Press.of(this).value();
        double k = TRACK_H - 4;
        return new double[] {2 + side * (TRACK_W - 4 - k - stretch), k + stretch};
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(14 + 20 + 8 + fm.stringWidth(getText()) + 12 + TRACK_W + 12, 40);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        boolean over = getModel().isRollover() && isEnabled();
        if (over) {
            g.setColor(Theme.MINT_PALE);
            g.fillRoundRect(0, 2, w - 1, h - 5, 12, 12);
        }
        Color ink = isEnabled() ? Theme.INK : Theme.INK_DIM;
        Icons.draw(g, kind, 14, (h - 20) / 2, 20, isEnabled() ? Theme.ICON : Theme.INK_DIM);
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(ink);
        g.drawString(getText(), 14 + 20 + 8, (h + fm.getAscent() - fm.getDescent()) / 2);
        int tx = w - 12 - TRACK_W;
        int ty = (h - TRACK_H) / 2;
        double lit = isEnabled() ? side : 0;
        if (lit > 0) {
            g.setPaint(new GradientPaint(0, ty, Press.mix(Theme.TRACK, Theme.MINT_TOP, lit), 0, ty + TRACK_H,
                    Press.mix(Theme.TRACK, Theme.MINT_DEEP, lit)));
        } else {
            g.setColor(Theme.TRACK);
        }
        g.fillRoundRect(tx, ty, TRACK_W, TRACK_H, TRACK_H, TRACK_H);
        g.setColor(Press.mix(Theme.CARD_LINE, Theme.MINT_DEEP, side));
        g.drawRoundRect(tx, ty, TRACK_W, TRACK_H, TRACK_H, TRACK_H);
        int k = TRACK_H - 4;
        double[] knob = knob();
        Card.shadow(g, (int) Math.round(tx + knob[0]), ty + 2, (int) Math.round(knob[1]), k, k);
        g.setColor(Color.WHITE);
        if (knob[0] % 1 == 0 && knob[1] == k) {
            g.fillOval(tx + (int) knob[0], ty + 2, k, k);
        } else {
            g.fill(new RoundRectangle2D.Double(tx + knob[0], ty + 2, knob[1], k, k, k));
        }
        if (isFocusOwner() && isEnabled()) {
            g.setColor(FOCUS);
            g.drawRoundRect(1, 3, w - 3, h - 7, h - 7, h - 7);
        }
        g.dispose();
    }
}
