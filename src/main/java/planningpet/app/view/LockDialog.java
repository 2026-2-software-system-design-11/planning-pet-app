package planningpet.app.view;

import java.awt.Component;
import java.awt.Dialog;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Path;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import planningpet.common.view.AppIcon;

/** 이미 켜져 있는지 확인하지 못함 창(05 그 밖의 창과 알림, 02 UC-01 1c, D-129). 06 24번의 failure가 있으면 Main이 앱을 켜면서 띄운다. */
public final class LockDialog {
    static final String TITLE = "이미 켜져 있는지 확인하지 못했어요";
    static final String ONE = "플래닝펫을 두 개 켜면 포인트가 옛 값으로 돌아갈 수 있어요. 하나만 켜 주세요";

    private LockDialog() {
    }

    /** 창을 띄우고 바로 돌아온다. 앱의 다른 창을 막지 않고, 막는 창(고르기 창, 일정 입력 창)에 막히지 않는다. */
    public static void show(Component parent, IOException failure, Path file) {
        JDialog dialog = AppIcon.dialog(pane(failure, file), parent, TITLE);
        dialog.setModalityType(Dialog.ModalityType.MODELESS);
        dialog.setModalExclusionType(Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
        dialog.setVisible(true);
    }

    /** 창 내용. 쓸 권한이 없는 것(읽기 전용)과 그 밖(Windows에서 다른 프로그램이 잡은 것 포함)을 예외의 종류로 가른다. */
    public static JOptionPane pane(IOException failure, Path file) {
        boolean denied = failure instanceof AccessDeniedException;
        return UnreadableDialog.pane(List.of(ONE,
                denied ? "파일을 쓸 수 없게 되어 있어요" : "다른 프로그램이 파일을 잡고 있거나 파일을 열 수 없어요",
                denied ? "파일과 폴더가 읽기 전용인지, 쓰기 권한이 있는지 확인해 주세요" : "백신이나 백업 프로그램이 끝난 뒤 앱을 끝냈다가 다시 켜 주세요",
                UnreadableDialog.WHERE), file, JOptionPane.WARNING_MESSAGE);
    }
}
