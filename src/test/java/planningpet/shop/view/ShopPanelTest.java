package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Pill;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;

/**
 * 나의 방 상점 칸(분류 탭, 검색 칸, 카드 줄, 왼쪽 메뉴, 미리보기 칸, 포인트 얻는 법, 단추가 하는 일). 번호는 docs/porting/room.md S7e,
 * S7e2, S7f, S7f2, S7g의 2절.
 * 고양이 나비만 있고 포인트와 아이템은 없다.
 */
@ExtendWith(ThemeOn.class)
class ShopPanelTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final AppController app = new AppController(data, store, errors::add);
    private ShopPanel shop;
    /** 물음 창이 받은 제목과 글, 마지막 창 내용. */
    private final List<String> asked = new ArrayList<>();
    private JOptionPane pane;

    @BeforeEach
    void make() {
        shop = new ShopPanel(data, new ShopController(data, app));
    }

    /** 물음 창을 띄우지 않고 단추 번호 answer를 고른 것으로 한다. */
    private void answer(int answer) {
        shop.ask = (title, p) -> {
            asked.add(title + ": " + p.getMessage());
            pane = p;
            return answer;
        };
    }

    /** 구매 확인 창은 hold 안에서 띄우고, 고른 답대로 산다(06 36번 T-SN-9). */
    @Test
    void tSn9HoldsWhileAsking() {
        answer(1);
        shop.hold = dialog -> {
            asked.add("멈춤");
            dialog.run();
            asked.add("다시");
        };
        press(40, ItemId.BONE);
        assertEquals(List.of("멈춤", "아이템 사기: 뼈다귀를 40P에 살까요? 남는 포인트 0P", "다시"), asked);
        assertTrue(data.getOwnedItems().contains(ItemId.BONE));
    }

    /** 확인 창이 떠 있는 동안 다른 앱이 other를 한 뒤 answer를 고른다. 확인 창의 글, 닫힌 뒤의 짧은 글, 빨간 글, 포인트. */
    private List<Object> meanwhile(int points, int answer, Consumer<Shop> other) {
        List<String> order = new ArrayList<>();
        shop.hold = dialog -> {
            dialog.run();
            order.add("닫힘");
        };
        shop.onNote = order::add;
        shop.ask = (title, p) -> {
            other.accept(new Shop(data));
            order.add((String) p.getMessage());
            return answer;
        };
        shop.select(null);
        press(points, ItemId.PLANT);
        return List.of(order, shop.lack.getText(), data.getPoints());
    }

    /** 다른 앱이 먼저 사서 모자라면 닫힌 뒤 까닭이 짧은 글로 보인다(S260). */
    @Test
    void T_SHOP_18_noteWhenSpentByOther() {
        assertEquals(List.of(List.of("화분을 80P에 살까요? 남는 포인트 40P", "닫힘", "다른 창에서 러그를 사서 지금 20P예요"), "60P 모자라요", 20),
                meanwhile(120, 1, s -> s.buy(ItemId.RUG)));
        assertEquals(List.of(false, Set.of(ItemId.RUG)), List.of(shop.action.isEnabled(), data.getOwnedItems()));
    }

    /** 앱 하나, 넉넉함, 취소, 저장 실패는 글이 없다. 이미 산 것이면 그 글을 보인다(설문 55의 정해진 것 6). */
    @Test
    void T_SHOP_19_noNote() {
        String asked = "화분을 80P에 살까요? 남는 포인트 ";
        assertEquals(List.of(List.of(asked + "40P", "닫힘"), " ", 20), meanwhile(120, 0, s -> s.buy(ItemId.RUG)));
        data.setOwnedItems(Set.of());
        store.failing = true;
        assertEquals(List.of(List.of(asked + "40P", "닫힘"), " ", 120), meanwhile(120, 1, s -> { }));
        store.failing = false;
        assertEquals(List.of(List.of(asked + "120P", "닫힘"), " ", 20), meanwhile(200, 1, s -> s.buy(ItemId.RUG)));
        data.setOwnedItems(Set.of());
        assertEquals(List.of(List.of(asked + "0P", "닫힘"), " ", 0), meanwhile(80, 1, s -> { }));
        data.setOwnedItems(Set.of());
        assertEquals(List.of(List.of(asked + "40P", "닫힘", "다른 창에서 이미 산 화분이에요"), " ", 40), meanwhile(120, 1, s -> s.buy(ItemId.PLANT)));
    }

    /** 잠금을 얻지 못하면 buy가 값 없이 돌아온다. 저장 실패만 알리고 짧은 글은 없다. */
    @Test
    void T_SHOP_21_noNoteWhenLocked() {
        shop = new ShopPanel(data, new ShopController(data, new AppController(data, new DataStore() {
            @Override
            public LoadResult load() { return LoadResult.firstRun(); }

            @Override
            public void save(AppData d) { }

            @Override
            public void change(AppData d, Runnable edit) throws IOException { throw new IOException("잠겨 있다"); }
        }, errors::add)));
        assertEquals(List.of(List.of("화분을 80P에 살까요? 남는 포인트 40P", "닫힘"), "60P 모자라요", 20),
                meanwhile(120, 1, s -> s.buy(ItemId.RUG)));
        assertEquals(List.of("아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** points 포인트로 item을 고르고 동작 단추를 누른다. */
    private void press(int points, ItemId item) {
        data.setPoints(points);
        shop.select(item);
        shop.action.doClick();
    }

    /** 미리보기 칸의 이름, 가격, 동작 단추 글. */
    private List<String> preview() {
        return List.of(shop.previewName.getText(), shop.previewPrice.getText(), shop.action.getText());
    }

    /** 카드 줄을 폭 w로 두고 창 없이 배치한다. */
    private void width(int w) {
        shop.cards.setSize(w, 150);
        shop.cards.doLayout();
    }

    /** 카드 줄 카드의 글. */
    private String shown() {
        List<String> out = new ArrayList<>();
        for (Component c : shop.cards.getComponents()) {
            if (c instanceof ShopCard k) {
                out.add(k.getText());
            }
        }
        return String.join(", ", out);
    }

    /** 고른 카드의 글. */
    private String picked() {
        List<String> out = new ArrayList<>();
        for (Component c : shop.cards.getComponents()) {
            if (c instanceof ShopCard k && k.isSelected()) {
                out.add(k.getText());
            }
        }
        return String.join(", ", out);
    }

    @Test
    void E_SHOP_16_frameAndCardsPerRow() {
        assertEquals(new Insets(10, 12, 12, 12), shop.getInsets());
        assertEquals(Theme.GAP, ((BorderLayout) shop.getLayout()).getHgap());
        shop.refresh();
        assertEquals(6, shop.cards.getComponentCount());
        List<Integer> per = new ArrayList<>();
        for (int w : new int[] {340, 700, 100}) {
            width(w);
            per.add(shop.cards.getComponentCount());
        }
        assertEquals(List.of(3, 6, 2), per);
        width(340);
        assertEquals("털실 공 40P, 뼈다귀 40P, 쿠션 50P", shown());
    }

    @Test
    void E_SHOP_17_arrowsPageByRow() {
        width(340);
        assertFalse(shop.prev.isEnabled());
        assertTrue(shop.next.isEnabled());
        for (int i = 0; i < 4; i++) {
            shop.next.doClick();
        }
        assertEquals("우드 침대 400P", shown());
        assertFalse(shop.next.isEnabled());
        assertTrue(shop.prev.isEnabled());
        shop.prev.doClick();
        assertEquals("책상 250P, 소파 300P, 캣타워 350P", shown());
        assertEquals("앞 아이템", shop.prev.getToolTipText());
        assertEquals("다음 아이템", shop.next.getToolTipText());
        assertEquals(new Dimension(30, 30), shop.next.getPreferredSize());
    }

    @Test
    void E_SHOP_20_lastRowKeepsCardWidth() {
        width(340);
        int full = shop.cards.getComponent(0).getWidth();
        for (int i = 0; i < 4; i++) {
            shop.next.doClick();
        }
        shop.cards.doLayout();
        assertEquals(3, shop.cards.getComponentCount());
        assertEquals(3, ((GridLayout) shop.cards.getLayout()).getColumns());
        assertSame(JPanel.class, shop.cards.getComponent(1).getClass());
        assertSame(JPanel.class, shop.cards.getComponent(2).getClass());
        assertEquals(List.of(false, false), List.of(shop.cards.getComponent(1).isOpaque(), shop.cards.getComponent(2).isOpaque()));
        assertEquals(106, full);
        assertEquals(full, shop.cards.getComponent(0).getWidth());
    }

    @Test
    void E_SHOP_21_pressSelectsAndPressAgainClears() {
        width(340);
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        assertEquals("쿠션 50P", picked());
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        assertEquals("", picked());
        ((ShopCard) shop.cards.getComponent(2)).doClick();
        data.setPoints(120);
        new ShopController(data, new AppController(data, new MemoryStore(), e -> { })).buy(ItemId.CUSHION);
        assertEquals("털실 공 40P, 뼈다귀 40P, 쿠션 보유 중 ✓", shown());
        assertEquals("쿠션 보유 중 ✓", picked());
    }

    /** 분류 탭 다섯의 알맞은 폭. */
    private String tabWidths() {
        List<Integer> out = new ArrayList<>();
        for (Pill p : shop.tabs) {
            out.add(p.getPreferredSize().width);
        }
        return out.toString();
    }

    @Test
    void E_SHOP_12_tabs() {
        List<String> text = new ArrayList<>();
        List<Boolean> on = new ArrayList<>();
        for (Pill p : shop.tabs) {
            text.add(p.getText());
            on.add(p.isSelected());
        }
        assertEquals(List.of("전체", "가구", "장식", "장난감", "기타"), text);
        assertEquals(List.of(true, false, false, false, false), on);
        assertEquals(List.of(Icons.Kind.GRID, Icons.Kind.SOFA, Icons.Kind.PLANT, Icons.Kind.BALL, Icons.Kind.DOTS),
                ShopPanel.TAB_ICONS);
        // 아이콘(12 + 4)과 글자 사이(8)만큼 아이콘 없는 같은 글의 탭보다 넓다.
        assertEquals(new Pill("전체", null, 12).getPreferredSize().width + 24, shop.tabs[0].getPreferredSize().width);
    }

    @Test
    void E_SHOP_13_narrowDropsEveryIcon() {
        JPanel row = (JPanel) shop.tabs[0].getParent();
        String withIcons = tabWidths();
        int need = 0;
        for (Pill p : shop.tabs) {
            need += p.getPreferredSize().width + 5;
        }
        List<Integer> plain = new ArrayList<>();
        for (String t : ShopPanel.TABS) {
            plain.add(new Pill(t, null, 12).getPreferredSize().width);
        }
        Snap.layOut(row, need, 30);
        assertEquals(withIcons, tabWidths());
        Snap.layOut(row, need - 1, 30);
        assertEquals(plain.toString(), tabWidths());
        Snap.layOut(row, need, 30);
        assertEquals(withIcons, tabWidths());
    }

    /** 분류 탭 다섯이 글 전체로 사이 gap을 두고 한 줄에 들고 줄 밖으로 나가지 않는다. */
    private void assertTabsInRow(int gap) {
        int right = 0;
        for (Pill p : shop.tabs) {
            assertEquals(List.of(right + gap, 0, p.getPreferredSize().width), List.of(p.getX(), p.getY(), p.getWidth()));
            assertTrue(p.getFontMetrics(p.getFont()).stringWidth(p.getText()) + 12 <= p.getWidth(), p.getText());
            right = p.getX() + p.getWidth();
        }
        assertTrue(right <= shop.tabs[0].getParent().getWidth(), right + " / " + shop.tabs[0].getParent().getWidth());
    }

    /** D-155: 글만 남겨도 다섯이 들지 않으면 양옆 여백을 줄이고 사이를 3으로 해 한 줄에 둔다. 744, 760은 창 안 984, 1000의 상점 칸 폭이다. */
    @Test
    void E_SHOP_26_smallestKeepsFiveTabs() {
        for (int[] w : new int[][] {{744, 38}, {760, 42}}) {
            Snap.layOut(shop, w[0], 236);
            assertTabsInRow(3);
            assertEquals(w[1], shop.tabs[0].getWidth());
        }
        JPanel row = (JPanel) shop.tabs[0].getParent();
        int plain = 0;
        for (String t : ShopPanel.TABS) {
            plain += new Pill(t, null, 12).getPreferredSize().width + 5;
        }
        Snap.layOut(row, plain, 30);
        assertTabsInRow(5);
        assertEquals(new Pill("전체", null, 12).getPreferredSize().width, shop.tabs[0].getWidth());
        Snap.layOut(row, plain - 1, 30);
        assertTabsInRow(3);
        Snap.layOut(row, plain + 200, 30);
        assertTabsInRow(5);
        assertEquals(new Pill("전체", null, 12).getPreferredSize().width + 24, shop.tabs[0].getWidth());
    }

    @Test
    void E_SHOP_14_categoryStartsFromFirst() {
        width(340);
        shop.next.doClick();
        assertEquals("화분 80P, 러그 100P, 액자 120P", shown());
        shop.tabs[1].doClick();
        assertEquals("책장 200P, 책상 250P, 소파 300P", shown());
        assertFalse(shop.prev.isEnabled());
        assertTrue(shop.tabs[1].isSelected());
        assertFalse(shop.tabs[0].isSelected());
    }

    @Test
    void T_SHOP_9_toysAndSearch() {
        shop.tabs[3].doClick();
        assertEquals("털실 공 40P, 뼈다귀 40P", shown());
        shop.tabs[0].doClick();
        shop.search.setText("걸이");
        assertEquals("걸이 화분 130P", shown());
    }

    @Test
    void E_SHOP_15_searchTrimsAndStartsFromFirst() {
        width(1490);
        shop.search.setText("  걸이 ");
        assertEquals("걸이 화분 130P", shown());
        shop.search.setText("   ");
        assertEquals(13, shop.cards.getComponentCount());
        width(340);
        shop.next.doClick();
        shop.search.setText("화분");
        assertEquals("화분 80P, 걸이 화분 130P", shown());
        assertFalse(shop.prev.isEnabled());
    }

    @Test
    void E_SHOP_15_searchBox() {
        JPanel box = (JPanel) shop.search.getParent();
        List<Dimension> sizes = new ArrayList<>();
        for (int w : new int[] {800, 1000, 2000}) {
            shop.setSize(w, 236);
            sizes.add(box.getPreferredSize());
        }
        assertEquals(List.of(new Dimension(110, 34), new Dimension(125, 34), new Dimension(170, 34)), sizes);
        Snap.layOut(box, 125, 34);
        assertEquals(new Rectangle(9, 9, 16, 16), box.getComponent(0).getBounds());
        assertEquals(new Rectangle(0, 0, 125, 34), shop.search.getBounds());
        assertEquals(new Insets(7, 31, 7, 11), shop.search.getInsets());
        assertEquals(13, shop.search.getFont().getSize());
    }

    /** 칸 안 글 자리에서 바탕과 다른 픽셀의 수. */
    private int inked() {
        BufferedImage im = Snap.paint(shop.search, 150, 34);
        int n = 0;
        for (int y = 8; y < 27; y++) {
            for (int x = 31; x < 139; x++) {
                n += im.getRGB(x, y) != im.getRGB(140, 17) ? 1 : 0;
            }
        }
        return n;
    }

    @Test
    void E_SHOP_15_hintOnlyWhenEmpty() {
        assertTrue(inked() > 0);
        shop.search.setText("  ");
        assertEquals(0, inked());
    }

    @Test
    void E_SHOP_19_noMatch() {
        shop.search.setText("없는");
        assertEquals(1, shop.cards.getComponentCount());
        JLabel empty = (JLabel) shop.cards.getComponent(0);
        assertEquals("맞는 아이템이 없어요.", empty.getText());
        assertEquals(SwingConstants.CENTER, empty.getHorizontalAlignment());
        assertEquals(13, empty.getFont().getSize());
        assertEquals(Theme.INK_SUB, empty.getForeground());
        assertFalse(shop.prev.isEnabled());
        assertFalse(shop.next.isEnabled());
    }

    /** 아이콘을 그린 픽셀. 같은 종류, 크기, 색인지 견줄 때 쓴다. */
    private static int[] drawn(Icon icon) {
        BufferedImage im = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        icon.paintIcon(null, im.getGraphics(), 0, 0);
        return Snap.pixels(im);
    }

    private static void assertIcon(Icons.Kind kind, int size, Color color, Icon icon) {
        assertArrayEquals(drawn(Icons.icon(kind, size, color)), drawn(icon), kind.name());
    }

    @Test
    void E_SHOP_22_menuTabs() {
        assertEquals(List.of("꾸미기 상점", "보유한 아이템"), List.of(shop.shopMode.getText(), shop.ownedMode.getText()));
        for (JToggleButton b : List.of(shop.shopMode, shop.ownedMode)) {
            assertEquals(List.of(Theme.bold(13), SwingConstants.LEFT, 8, new Insets(9, 14, 11, 12)),
                    List.of(b.getFont(), b.getHorizontalAlignment(), b.getIconTextGap(), b.getInsets()));
        }
        assertTrue(shop.shopMode.isSelected());
        assertIcon(Icons.Kind.CART, 20, Theme.ON_PRIMARY, shop.shopMode.getIcon());
        assertIcon(Icons.Kind.BOX, 20, Theme.ICON, shop.ownedMode.getIcon());
        shop.ownedMode.doClick();
        shop.ownedMode.doClick();
        assertTrue(shop.ownedMode.isSelected());
        assertFalse(shop.shopMode.isSelected());
        assertIcon(Icons.Kind.CART, 20, Theme.ICON, shop.shopMode.getIcon());
        assertIcon(Icons.Kind.BOX, 20, Theme.ON_PRIMARY, shop.ownedMode.getIcon());
    }

    @Test
    void T_SHOP_10_ownedOnly() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        shop.ownedMode.doClick();
        assertEquals("쿠션 보유 중", shown());
        shop.shopMode.doClick();
        assertEquals(6, shop.cards.getComponentCount());
    }

    @Test
    void E_SHOP_23_nothingOwnedAndMenuStartsFromFirst() {
        shop.ownedMode.doClick();
        JLabel empty = (JLabel) shop.cards.getComponent(0);
        assertEquals("아직 가진 아이템이 없어요. 상점에서 사면 바로 방에 놓여요.", empty.getText());
        assertEquals(List.of(13, Theme.INK_SUB), List.of(empty.getFont().getSize(), empty.getForeground()));
        data.setOwnedItems(Set.of(ItemId.values()));
        shop.search.setText("없는");
        assertEquals("맞는 아이템이 없어요.", ((JLabel) shop.cards.getComponent(0)).getText());
        shop.search.setText("");
        width(340);
        shop.next.doClick();
        shop.shopMode.doClick();
        assertEquals("털실 공 보유 중, 뼈다귀 보유 중, 쿠션 보유 중", shown());
        shop.next.doClick();
        shop.ownedMode.doClick();
        assertFalse(shop.prev.isEnabled());
    }

    @Test
    void E_SHOP_18_shrunkListShowsLastRow() {
        data.setOwnedItems(Set.of(ItemId.values()));
        data.setPlacedItems(Set.of(ItemId.values()));
        shop.ownedMode.doClick();
        width(340);
        for (int i = 0; i < 4; i++) {
            shop.next.doClick();
        }
        assertEquals("우드 침대 보유 중 ✓", shown());
        ShopController sells = new ShopController(data, new AppController(data, new MemoryStore(), e -> { }));
        sells.sell(ItemId.WOOD_BED);
        assertEquals("책상 보유 중 ✓, 소파 보유 중 ✓, 캣타워 보유 중 ✓", shown());
        assertFalse(shop.next.isEnabled());
        data.setOwnedItems(Set.of(ItemId.BONE));
        sells.sell(ItemId.BONE);
        assertEquals("아직 가진 아이템이 없어요. 상점에서 사면 바로 방에 놓여요.", ((JLabel) shop.cards.getComponent(0)).getText());
        assertFalse(shop.prev.isEnabled());
    }

    @Test
    void E_SHOP_24_bagUnderMenu() {
        JPanel left = (JPanel) ((BorderLayout) shop.getLayout()).getLayoutComponent(BorderLayout.WEST);
        assertEquals(146, left.getPreferredSize().width);
        assertEquals(new Dimension(130, 40), shop.bag.getPreferredSize());
        Snap.layOut(left, 146, 300);
        Component col = left.getComponent(0);
        assertEquals(List.of(shop.shopMode, shop.ownedMode, shop.previewToggle), List.of(((JPanel) col).getComponents()));
        assertEquals(new Rectangle(0, col.getHeight() + 8, 146, 300 - col.getHeight() - 8), shop.bag.getBounds());
        // 152x97 그림을 146 폭에 맞추면 높이 93이고 아래에 붙는다.
        BufferedImage im = Snap.paint(shop.bag, 146, 200);
        assertEquals(0, im.getRGB(73, 100) >>> 24);
        assertTrue(Images.SHOP_BAG != null && (im.getRGB(73, 190) >>> 24) > 0);
    }

    @Test
    void E_PREV_1_switchAndCloseHide() {
        assertEquals(List.of(206, new Insets(8, 10, 10, 10)),
                List.of(shop.previewCard.getPreferredSize().width, shop.previewCard.getInsets()));
        assertEquals(List.of("미리보기 닫기", new Dimension(24, 24)), List.of(shop.close.getToolTipText(), shop.close.getPreferredSize()));
        JPanel head = (JPanel) ((BorderLayout) shop.previewCard.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        JLabel title = (JLabel) ((BorderLayout) head.getLayout()).getLayoutComponent(BorderLayout.WEST);
        assertEquals(List.of("미리보기", Theme.bold(14), 6), List.of(title.getText(), title.getFont(), title.getIconTextGap()));
        assertIcon(Icons.Kind.ROOM, 16, Theme.ICON, title.getIcon());
        assertSame(shop.close, ((BorderLayout) head.getLayout()).getLayoutComponent(BorderLayout.EAST));
        assertTrue(shop.previewToggle.isSelected());
        assertTrue(shop.previewCard.isVisible());
        shop.previewToggle.doClick();
        assertFalse(shop.previewCard.isVisible());
        shop.previewToggle.doClick();
        shop.close.doClick();
        assertFalse(shop.previewToggle.isSelected());
        assertFalse(shop.previewCard.isVisible());
        shop.select(ItemId.CUSHION);
        assertTrue(shop.previewToggle.isSelected());
        assertTrue(shop.previewCard.isVisible());
        shop.close.doClick();
        shop.select(ItemId.CUSHION);
        assertFalse(shop.previewCard.isVisible());
    }

    @Test
    void E_PREV_2_nothingSelected() {
        assertEquals(List.of("아이템을 골라 보세요", Theme.INK_SUB, Theme.bold(14)),
                List.of(shop.previewName.getText(), shop.previewName.getForeground(), shop.previewName.getFont()));
        assertEquals("", shop.previewPrice.getText());
        assertEquals(null, shop.previewPrice.getIcon());
        assertEquals(List.of("취소", "구매하기", false, false),
                List.of(shop.cancel.getText(), shop.action.getText(), shop.cancel.isEnabled(), shop.action.isEnabled()));
        assertEquals(List.of(" ", false), List.of(shop.lack.getText(), shop.sell.isVisible()));
    }

    @Test
    void E_PREV_3_notBought() {
        data.setPoints(120);
        shop.select(ItemId.FRAME);
        assertEquals(List.of("액자", Theme.INK, "120P", Theme.heavy(14), 4), List.of(shop.previewName.getText(),
                shop.previewName.getForeground(), shop.previewPrice.getText(), shop.previewPrice.getFont(),
                shop.previewPrice.getIconTextGap()));
        assertIcon(Icons.Kind.COIN, 16, Theme.COIN, shop.previewPrice.getIcon());
        assertEquals(List.of("구매하기", true, true, Theme.bold(13), 5),
                List.of(shop.action.getText(), shop.action.isEnabled(), shop.cancel.isEnabled(), shop.action.getFont(),
                        shop.action.getIconTextGap()));
        assertEquals(Boolean.TRUE, shop.action.getClientProperty(RoundButtonUI.PRIMARY));
        assertIcon(Icons.Kind.CART, 16, Theme.ON_PRIMARY, shop.action.getIcon());
        assertEquals(List.of(" ", false), List.of(shop.lack.getText(), shop.sell.isVisible()));
    }

    @Test
    void T_SHOP_2_lackBy10() {
        data.setPoints(40);
        shop.select(ItemId.CUSHION);
        assertEquals("10P 모자라요", shop.lack.getText());
        assertFalse(shop.action.isEnabled());
        assertTrue(shop.cancel.isEnabled());
    }

    @Test
    void T_SHOP_3_lackBy70() {
        data.setPoints(-20);
        shop.select(ItemId.CUSHION);
        assertEquals("70P 모자라요", shop.lack.getText());
        assertFalse(shop.action.isEnabled());
    }

    @Test
    void E_PREV_4_lackLooks() {
        data.setPoints(49);
        shop.select(ItemId.CUSHION);
        assertEquals(List.of("1P 모자라요", Theme.bold(12), Theme.SUNDAY, SwingConstants.CENTER, true), List.of(shop.lack.getText(),
                shop.lack.getFont(), shop.lack.getForeground(), shop.lack.getHorizontalAlignment(), shop.lack.isVisible()));
        data.setPoints(50);
        shop.refresh();
        assertEquals(" ", shop.lack.getText());
        assertTrue(shop.action.isEnabled());
    }

    @Test
    void E_PREV_5_owned() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        shop.select(ItemId.CUSHION);
        assertEquals(List.of("보유 중", "방에 놓기", true, " "),
                List.of(shop.previewPrice.getText(), shop.action.getText(), shop.action.isEnabled(), shop.lack.getText()));
        assertEquals(null, shop.previewPrice.getIcon());
        assertIcon(Icons.Kind.ROOM, 16, Theme.ON_PRIMARY, shop.action.getIcon());
        data.setPlacedItems(Set.of(ItemId.CUSHION));
        shop.refresh();
        assertEquals("방에서 치우기", shop.action.getText());
    }

    @Test
    void E_PREV_6_sellOnlyInOwnedTab() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        shop.select(ItemId.CUSHION);
        assertEquals(List.of(false, "되팔기", true), List.of(shop.sell.isVisible(), shop.sell.getText(), shop.lack.isVisible()));
        shop.ownedMode.doClick();
        assertEquals(List.of(true, "되팔기 +50P", false), List.of(shop.sell.isVisible(), shop.sell.getText(), shop.lack.isVisible()));
        assertEquals(List.of(Theme.bold(12), new Insets(5, 8, 7, 8)), List.of(shop.sell.getFont(), shop.sell.getInsets()));
        shop.select(ItemId.SOFA);
        assertEquals(List.of(false, "되팔기", true), List.of(shop.sell.isVisible(), shop.sell.getText(), shop.lack.isVisible()));
    }

    @Test
    void E_PREV_7_previewRoomHoldsSelected() {
        assertSame(shop.previewRoom, ((BorderLayout) shop.previewCard.getLayout()).getLayoutComponent(BorderLayout.CENTER));
        shop.select(ItemId.SOFA);
        assertSame(ItemId.SOFA, shop.previewRoom.getPreviewItem());
        assertTrue(data.getPlacedItems().isEmpty());
        shop.select(ItemId.SOFA);
        assertEquals(null, shop.previewRoom.getPreviewItem());
    }

    @Test
    void E_PREV_8_selectionKeptOffRow() {
        shop.select(ItemId.SOFA);
        shop.tabs[3].doClick();
        shop.search.setText("공");
        shop.ownedMode.doClick();
        assertEquals("아직 가진 아이템이 없어요. 상점에서 사면 바로 방에 놓여요.", ((JLabel) shop.cards.getComponent(0)).getText());
        assertEquals(List.of("소파", "300P", "구매하기", true),
                List.of(shop.previewName.getText(), shop.previewPrice.getText(), shop.action.getText(), shop.cancel.isEnabled()));
        assertSame(ItemId.SOFA, shop.previewRoom.getPreviewItem());
    }

    /** 포인트 얻는 법 줄. */
    private JLabel guide() {
        JPanel center = (JPanel) ((BorderLayout) shop.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        return (JLabel) ((BorderLayout) center.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
    }

    @Test
    void E_SHOP_25_pointGuideOneOrTwoLines() {
        JLabel guide = guide();
        String text = "포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지), 출석 +20P. 끝내면 경험치도 10 올라요";
        assertEquals(List.of(text, text, Theme.regular(11), Theme.INK_SUB, 5), List.of(guide.getText(), guide.getToolTipText(),
                guide.getFont(), guide.getForeground(), guide.getIconTextGap()));
        assertIcon(Icons.Kind.INFO, 14, Theme.ICON, guide.getIcon());
        int need = guide.getFontMetrics(guide.getFont()).stringWidth(text) + 19;
        guide.setBounds(0, 0, need, 30);
        assertEquals(text, guide.getText());
        guide.setBounds(0, 0, need - 1, 30);
        assertEquals("<html>포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지), 출석 +20P.<br>끝내면 경험치도 10 올라요</html>",
                guide.getText());
        guide.setBounds(0, 0, need, 30);
        assertEquals(text, guide.getText());
    }

    /** D-155: 첫 문장이 한 줄에 안 들어가면 "(하루 20번까지)," 뒤에서 나눈다. 두 줄이 다 보인다. 744, 760은 창 안 984, 1000의 상점 칸 폭이다. */
    @Test
    void E_SHOP_27_smallestShowsWholeGuide() {
        JLabel guide = guide();
        java.awt.FontMetrics fm = guide.getFontMetrics(guide.getFont());
        String late = "<html>포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지), 출석 +20P.<br>끝내면 경험치도 10 올라요</html>";
        String early = "<html>포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지),<br>출석 +20P. 끝내면 경험치도 10 올라요</html>";
        int sentence = fm.stringWidth("포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지), 출석 +20P.") + 19;
        guide.setBounds(0, 0, sentence, 30);
        assertEquals(late, guide.getText());
        guide.setBounds(0, 0, sentence - 1, 30);
        assertEquals(early, guide.getText());
        for (int w : new int[] {1200, 744, 760, 880, 1200, 744}) {
            Snap.layOut(shop, w, 236);
            assertEquals(w == 1200 ? guide.getToolTipText() : w == 880 ? late : early, guide.getText());
            int lines = 0;
            for (String line : guide.getText().replaceAll("</?html>", "").split("<br>")) {
                assertTrue(fm.stringWidth(line) + 19 <= guide.getWidth(), line);
                lines++;
            }
            assertTrue(guide.getHeight() >= lines * fm.getHeight(), w + ": " + guide.getHeight());
            assertEquals(236 - 12, guide.getY() + guide.getHeight() + guide.getParent().getY());
        }
    }

    /** D-155: 동작 단추는 "방에서 치우기"가 줄지 않는 폭이고 취소가 남는 폭이다. 단추 글이 바뀌어도 같은 폭이다. */
    @Test
    void E_PREV_9_actionShowsWholeText() {
        data.setOwnedItems(Set.of(ItemId.CUSHION, ItemId.PLANT));
        data.setPlacedItems(Set.of(ItemId.CUSHION));
        List<String> texts = new ArrayList<>();
        for (ItemId item : List.of(ItemId.CUSHION, ItemId.PLANT, ItemId.SOFA)) {
            shop.select(item);
            Snap.layOut(shop.previewCard, 206, 214);
            texts.add(shop.action.getText());
            assertEquals(List.of(186, 72, 106), List.of(shop.action.getParent().getWidth(), shop.cancel.getWidth(), shop.action.getWidth()));
            assertEquals(List.of(0, 80), List.of(shop.cancel.getX(), shop.action.getX()));
            for (JButton b : List.of(shop.cancel, shop.action)) {
                Rectangle in = SwingUtilities.calculateInnerArea(b, null);
                String shown = SwingUtilities.layoutCompoundLabel(b, b.getFontMetrics(b.getFont()), b.getText(), b.getIcon(),
                        b.getVerticalAlignment(), b.getHorizontalAlignment(), b.getVerticalTextPosition(),
                        b.getHorizontalTextPosition(), in, new Rectangle(), new Rectangle(), b.getIconTextGap());
                assertEquals(b.getText(), shown);
            }
        }
        assertEquals(List.of("방에서 치우기", "방에 놓기", "구매하기"), texts);
    }

    @Test
    void T_SHOP_6_actionPlacesAndRemoves() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        data.setPlacedItems(Set.of(ItemId.CUSHION));
        answer(1);
        press(0, ItemId.CUSHION);
        assertEquals(List.of(Set.of(), "방에 놓기"), List.of(data.getPlacedItems(), shop.action.getText()));
        shop.action.doClick();
        assertEquals(List.of(Set.of(ItemId.CUSHION), "방에서 치우기"), List.of(data.getPlacedItems(), shop.action.getText()));
        assertEquals(List.of(2, List.of()), List.of(store.saves, asked));
    }

    @Test
    void E_BUY_6_toggleSaveFails() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        data.setPlacedItems(Set.of(ItemId.CUSHION));
        store.failing = true;
        press(0, ItemId.CUSHION);
        assertEquals(Set.of(ItemId.CUSHION), data.getPlacedItems());
        assertEquals(List.of("아이템 놓기와 치우기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(List.of("쿠션", "보유 중", "방에서 치우기"), preview());
    }

    @Test
    void E_BUY_1_question() {
        assertEquals("액자를 120P에 살까요? 남는 포인트 0P", ShopPanel.buyPane(shop.item(ItemId.FRAME), 120).getMessage());
        assertEquals("쿠션을 50P에 살까요? 남는 포인트 70P", ShopPanel.buyPane(shop.item(ItemId.CUSHION), 120).getMessage());
        assertEquals("털실 공을 40P에 살까요? 남는 포인트 0P", ShopPanel.buyPane(shop.item(ItemId.YARN_BALL), 40).getMessage());
        assertEquals("뼈다귀를 40P에 살까요? 남는 포인트 60P", ShopPanel.buyPane(shop.item(ItemId.BONE), 100).getMessage());
    }

    @Test
    void E_BUY_2_paneLooks() {
        JOptionPane p = ShopPanel.buyPane(shop.item(ItemId.FRAME), 120);
        assertArrayEquals(new Object[] {"취소", "구매하기"}, p.getOptions());
        assertEquals(List.of("구매하기", JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION),
                List.of(p.getInitialValue(), p.getMessageType(), p.getOptionType()));
        assertEquals("아이템 사기", ShopPanel.BUY);
    }

    @Test
    void E_BUY_3_onlyBuyButtonBuys() {
        answer(0);
        press(120, ItemId.FRAME);
        answer(-1);
        shop.action.doClick();
        assertEquals(List.of(120, Set.of()), List.of(data.getPoints(), data.getOwnedItems()));
        assertEquals(List.of("아이템 사기: 액자를 120P에 살까요? 남는 포인트 0P", "아이템 사기: 액자를 120P에 살까요? 남는 포인트 0P"), asked);
        answer(1);
        shop.action.doClick();
        assertEquals(List.of(0, Set.of(ItemId.FRAME)), List.of(data.getPoints(), data.getOwnedItems()));
        assertArrayEquals(new Object[] {"취소", "구매하기"}, pane.getOptions());
    }

    @Test
    void E_BUY_4_cancelBuysNothing() {
        int[] heard = {0};
        data.onChange(() -> heard[0]++);
        answer(0);
        press(120, ItemId.CUSHION);
        assertEquals(List.of(0, 0, 120, Set.of()), List.of(store.saves, heard[0], data.getPoints(), data.getOwnedItems()));
        assertEquals(List.of("쿠션", "50P", "구매하기"), preview());
    }

    @Test
    void T_SHOP_1_buyThroughQuestion() {
        answer(1);
        press(120, ItemId.CUSHION);
        assertEquals(List.of(70, Set.of(ItemId.CUSHION), Set.of(ItemId.CUSHION), 1),
                List.of(data.getPoints(), data.getOwnedItems(), data.getPlacedItems(), store.saves));
        assertEquals("쿠션 고마워!", app.getBubble().getRoomLine());
    }

    @Test
    void E_BUY_5_keptSelectedAfterBuying() {
        answer(1);
        press(120, ItemId.CUSHION);
        assertEquals(List.of("쿠션", "보유 중", "방에서 치우기"), preview());
        assertEquals("쿠션 보유 중 ✓", picked());
        assertSame(ItemId.CUSHION, shop.previewRoom.getPreviewItem());
    }

    @Test
    void T_SAVE_2_buySaveFails() {
        store.failing = true;
        answer(1);
        press(120, ItemId.CUSHION);
        assertEquals(List.of("아이템 사기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals(List.of(120, Set.of(), Set.of()), List.of(data.getPoints(), data.getOwnedItems(), data.getPlacedItems()));
        assertEquals(null, app.getBubble().getRoomLine());
        assertEquals(List.of("쿠션", "50P", "구매하기"), preview());
        assertEquals("쿠션 50P", picked());
    }

    @Test
    void E_BUY_7_sellSaveFails() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        shop.ownedMode.doClick();
        shop.select(ItemId.CUSHION);
        store.failing = true;
        shop.sell.doClick();
        assertEquals(List.of("아이템을 골라 보세요", Set.of(ItemId.CUSHION)), List.of(shop.previewName.getText(), data.getOwnedItems()));
    }

    @Test
    void E_BUY_8_cancelButtonClears() {
        shop.select(ItemId.CUSHION);
        shop.cancel.doClick();
        assertEquals(List.of("아이템을 골라 보세요", "", "구매하기"), preview());
        assertEquals(List.of("", false), List.of(picked(), shop.cancel.isEnabled()));
        assertEquals(null, shop.previewRoom.getPreviewItem());
    }

    @Test
    void T_SHOP_11_sellButton() {
        data.setOwnedItems(Set.of(ItemId.CUSHION));
        data.setPlacedItems(Set.of(ItemId.CUSHION));
        shop.ownedMode.doClick();
        data.setPoints(100);
        shop.select(ItemId.CUSHION);
        shop.sell.doClick();
        assertEquals(List.of(150, Set.of(), Set.of(), 1),
                List.of(data.getPoints(), data.getOwnedItems(), data.getPlacedItems(), store.saves));
        assertEquals(List.of("아이템을 골라 보세요", false), List.of(shop.previewName.getText(), shop.sell.isVisible()));
        assertEquals("아직 가진 아이템이 없어요. 상점에서 사면 바로 방에 놓여요.", ((JLabel) shop.cards.getComponent(0)).getText());
    }
}
