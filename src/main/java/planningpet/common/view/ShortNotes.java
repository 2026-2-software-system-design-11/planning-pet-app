package planningpet.common.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;

/** 앱 창 맨 아래 가운데의 짧은 글들(06 36번, D-147). 이벤트 스레드에서만 쓴다. */
public final class ShortNotes {
    static final int GAP = 12;
    /** 보이는 글들. 아래부터다. */
    final List<Note> notes = new ArrayList<>();
    private JLayeredPane pane = new JLayeredPane();

    /** 창 내용 위에 글을 둔다. */
    public void on(JRootPane root) {
        pane = root.getLayeredPane();
    }

    /** 단추 없는 글을 보인다. */
    public void show(String text) {
        add(new Note(text));
    }

    private void add(Note note) {
        notes.add(note);
        pane.add(note, JLayeredPane.PALETTE_LAYER);
        place();
    }

    /** 첫 글을 창 맨 아래에서 GAP 위 가운데에, 다음 글을 바로 위에 놓는다. */
    private void place() {
        int bottom = pane.getHeight() - GAP;
        for (Note n : notes) {
            Dimension size = n.getPreferredSize();
            bottom -= size.height;
            n.setBounds((pane.getWidth() - size.width) / 2, bottom, size.width, size.height);
            n.revalidate();
        }
        pane.repaint();
    }

    /** 글 하나. */
    static final class Note extends Card {
        final JLabel text;

        Note(String message) {
            super(new BorderLayout(8, 0), Theme.BUBBLE_RADIUS);
            text = new JLabel(message);
            text.setFont(Theme.font(12));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 6));
            add(text, BorderLayout.CENTER);
        }
    }
}
