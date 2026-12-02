package planningpet.app.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import org.junit.jupiter.api.Test;

/** 이미 켜져 있는지 확인하지 못함 창. 번호는 docs/porting/tray.md 2절. */
class LockDialogTest {
    private static final Path FILE = Path.of("/Users/나비/Library/Application Support/PlanningPet/planningpet.lock");

    /** 창의 글줄과 파일 자리 칸을 위에서 아래로. */
    private static List<String> texts(JOptionPane pane) {
        return Arrays.stream((Object[]) pane.getMessage())
                .map(line -> line instanceof JLabel label ? label.getText() : ((JTextArea) line).getText()).toList();
    }

    private static void check(IOException failure, String cause, String next) {
        JOptionPane pane = LockDialog.pane(failure, FILE);
        assertEquals(List.of("플래닝펫을 두 개 켜면 포인트가 옛 값으로 돌아갈 수 있어요. 하나만 켜 주세요", cause, next,
                "확인을 누르면 앱을 켜요", "파일 위치", FILE.toString()), texts(pane));
        assertEquals(JOptionPane.WARNING_MESSAGE, pane.getMessageType());
        assertEquals(List.of("확인"), List.of(pane.getOptions()));
    }

    @Test
    void E_ONE_7_readOnlyAndHeldByOtherProgram() {
        assertEquals("이미 켜져 있는지 확인하지 못했어요", LockDialog.TITLE);
        check(new AccessDeniedException(FILE.toString()), "파일을 쓸 수 없게 되어 있어요", "파일과 폴더가 읽기 전용인지, 쓰기 권한이 있는지 확인해 주세요");
        String held = "다른 프로그램이 파일을 잡고 있거나 파일을 열 수 없어요";
        String later = "백신이나 백업 프로그램이 끝난 뒤 앱을 끝냈다가 다시 켜 주세요";
        check(new FileSystemException(FILE.toString(), null, "사용 중"), held, later);
        check(new IOException("No locks available"), held, later);
    }
}
