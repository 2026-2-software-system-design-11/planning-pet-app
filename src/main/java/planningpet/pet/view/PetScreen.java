package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.HashSet;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.common.view.Bar;
import planningpet.common.view.Card;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Pill;
import planningpet.common.view.StatCard;
import planningpet.common.view.Theme;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;
import planningpet.shop.controller.ShopController;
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
    private final PetController pets;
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
    /** 방 위 펫 칩 줄(D-48). 펫마다 칩 하나이고 펫이 하나면 끝에 "+"다. */
    final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    final CircleButton adopt = new CircleButton(Icons.Kind.PLUS, 40, "펫 데려오기", false);
    /** 데려오기 창을 띄우고 닫힐 때까지 기다린다. 창은 headless 검사에서 만들 수 없어 검사가 바꿔 끼운다. */
    public BiConsumer<AdoptDialog, JOptionPane> showAdopt = (d, pane) -> d.show(this, pane);

    public PetScreen(AppData data, AppController app, PetController pets) {
        super(new BorderLayout(0, Theme.GAP));
        this.data = data;
        this.pets = pets;
        this.rules = new Shop(data);
        room = new RoomView(data, app.getBubble());
        room.add(chips);
        chips.setOpaque(false);
        adopt.addActionListener(e -> openAdopt());
        roomCard = new Card(new BorderLayout(), Theme.CARD_RADIUS) {
            @Override
            public void doLayout() {
                super.doLayout();
                int row = room.getWidth() - 28;
                // 프로토타입과 일부러 다름(O3, docs/porting.md 4절 S7i): 둘째 칩이 줄에 들지 않으면 FlowLayout이 그 칩을 보이지 않는 둘째
                // 줄로 내렸다. 그때는 칩 모두 얼굴 그림을 뺀다(분류 탭이 아이콘을 빼는 꼴). FlowLayout은 끝의 사이 8이 줄 밖이어도 한 줄에
                // 둔다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
                faces(true);
                faces(chips.getPreferredSize().width - 8 <= row);
                Dimension c = chips.getPreferredSize();
                chips.setBounds(14, 12, Math.min(c.width, row), c.height);
            }
        };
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
        // 상점 칸의 단추가 부르는 controller(docs/porting/room.md S7g).
        shop = new ShopPanel(data, new ShopController(data, app));
        shop.setPreferredSize(new Dimension(0, 236));
        add(shop, BorderLayout.SOUTH);
        refresh();
    }

    /** 칩의 얼굴 그림을 보이거나 뺀다(O3 잠정). */
    private void faces(boolean on) {
        for (Component k : chips.getComponents()) {
            if (k instanceof Pill p) {
                p.showIcon(on);
            }
        }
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

    /**
     * "+"(UC-20, 05 펫 데려오기 창). 아직 없는 종류 하나로 창을 띄우고 답을 넘긴다. 저장에 실패하면 같은 창을 다시 띄운다(O6 잠정,
     * AdoptDialog.answer). 둘 다 있으면 아무것도 하지 않는다.
     */
    void openAdopt() {
        PetKind kind = data.pet(PetKind.DOG) == null ? PetKind.DOG : data.pet(PetKind.CAT) == null ? PetKind.CAT : null;
        if (kind == null) {
            return;
        }
        AdoptDialog d = new AdoptDialog(kind);
        JOptionPane pane;
        do {
            pane = d.pane();
            showAdopt.accept(d, pane);
        } while (d.answer(pane, pets));
    }

    /** 지금 데이터로 머리 카드와 펫 칩을 다시 채우고 방을 다시 그린다. */
    public void refresh() {
        pointStat.set("보유 포인트", String.format("%,dP", data.getPoints()));
        int joy = rules.satisfaction(data.getPlacedItems());
        joyStat.set("방 꾸미기 만족도", joy + "%");
        joyBar.set(joy / 100.0);
        placedStat.set("배치 아이템", data.getPlacedItems().size() + " / " + ItemId.values().length);
        chips.removeAll();
        ButtonGroup group = new ButtonGroup();
        for (PetKind kind : PetKind.values()) {
            PetState q = data.pet(kind);
            if (q == null) {
                continue;
            }
            // D-81: 지은 이름과 레벨, 종류는 이름 옆에 작게.
            Pill chip = new Pill(q.getName(), null, 13).small(kind.label())
                    .picture(PetArt.face(kind, new HashSet<>(q.getWear().values())))
                    .second("Lv. " + Level.of(q.getExp()).getLevel());
            chip.setSelected(q == data.activePet());
            // D-80: 펫 칩은 그 펫을 고르기만 한다. 캐릭터 창은 홈 펫 카드, 장신구 칸, "{이름} 꾸미기"로 연다.
            chip.addActionListener(e -> pets.select(kind));
            group.add(chip);
            chips.add(chip);
        }
        if (data.getPets().size() < 2) {
            chips.add(adopt);
        }
        chips.revalidate();
        room.repaint();
    }
}
