package planningpet.app.view;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Path;
import java.util.List;
import javax.swing.JOptionPane;
import planningpet.common.view.AppIcon;

/** 이미 켜져 있는지 확인하지 못함 창(05 그 밖의 창과 알림, 02 UC-01 1c, D-129). 06 24번의 failure가 있으면 Main이 앱을 켜기 전에 띄운다. */
public final class LockDialog {
    static final String TITLE = "이미 켜져 있는지 확인하지 못했어요";
    static final String ONE = "플래닝펫을 두 개 켜면 포인트가 옛 값으로 돌아갈 수 있어요. 하나만 켜 주세요";
    static final String OPENING = "확인을 누르면 앱을 켜요";

    private LockDialog() {
    }

    /** 창을 띄우고 확인이나 닫기를 누를 때까지 기다린다. 앱을 켜는 일은 부른 쪽(Main)이 한다. */
    public static void show(Component parent, IOException failure, Path file) {
        AppIcon.dialog(pane(failure, file), parent, TITLE).setVisible(true);
    }

    /** 창 내용. 쓸 권한이 없는 것(읽기 전용)과 그 밖(Windows에서 다른 프로그램이 잡은 것 포함)을 예외의 종류로 가른다. */
    public static JOptionPane pane(IOException failure, Path file) {
        boolean denied = failure instanceof AccessDeniedException;
        return UnreadableDialog.pane(List.of(ONE,
                denied ? "파일을 쓸 수 없게 되어 있어요" : "다른 프로그램이 파일을 잡고 있거나 파일을 열 수 없어요",
                denied ? "파일과 폴더가 읽기 전용인지, 쓰기 권한이 있는지 확인해 주세요" : "백신이나 백업 프로그램이 끝난 뒤 앱을 끝냈다가 다시 켜 주세요",
                OPENING, UnreadableDialog.WHERE), file, JOptionPane.WARNING_MESSAGE);
    }
}
