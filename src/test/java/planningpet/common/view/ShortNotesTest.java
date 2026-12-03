package planningpet.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import javax.swing.JRootPane;
import org.junit.jupiter.api.Test;

/** 짧은 글(06 36번). 창 없이 창 내용 1000x680에 둔다. */
class ShortNotesTest {
    private static final String DELETED = "다른 창에서 지운 할 일이에요";
    private final ShortNotes notes = new ShortNotes();
    private final JRootPane root = new JRootPane();

    ShortNotesTest() {
        notes.on(root);
        Snap.layOut(root, 1000, 680);
    }

    /** 보이는 글, 아래부터. 놓인 자리가 가운데이고 바로 위인지도 본다. */
    private List<String> texts() {
        int bottom = root.getHeight() - 12;
        for (ShortNotes.Note n : notes.notes) {
            int w = n.getPreferredSize().width;
            int h = n.getPreferredSize().height;
            assertEquals(List.of((root.getWidth() - w) / 2, bottom - h, w, h), List.of(n.getX(), n.getY(), n.getWidth(), n.getHeight()));
            bottom -= h;
        }
        assertEquals(notes.notes.size() + 1, root.getLayeredPane().getComponentCount(), "창 내용과 글뿐이다");
        return notes.notes.stream().map(n -> n.text.getText()).toList();
    }

    @Test
    void T_SN_1_place() {
        notes.show(DELETED);
        assertEquals(List.of(DELETED), texts());
        assertEquals(668, notes.notes.get(0).getBounds().getMaxY());
    }
}
