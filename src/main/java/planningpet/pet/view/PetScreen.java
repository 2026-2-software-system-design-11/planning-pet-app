package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.common.view.Bar;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.StatCard;
import planningpet.common.view.Theme;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;
import planningpet.shop.view.ShopPanel;

/**
 * 나의 방(05 나의 방, UC-14, D-47, D-48, D-52, D-53). 배치는 2026-11-23 나의 방 예시를 따른다(디자인 시스템 10절). 가운데 줄은 방(왼쪽,
 * 위에 펫 칩과 "+")과 펫 패널(오른쪽), 아래 줄은 상점 칸이다. 방 화살표는 없다(D-80). 화면 머리 오른쪽에는 보유 포인트, 방 꾸미기 만족도,
 * 배치 아이템 카드를 둔다. 펫 패널 안은 S7j다(docs/porting/room.md S7i). 데이터 변경 알림에 refresh를 거는 일은 화면을 넣는 쪽(Main)이 한다.
 */
public final class PetScreen extends JPanel {
    /** 펫 패널 폭의 기준. 가운데 줄 폭의 4분의 1을 SIDE_W - 30부터 SIDE_W + 60 사이로 쓴다. */
    static final int SIDE_W = 300;
    private final AppData data;
    private final Shop rules;
    final RoomView room;
    final ShopPanel shop;
    /** 방 카드(여백 5, 5, 7, 5)와 펫 패널 카드(여백 12, 12, 14, 12). 펫 패널 안은 S7j가 채운다. */
    final Card roomCard;
    final Card side = new Card(new BorderLayout(0, 10), Theme.CARD_RADIUS);
    final JPanel middle;
    /** 화면 머리 오른쪽 카드의 값(D-47, D-52). */
    final StatCard.Value pointStat = new StatCard.Value();
    final StatCard.Value joyStat = new StatCard.Value();
    final StatCard.Value placedStat = new StatCard.Value();
    final Bar joyBar = new Bar(70, 10);

    public PetScreen(AppData data, AppController app) {
        super(new BorderLayout(0, Theme.GAP));
        this.data = data;
        this.rules = new Shop(data);
        room = new RoomView(data, app.getBubble());
        roomCard = new Card(new BorderLayout(), Theme.CARD_RADIUS);
        roomCard.setBorder(BorderFactory.createEmptyBorder(5, 5, 7, 5));
        roomCard.add(room);
        side.setBorder(BorderFactory.createEmptyBorder(12, 12, 14, 12));
        middle = new JPanel(null) {
            @Override
            public void doLayout() {
                int sideW = Math.max(SIDE_W - 30, Math.min(SIDE_W + 60, getWidth() / 4));
                int roomW = getWidth() - sideW - Theme.GAP;
                roomCard.setBounds(0, 0, roomW, getHeight());
                side.setBounds(roomW + Theme.GAP, 0, sideW, getHeight());
                roomCard.doLayout();
            }
        };
        middle.add(roomCard);
        middle.add(side);
        add(middle, BorderLayout.CENTER);
        shop = new ShopPanel(data);
        shop.setPreferredSize(new Dimension(0, 236));
        add(shop, BorderLayout.SOUTH);
        refresh();
    }

    /** 화면 머리 오른쪽의 수치 카드 셋(D-47, D-52): 보유 포인트, 만족도와 막대(아이콘 없음), 배치 아이템. */
    public JComponent headRight() {
        Card points = StatCard.of(Icons.Kind.COIN, pointStat, null);
        JPanel joy = new JPanel(new BorderLayout(10, 0));
        joy.add(joyStat, BorderLayout.WEST);
        JPanel barWrap = new JPanel(new GridBagLayout());
        barWrap.add(joyBar);
        joy.add(barWrap, BorderLayout.CENTER);
        Card joyCard = new Card(new BorderLayout(), Theme.CARD_RADIUS);
        joyCard.setBorder(BorderFactory.createEmptyBorder(8, 16, 12, 16));
        joyCard.add(joy);
        Card placed = StatCard.of(Icons.Kind.SOFA, placedStat, null);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        row.add(points);
        row.add(joyCard);
        row.add(placed);
        return row;
    }

    /** 지금 데이터로 머리 카드를 다시 채우고 방을 다시 그린다. */
    public void refresh() {
        pointStat.set("보유 포인트", String.format("%,dP", data.getPoints()));
        int joy = rules.satisfaction(data.getPlacedItems());
        joyStat.set("방 꾸미기 만족도", joy + "%");
        joyBar.set(joy / 100.0);
        placedStat.set("배치 아이템", data.getPlacedItems().size() + " / " + ItemId.values().length);
        room.repaint();
    }
}
