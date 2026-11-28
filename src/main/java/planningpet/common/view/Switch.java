package planningpet.common.view;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import javax.swing.JToggleButton;

/**
 * 켜고 끄는 스위치(디자인 시스템 5절, D-82). 하나만 눌리는 탭과 모양이 달라야 해서 알약 바탕 없이 아이콘, 글자, 오른쪽 트랙과 손잡이로
 * 그린다. 켜면 트랙이 민트이고 손잡이가 오른쪽, 끄면 TRACK 회색이고 왼쪽이다. 동작은 JToggleButton 그대로다(누르면 켜짐과 꺼짐이 바뀐다).
 */
public final class Switch extends JToggleButton {
    static final int TRACK_W = 36;
    static final int TRACK_H = 20;
    private final Icons.Kind kind;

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
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(14 + 20 + 8 + fm.stringWidth(getText()) + 12 + TRACK_W + 12, 40);
    }
}
