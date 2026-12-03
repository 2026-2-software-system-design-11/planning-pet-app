package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;

/** 다른 앱의 저장을 따라가는 구매 확인 창과 상점 단추(D-157, #885). 한 파일을 읽은 앱 A와 B이고 B의 상점 칸이다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class ShopLiveTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir Path folder;
    private Run a;
    private Run b;
    private ShopPanel shop;
    private JOptionPane pane;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, e -> { });
        final ShopController shop = new ShopController(data, app);
    }

    /** points 포인트와 쿠션을 가진 두 앱. B는 item을 골랐다. */
    private void start(int points, ItemId item) throws IOException {
        AppData first = Apps.data(NOW);
        first.setPoints(points);
        first.setOwnedItems(Set.of(ItemId.CUSHION));
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
        shop = new ShopPanel(b.data, b.shop);
        shop.select(item);
    }

    /** 확인 창을 띄우고 떠 있는 동안 during을 한 뒤 answer를 고른다. */
    private void ask(int answer, Runnable during) {
        shop.ask = (title, p) -> {
            pane = p;
            during.run();
            return answer;
        };
        shop.action.doClick();
    }

    /** 확인 창의 0.5초가 한 번 지남. */
    private void tick() {
        Arrays.stream(shop.watch.getActionListeners()).forEach(l -> l.actionPerformed(null));
    }

    private static <T extends Component> List<T> parts(Container in, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Component c : in.getComponents()) {
            if (type.isInstance(c)) {
                out.add(type.cast(c));
            } else if (c instanceof Container k) {
                out.addAll(parts(k, type));
            }
        }
        return out;
    }

    /** 확인 창의 글과 켜진 단추. */
    private List<Object> shown() {
        String text = parts(pane, JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && !t.isBlank()).findFirst().orElse(null);
        return List.of(text, parts(pane, JButton.class).stream().filter(JButton::isEnabled).map(JButton::getText).toList());
    }

    /** 남는 포인트가 1초 안에 바뀐다(S261). */
    @Test
    void T_LIVE_30_left() throws IOException {
        start(120, ItemId.YARN_BALL);
        ask(0, () -> {
            assertEquals(List.of("털실 공을 40P에 살까요? 남는 포인트 80P", List.of("취소", "구매하기")), shown());
            a.shop.sell(ItemId.CUSHION);
            tick();
            assertEquals(List.of("털실 공을 40P에 살까요? 남는 포인트 130P", List.of("취소", "구매하기")), shown());
        });
    }
}
