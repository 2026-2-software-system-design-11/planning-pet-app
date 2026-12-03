package planningpet.schedule.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.Timer;
import planningpet.common.view.Card;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Theme;

/**
 * 놓은 자리 옆 작은 글 상자(D-99, 05 일정관리 "끌어 놓기"). 놓은 결과와 "되돌리기"는 5초, 놓지 못한 까닭은 3초 보이고, 마우스를 올린
 * 동안은 머문다. 옮기는 몫은 docs/porting/drag.md C2c.
 */
final class DropNote extends Card {
    static final int PLACED_MILLIS = 5000;
    static final int WHY_MILLIS = 3000;
    final JLabel text = new JLabel();
    final JButton undo = new JButton("되돌리기");
    final Timer timer = new Timer(PLACED_MILLIS, e -> close());
    private Runnable undoing;

    DropNote() {
        super(new BorderLayout(8, 0), Theme.BUBBLE_RADIUS);
        setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 6));
        text.setFont(Theme.font(12));
        undo.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
        undo.setFont(Theme.bold(12));
        undo.setForeground(Theme.TASK_TEXT);
        add(text, BorderLayout.CENTER);
        add(undo, BorderLayout.EAST);
        timer.setRepeats(false);
        undo.addActionListener(e -> {
            Runnable u = undoing;
            close();
            u.run();
        });
        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                timer.stop();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                // 마우스가 아직 상자 안(단추 위)이면 머문다. 보이지 않는 상자의 마우스 자리는 없다(창 없이는 묻지 않는다, TaskRows 줄과 같다).
                if (isVisible() && !(isShowing() && getMousePosition(true) != null)) {
                    timer.restart();
                }
            }
        };
        addMouseListener(hover);
        undo.addMouseListener(hover);
        setVisible(false);
    }

    /**
     * 글을 보인다. undo가 있으면 "되돌리기"와 함께 5초, 없으면 3초. x, y는 상자 왼쪽 위, right는 그 자리에 둘 수 없을 때 오른쪽 끝.
     * 놓인 블록 block이 있고 양쪽 다 자리가 없으면 블록 바로 아래(보이는 칸 안에 자리가 없으면 위)에 블록 왼쪽 끝을 맞춘다(S158).
     */
    void open(String message, Runnable undo, int x, int y, int right, Rectangle block) {
        text.setText(message);
        undoing = undo;
        this.undo.setVisible(undo != null);
        Dimension size = getPreferredSize();
        int maxX = getParent().getWidth() - size.width - 2;
        // 시간표의 보이는 아래 끝에서는 잘리지 않게 위로 올린다.
        Rectangle seen = ((JComponent) getParent()).getVisibleRect();
        int maxY = (seen.isEmpty() ? getParent().getHeight() : seen.y + seen.height) - size.height - 2;
        x = x > maxX ? right - size.width : x;
        if (x < 0 && block != null) {
            x = Math.min(block.x, maxX);
            y = block.y + block.height + 2 <= maxY ? block.y + block.height + 2 : block.y - size.height - 2;
        }
        // 마우스가 창 오른쪽 밖이면 왼쪽 자리도 밖이라 오른쪽 끝 안으로 당긴다(S248).
        setBounds(Math.max(0, Math.min(x, maxX)), Math.max(0, Math.min(y, maxY)), size.width, size.height);
        timer.setInitialDelay(undo != null ? PLACED_MILLIS : WHY_MILLIS);
        timer.restart();
        setVisible(true);
        revalidate();
        repaint();
    }

    /** 되돌린 뒤의 글 message를 같은 자리에 되돌리기 없이 보인다(D-138). null이면 닫힌 채다. */
    void say(String message) {
        if (message != null) {
            open(message, null, getX(), getY(), getX() + getWidth(), null);
        }
    }

    /** 상자를 닫는다. */
    void close() {
        timer.stop();
        undoing = null;
        setVisible(false);
    }
}
