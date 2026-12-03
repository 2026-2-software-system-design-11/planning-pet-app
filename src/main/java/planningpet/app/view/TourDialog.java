package planningpet.app.view;

import java.awt.Component;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import planningpet.common.view.AppIcon;

/** 둘러보기 끝내기 창(05 "그 밖의 창과 알림", D-153). */
public final class TourDialog {
    static final String TITLE = "둘러보기를 끝낼까요?";
    static final String START_OVER = "처음부터 시작하기";
    static final String CANCEL = "취소";

    private TourDialog() {
    }

    /** 창을 띄우고 고른 단추의 번호를 돌려준다. 창을 닫았으면 -1이다. */
    public static int choose(Component parent, String question, String keep) {
        JOptionPane pane = pane(question, keep);
        JDialog dialog = AppIcon.dialog(pane, parent, TITLE);
        pane.selectInitialValue();
        dialog.setVisible(true);
        dialog.dispose();
        return List.of(pane.getOptions()).indexOf(pane.getValue() == null ? "" : pane.getValue());
    }

    /** 창 내용. 처음 골라 둔 단추는 취소라 Enter는 취소다(S518). */
    static JOptionPane pane(String question, String keep) {
        return new JOptionPane(question, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
                new Object[] {START_OVER, keep, CANCEL}, CANCEL);
    }
}
