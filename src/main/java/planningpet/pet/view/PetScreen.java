package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.common.view.Card;
import planningpet.common.view.Theme;
import planningpet.shop.view.ShopPanel;

/**
 * 나의 방(05 나의 방, UC-14, D-47, D-48, D-52, D-53). 배치는 2026-11-23 나의 방 예시를 따른다(디자인 시스템 10절). 가운데 줄은 방(왼쪽,
 * 위에 펫 칩과 "+")과 펫 패널(오른쪽), 아래 줄은 상점 칸이다. 방 화살표는 없다(D-80). 화면 머리 오른쪽에는 보유 포인트, 방 꾸미기 만족도,
 * 배치 아이템 카드를 둔다. 펫 패널 안은 S7j다(docs/porting/room.md S7i). 데이터 변경 알림에 refresh를 거는 일은 화면을 넣는 쪽(Main)이 한다.
 */
public final class PetScreen extends JPanel {
    /** 펫 패널 폭의 기준. 가운데 줄 폭의 4분의 1을 SIDE_W - 30부터 SIDE_W + 60 사이로 쓴다. */
    static final int SIDE_W = 300;
    final RoomView room;
    final ShopPanel shop;
    /** 방 카드(여백 5, 5, 7, 5)와 펫 패널 카드(여백 12, 12, 14, 12). 펫 패널 안은 S7j가 채운다. */
    final Card roomCard;
    final Card side = new Card(new BorderLayout(0, 10), Theme.CARD_RADIUS);
    final JPanel middle;

    public PetScreen(AppData data, AppController app) {
        super(new BorderLayout(0, Theme.GAP));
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
    }
}
