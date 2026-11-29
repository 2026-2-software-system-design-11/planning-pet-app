package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;

/** 캐릭터 창 틀. 번호는 docs/porting/character.md S8h 2절. 고양이 나비(기본 목걸이)를 고른 앱 데이터에서 시작하고 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class CharacterDialogTest {
    final AppData data = Apps.data("2026-11-18T10:00");
    final MemoryStore store = new MemoryStore();
    final CharacterDialog dialog = new CharacterDialog(data, new PetController(data, new AppController(data, store, e -> { })));
    /** 물음 창이 받은 제목. 창은 띄우지 않고 answer 단추를 고른 것으로 본다(적용 0, 버리기 1, 취소 2, 닫기 -1). */
    final List<String> asked = new ArrayList<>();
    int answer;
    int closed;

    @Test
    void eCdlg1Size() {
        assertEquals(List.of(new Dimension(800, 580), new Dimension(1000, 700), new Dimension(800, 580), new Dimension(800, 580)),
                List.of(CharacterDialog.size(1000, 680), CharacterDialog.size(1500, 1050), CharacterDialog.size(800, 500),
                        CharacterDialog.size(null)));
    }

    /** 바탕은 본문 판과 같은 위에서 아래로의 그라데이션이다. 여백 안이라 글자가 없는 왼쪽 끝 세로줄의 색을 본다. */
    @Test
    void eCdlg2Content() {
        JComponent c = dialog.content();
        Insets in = c.getInsets();
        Snap.layOut(c, 800, 580);
        assertEquals(List.of("16 16 16 16", 1, "16,16 768x548"), List.of(in.top + " " + in.left + " " + in.bottom + " " + in.right,
                c.getComponentCount(), dialog.screen.getX() + "," + dialog.screen.getY() + " " + dialog.screen.getWidth() + "x"
                        + dialog.screen.getHeight()));
        BufferedImage img = Snap.paint(c, 800, 580);
        assertEquals(Theme.BG_TOP.getRGB(), img.getRGB(0, 0));
        Color bottom = new Color(img.getRGB(0, 579));
        int[] got = {bottom.getRed(), bottom.getGreen(), bottom.getBlue()};
        int[] want = {Theme.BG_BOTTOM.getRed(), Theme.BG_BOTTOM.getGreen(), Theme.BG_BOTTOM.getBlue()};
        for (int i = 0; i < 3; i++) {
            assertTrue(Math.abs(got[i] - want[i]) <= 1, bottom + " " + Theme.BG_BOTTOM);
        }
    }

    /** 창을 열고 닫기와 Esc가 부르는 판단을 돌려준다. */
    Runnable open(JRootPane root, boolean dress) {
        dialog.screen.ask = (title, pane) -> {
            asked.add(title);
            return answer;
        };
        return dialog.into(root, dress, () -> closed++);
    }

    @Test
    void eCdlg3CloseAndEscAsk() {
        JRootPane root = new JRootPane();
        Runnable leave = open(root, false);
        ActionListener esc = root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        leave.run();
        assertEquals(List.of(1, 0), List.of(closed, asked.size()));
        dialog.screen.draft.put(Slot.HAT, WearId.STRAW_HAT);
        answer = 2;
        leave.run();
        esc.actionPerformed(null);
        assertEquals(List.of(1, 2), List.of(closed, asked.size()));
        answer = 1;
        esc.actionPerformed(null);
        assertEquals(List.of(2, List.of("꾸미기", "꾸미기", "꾸미기"), 0), List.of(closed, asked, store.saves));
    }

    @Test
    void eCdlg4OpenResets() {
        dialog.screen.opened(false);
        dialog.screen.tabs[2].doClick(0);
        dialog.screen.draft.put(Slot.HAT, WearId.STRAW_HAT);
        JRootPane root = new JRootPane();
        open(root, false);
        assertEquals(List.of("상태", Map.of(Slot.NECK, WearId.BASIC_NECKLACE), true), List.of(dialog.screen.tab(), dialog.screen.draft,
                SwingUtilities.isDescendingFrom(dialog.screen, root.getContentPane())));
        dialog.screen.draft.put(Slot.HAT, WearId.STRAW_HAT);
        open(new JRootPane(), true);
        assertEquals(List.of("꾸미기", Map.of(Slot.NECK, WearId.BASIC_NECKLACE)), List.of(dialog.screen.tab(), dialog.screen.draft));
    }
}
