package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.Test;

/** docs/porting/examples.md의 E-TOUR-5. 창은 띄우지 않고 내용만 본다. */
class TourDialogTest {
    @Test
    void E_TOUR_5_pane() {
        JOptionPane pane = TourDialog.pane("물음", "예시만 지우고 보리와 계속하기");
        assertEquals("둘러보기를 끝낼까요?", TourDialog.TITLE);
        assertEquals(List.of("물음", JOptionPane.QUESTION_MESSAGE, "취소"),
                List.of(pane.getMessage(), pane.getMessageType(), pane.getInitialValue()));
        assertArrayEquals(new Object[] {"처음부터 시작하기", "예시만 지우고 보리와 계속하기", "취소"}, pane.getOptions());
    }
}
