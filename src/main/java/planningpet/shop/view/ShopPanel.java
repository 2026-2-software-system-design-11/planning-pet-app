package planningpet.shop.view;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import planningpet.app.model.AppData;
import planningpet.common.view.Card;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;
import planningpet.shop.model.Item;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;

/**
 * 나의 방 아래 칸의 상점(D-53, 05 나의 방 "상점 칸"). 가운데는 카드 줄과 양옆 화살표다. 분류 탭과 검색 칸은 #599(S7e2), 왼쪽 메뉴와
 * 오른쪽 미리보기 칸은 #586(S7f)이 더한다(docs/porting/room.md S7e).
 */
public final class ShopPanel extends Card {
    private final AppData data;
    private final Shop shop;
    /** 카드 줄. 폭이 바뀌어 한 줄에 들어가는 카드 수가 달라지면 다시 채운다. */
    final JPanel cards = new JPanel(new GridLayout(1, 0, 10, 0)) {
        @Override
        public void doLayout() {
            if (getWidth() > 0 && perPage() != shownPer) {
                shownPer = perPage();
                refill();
            }
            super.doLayout();
        }
    };
    private int shownPer;
    final CircleButton prev = new CircleButton(Icons.Kind.LEFT, 30, "앞 아이템", true);
    final CircleButton next = new CircleButton(Icons.Kind.RIGHT, 30, "다음 아이템", true);
    /** 고른 아이템. 없으면 null이다. */
    private ItemId selected;
    /** 카드 줄 맨 앞 아이템의 차례. */
    private int first;

    public ShopPanel(AppData data) {
        super(new BorderLayout(Theme.GAP, 0), Theme.CARD_RADIUS);
        this.data = data;
        this.shop = new Shop(data);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        add(center(), BorderLayout.CENTER);
        data.onChange(this::refresh);
    }

    /** 가운데: 카드 줄과 양옆 화살표. 화살표는 한 줄만큼 넘긴다(05 나의 방 10번). */
    private JComponent center() {
        prev.addActionListener(e -> {
            first = Math.max(0, first - perPage());
            refresh();
        });
        next.addActionListener(e -> {
            first += perPage();
            refresh();
        });
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(prev, BorderLayout.WEST);
        row.add(cards, BorderLayout.CENTER);
        row.add(next, BorderLayout.EAST);
        JPanel c = new JPanel(new BorderLayout(0, 6));
        c.add(row, BorderLayout.CENTER);
        return c;
    }

    /** 카드 줄에 들어가는 카드 수. 적어도 둘이고, 아직 배치 전이면 여섯이다. */
    int perPage() {
        int w = cards.getWidth() > 0 ? cards.getWidth() : 6 * (ShopCard.W + 10);
        return Math.max(2, (w + 10) / (ShopCard.W + 10));
    }

    /** 고른다. 이미 고른 카드를 다시 누르면 고르기를 푼다(05 나의 방 10번). */
    void select(ItemId item) {
        selected = item == null || item == selected ? null : item;
        refresh();
    }

    /** 지금 데이터로 다시 채운다. 데이터가 바뀔 때도 부른다. */
    public void refresh() {
        refill();
    }

    /** 카드 줄을 지금 쪽으로 다시 채운다. */
    private void refill() {
        List<Item> list = shop.find("전체", "", false);
        int per = perPage();
        cards.removeAll();
        cards.setLayout(new GridLayout(1, per, 10, 0));
        for (Item item : list.subList(first, Math.min(list.size(), first + per))) {
            ShopCard card = new ShopCard(item, data.getOwnedItems().contains(item.id()),
                    data.getPlacedItems().contains(item.id()));
            card.setSelected(item.id() == selected);
            card.addActionListener(e -> select(item.id()));
            cards.add(card);
        }
        // 마지막 쪽의 남는 자리를 빈 칸으로 채워 카드 폭을 다른 쪽과 같게 둔다.
        for (int i = cards.getComponentCount(); i < per && !list.isEmpty(); i++) {
            cards.add(new JPanel());
        }
        prev.setEnabled(first > 0);
        next.setEnabled(first + per < list.size());
        cards.revalidate();
        cards.repaint();
    }
}
