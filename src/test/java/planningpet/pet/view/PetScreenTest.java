package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;

/** 나의 방 화면 틀, 머리 카드, 펫 칩. 번호는 docs/porting/room.md S7i 2절이다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class PetScreenTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final List<String> errors = new ArrayList<>();
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, errors::add);
    private final PetScreen screen = new PetScreen(data, app);

    /** 펫 패널 폭은 가운데 줄 폭의 4분의 1을 270~360으로, 사이 12, 나머지가 방 카드다. 상점 칸은 높이 236이다. */
    @Test
    void eRhead3Middle() {
        int[][] want = {{804, 522, 534, 270}, {1200, 888, 900, 300}, {1600, 1228, 1240, 360}};
        for (int[] w : want) {
            Snap.layOut(screen, w[0], 700);
            assertEquals(new Rectangle(0, 0, w[0], 452), screen.middle.getBounds());
            assertEquals(new Rectangle(0, 0, w[1], 452), screen.roomCard.getBounds());
            assertEquals(new Rectangle(w[2], 0, w[3], 452), screen.side.getBounds());
            assertEquals(new Rectangle(5, 5, w[1] - 10, 440), screen.room.getBounds());
            assertEquals(new Rectangle(0, 464, w[0], 236), screen.shop.getBounds());
        }
        assertEquals(new Insets(12, 12, 14, 12), screen.side.getInsets());
    }
}
