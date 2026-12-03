package planningpet.pet.view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.common.view.Bar;
import planningpet.common.view.Breath;
import planningpet.common.view.Card;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Motion;
import planningpet.common.view.Pill;
import planningpet.common.view.StatCard;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Bond;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetEvents.Adopt;
import planningpet.pet.model.PetEvents.From;
import planningpet.pet.model.PetEvents.Place;
import planningpet.pet.model.PetEvents.Tab;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.reward.model.DailyProgress;
import planningpet.reward.model.Level;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;
import planningpet.shop.view.ShopPanel;

/**
 * 나의 방(05 나의 방, UC-14, D-47, D-48, D-52, D-53). 배치는 2026-11-23 나의 방 예시를 따른다(디자인 시스템 10절). 가운데 줄은 방(왼쪽,
 * 위에 펫 칩과 "+")과 펫 패널(오른쪽), 아래 줄은 상점 칸이다. 방 화살표는 없다(D-80). 화면 머리 오른쪽에는 보유 포인트, 방 꾸미기 만족도,
 * 배치 아이템 카드를 둔다. 펫 패널 안은 docs/porting/room.md S7j다. 데이터 변경 알림에 refresh를 거는 일은 화면을 넣는 쪽(Main)이 한다.
 */
public final class PetScreen extends JPanel {
    /** 펫 패널 폭의 기준. 가운데 줄 폭의 4분의 1을 SIDE_W - 30부터 SIDE_W + 60 사이로 쓴다. */
    static final int SIDE_W = 300;
    /** 가운데 줄이 이보다 낮으면 펫 패널을 촘촘하게 놓는다(D-155). 처음 창(안 1120x720)의 가운데 줄 높이다. */
    static final int FULL_H = 349;
    private final AppData data;
    private final PetController pets;
    private final Shop rules;
    final RoomView room;
    final ShopPanel shop;
    /** 방 카드(여백 5, 5, 7, 5)와 펫 패널 카드(여백 12, 12, 14, 12). */
    final Card roomCard;
    private final BorderLayout sideRows = new BorderLayout();
    private final BorderLayout bodyRows = new BorderLayout();
    private final BorderLayout lowerRows = new BorderLayout();
    final Card side = new Card(sideRows, Theme.CARD_RADIUS);
    final JPanel middle;
    /** 화면 머리 오른쪽 카드의 값(D-47, D-52). */
    final StatCard.Value pointStat = new StatCard.Value();
    final StatCard.Value joyStat = new StatCard.Value();
    final StatCard.Value placedStat = new StatCard.Value();
    final Bar joyBar = new Bar(70, 10);
    /** 방 위 펫 칩 줄(D-48). 펫마다 칩 하나이고 펫이 하나면 끝에 "+"다. */
    final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    final CircleButton adopt = new CircleButton(Icons.Kind.PLUS, 40, "펫 데려오기", false);
    /** 펫 패널 맨 위 펫 탭(펫 칩과 같은 알약, D-81). 패널 안 폭을 똑같이 나눈다. */
    final JPanel petTabs = new JPanel(new GridLayout(1, 0, 8, 0)) {
        @Override
        public void doLayout() {
            super.doLayout();
            // 프로토타입과 일부러 다름(O3, docs/porting/README.md 4절 S7j): 탭 하나라도 얼굴 그림을 둔 채 첫 줄이 들지 않으면 탭 모두 얼굴
            // 그림을 뺀다(펫 칩과 같은 꼴). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
            fitFaces(this);
        }
    };
    /** 흰 카드(모서리 14) 안 초상 104와 발자국, 이름, 작은 종류, 레벨, 경험치 글과 막대(05 나의 방, 06 10번). */
    final Card whoCard = new Card(new BorderLayout(), 14);
    final JComponent portrait = portrait();
    /** 앱의 움직임 시계. 넘기지 않았으면 null이다. */
    private Motion motion;
    /** 초상의 숨쉬기(design-system.md 11절). 다시 그리는 곳은 펫 둘레다. */
    final Breath portraitBreath = new Breath(portrait, () -> Breath.around(portrait.getWidth() / 2.0, portrait.getHeight() - 4,
            Math.min(portrait.getWidth(), portrait.getHeight() - 4)));
    /** 초상 오른쪽의 이름 줄, 레벨, 경험치 글과 막대. 낮으면 한 줄에 둘씩 둔다(D-155). */
    private final JPanel info = new JPanel();
    private JPanel nameRow;
    private boolean low;
    final JLabel name = new JLabel();
    /** 줄이기 전 이름. */
    private String fullName = "";
    final JLabel kindTag = new JLabel();
    final JLabel level = new JLabel();
    final JLabel expText = new JLabel();
    final Bar expBar = new Bar(0, 10);
    /** 상태, 꾸미기, 정보 탭(글 12)과 그 내용. 처음은 꾸미기이고 다시 채워도 고른 탭이 남는다(05 나의 방). */
    final Pill[] infoTabs = {new Pill("상태", Icons.Kind.CHART, 12), new Pill("꾸미기", Icons.Kind.SHIRT, 12),
        new Pill("정보", Icons.Kind.INFO, 12)};
    private final CardLayout tabCards = new CardLayout();
    final JPanel tabBody = new JPanel(tabCards);
    /** 꾸미기 탭의 장신구 칸 넷(목걸이, 액세서리, 모자, 의상). 입은 칸은 MINT_PALE 바탕과 MINT 테두리 2다. */
    final JPanel slots = new JPanel(new GridLayout(1, 4, 8, 0));
    final JLabel stateText = new JLabel();
    final JLabel infoText = new JLabel();
    /** 펫 패널 맨 아래 "{이름} 꾸미기"(굵은 12, 게임패드, D-83). */
    final JButton dressButton = new JButton();
    /** 캐릭터 창을 꾸미기 탭으로 연다(D-83, D-93). S7k(#591)가 Main.open의 캐릭터 창 여는 함수로 채우고 테스트가 바꿔 끼운다. */
    public Runnable openCharacter = () -> { };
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
                // 프로토타입과 일부러 다름(O3, docs/porting/README.md 4절 S7i): 둘째 칩이 줄에 들지 않으면 FlowLayout이 그 칩을 보이지 않는 둘째
                // 줄로 내렸다. 그때는 칩 모두 얼굴 그림을 뺀다(분류 탭이 아이콘을 빼는 꼴). FlowLayout은 끝의 사이 8이 줄 밖이어도 한 줄에
                // 둔다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
                faces(chips, true);
                faces(chips, chips.getPreferredSize().width - 8 <= row);
                Dimension c = chips.getPreferredSize();
                chips.setBounds(14, 12, Math.min(c.width, row), c.height);
            }
        };
        roomCard.setBorder(BorderFactory.createEmptyBorder(5, 5, 7, 5));
        roomCard.add(room);
        side.add(petTabs, BorderLayout.NORTH);
        side.add(petBody(), BorderLayout.CENTER);
        middle = new JPanel(null) {
            @Override
            public void doLayout() {
                int sideW = Math.max(SIDE_W - 30, Math.min(SIDE_W + 60, getWidth() / 4));
                setLow(getHeight() < FULL_H);
                fitPortrait(getHeight(), sideW);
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

    /** 구매 확인 창을 띄우는 일을 감쌀 것을 상점에 넘긴다. */
    public void hold(Consumer<Runnable> hold) { shop.hold = hold; }

    /** 못 산 까닭의 짧은 글을 보일 곳을 상점에 넘긴다(D-149). */
    public void onNote(Consumer<String> onNote) { shop.onNote = onNote; }

    /** 방의 펫과 초상이 앱의 Motion 시계로 숨쉰다(design-system.md 11절). 데려오기 창은 움직임 줄이기를 따른다. */
    public void motion(Motion m) {
        motion = m;
        room.motion(m);
        portraitBreath.use(m);
    }

    /** 고른 펫의 초상: 저장된 자세, 장신구, 단계로 숨쉬며 그린다(프로토타입 Pet.drawAt은 시각 0). */
    private JComponent portrait() {
        JComponent v = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                PetState p = data.activePet();
                int size = Math.min(getWidth(), getHeight() - 4);
                CharacterScreen.drawStage(g, p.getKind(), p.getPose(), p.getWear(), Level.of(p.getExp()).getStage(),
                        getWidth() / 2, getHeight() - 4, size, portraitBreath.t());
                g.dispose();
            }
        };
        v.setPreferredSize(new Dimension(104, 104));
        return v;
    }

    /** 펫 탭 아래: 흰 카드(초상 왼쪽, 이름 줄과 레벨과 경험치 오른쪽). */
    private JComponent petBody() {
        name.setFont(Theme.bold(15));
        name.setIcon(Icons.icon(Icons.Kind.PAW, 16, Theme.ICON));
        name.setIconTextGap(6);
        kindTag.setFont(Theme.font(11));
        kindTag.setForeground(Theme.INK_SUB);
        expText.setFont(Theme.font(12));
        expText.setForeground(Theme.INK_SUB);
        // 프로토타입과 일부러 다름(O3, docs/porting/README.md 4절 S7j): 이름이 줄에 들지 않으면 끝을 "…"로 줄이고 툴팁에 전체 이름을
        // 보인다(Ui.fit, 캐릭터 창 이름 줄과 같은 꼴). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
        nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)) {
            @Override
            public void doLayout() {
                int room = getWidth() - name.getIcon().getIconWidth() - name.getIconTextGap() - 5 - kindTag.getPreferredSize().width;
                String shown = Ui.fit(fullName, name.getFontMetrics(name.getFont()), room);
                name.setText(shown);
                name.setToolTipText(shown.equals(fullName) ? null : fullName);
                super.doLayout();
            }
        };
        nameRow.add(name);
        nameRow.add(Box.createHorizontalStrut(5));
        nameRow.add(kindTag);
        nameRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, nameRow.getPreferredSize().height + 4));
        expBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        for (JComponent part : new JComponent[] {nameRow, level, expText, expBar}) {
            part.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        arrange();
        JPanel infoWrap = new JPanel(new GridBagLayout());
        GridBagConstraints k = new GridBagConstraints();
        k.weightx = 1;
        k.fill = GridBagConstraints.HORIZONTAL;
        infoWrap.add(info, k);
        JPanel who = new JPanel(new BorderLayout(10, 0));
        who.add(portrait, BorderLayout.WEST);
        who.add(infoWrap, BorderLayout.CENTER);
        whoCard.add(who);
        JPanel body = new JPanel(bodyRows);
        body.add(whoCard, BorderLayout.NORTH);
        body.add(lower(), BorderLayout.CENTER);
        return body;
    }

    /** 낮은 배치(D-155)와 보통 배치를 바꾼다. */
    private void setLow(boolean on) {
        if (low != on) {
            low = on;
            arrange();
        }
    }

    /**
     * 초상의 크기. 낮은 배치에서는 가운데 줄 높이 h에서 남는 높이를 받되 패널 폭 sideW에 이름, 종류, 레벨이 다 보이는 만큼만 커지고 48보다
     * 작지 않다(D-155).
     */
    private void fitPortrait(int h, int sideW) {
        Dimension size = new Dimension(104, 104);
        if (low) {
            int line = name.getIcon().getIconWidth() + name.getIconTextGap() + name.getFontMetrics(name.getFont()).stringWidth(fullName)
                    + 5 + kindTag.getPreferredSize().width + 6 + level.getPreferredSize().width;
            Insets out = side.getInsets();
            Insets in = whoCard.getInsets();
            int wide = sideW - out.left - out.right - in.left - in.right - 10 - 4 - line;
            int face = Math.max(48, Math.min(104, Math.min(h - 215, wide)));
            size.setSize(face + 4, face);
        }
        if (!size.equals(portrait.getPreferredSize())) {
            portrait.setPreferredSize(size);
            portrait.invalidate();
        }
    }

    private void arrange() {
        side.setBorder(low ? BorderFactory.createEmptyBorder(9, 12, 11, 12) : BorderFactory.createEmptyBorder(12, 12, 14, 12));
        sideRows.setVgap(low ? 7 : 10);
        bodyRows.setVgap(low ? 8 : 10);
        lowerRows.setVgap(low ? 6 : 8);
        dense();
        whoCard.setBorder(low ? BorderFactory.createEmptyBorder(4, 10, 6, 12) : BorderFactory.createEmptyBorder(6, 8, 10, 12));
        level.setFont(Theme.heavy(low ? 17 : 26));
        info.removeAll();
        if (low) {
            JPanel bar = new JPanel(new GridBagLayout());
            GridBagConstraints k = new GridBagConstraints();
            k.weightx = 1;
            k.fill = GridBagConstraints.HORIZONTAL;
            bar.add(expBar, k);
            JPanel first = new JPanel(new BorderLayout(6, 0));
            JPanel second = new JPanel(new BorderLayout(8, 0));
            first.add(nameRow, BorderLayout.CENTER);
            first.add(level, BorderLayout.EAST);
            second.add(expText, BorderLayout.WEST);
            second.add(bar, BorderLayout.CENTER);
            info.setLayout(new BorderLayout(0, 3));
            info.add(first, BorderLayout.NORTH);
            info.add(second, BorderLayout.SOUTH);
            Theme.clear(info);
        } else {
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            for (Component part : new Component[] {nameRow, level, expText, Box.createVerticalStrut(6), expBar}) {
                info.add(part);
            }
        }
        info.invalidate();
        side.repaint();
    }

    /** 낮은 배치에서는 펫 탭도 낮다. */
    private void dense() {
        for (Component k : petTabs.getComponents()) {
            ((Pill) k).dense(low);
        }
    }

    /** 흰 카드 아래: 상태, 꾸미기, 정보 탭과 그 내용. */
    private JComponent lower() {
        ButtonGroup group = new ButtonGroup();
        // 프로토타입과 일부러 다름(docs/porting/README.md 4절 S7k): 탭 하나라도 아이콘을 둔 채 들지 않으면 셋 모두 아이콘을 뺀다(분류 탭, 펫 탭과
        // 같은 꼴). 펫 패널 270에서 "꾸미기"가 "꾸…"로 줄었다. 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
        JPanel tabRow = new JPanel(new GridLayout(1, 3, 6, 0)) {
            @Override
            public void doLayout() {
                super.doLayout();
                fitFaces(this);
            }
        };
        String[] names = {"상태", "꾸미기", "정보"};
        for (int i = 0; i < infoTabs.length; i++) {
            String n = names[i];
            group.add(infoTabs[i]);
            tabRow.add(infoTabs[i]);
            Tab t = Tab.values()[i];
            infoTabs[i].addActionListener(e -> {
                tabCards.show(tabBody, n);
                data.usage().record(() -> PetEvents.tabViewed(Place.PANEL, t));
            });
        }
        infoTabs[1].setSelected(true);
        for (JLabel l : new JLabel[] {stateText, infoText}) {
            l.setFont(Theme.font(13));
            l.setVerticalAlignment(JLabel.TOP);
        }
        tabBody.add(stateText, "상태");
        tabBody.add(slots, "꾸미기");
        tabBody.add(infoText, "정보");
        tabCards.show(tabBody, "꾸미기");
        dressButton.setFont(Theme.bold(12));
        dressButton.setIcon(Icons.icon(Icons.Kind.GAMEPAD, 16, Theme.ICON));
        dressButton.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
        dressButton.addActionListener(e -> openDress(From.DRESS_BUTTON));
        JPanel lower = new JPanel(lowerRows);
        lower.add(tabRow, BorderLayout.NORTH);
        lower.add(tabBody, BorderLayout.CENTER);
        lower.add(dressButton, BorderLayout.SOUTH);
        return lower;
    }

    /** 캐릭터 창을 꾸미기 탭으로 연다. 창이 닫힐 때까지 돌아오지 않아 기록이 앞이다. */
    private void openDress(From from) {
        data.usage().record(() -> PetEvents.opened(from, Tab.DRESS));
        openCharacter.run();
    }

    /** 펫 pet의 장신구 칸 하나: 입은 장신구 그림, 없으면 칸 아이콘. 누르면 캐릭터 창을 꾸미기 탭으로 연다(D-93). */
    private JComponent slot(Slot slot, WearId worn, PetKind pet) {
        Icons.Kind kind = switch (slot) {
            case NECK -> Icons.Kind.COLLAR;
            case ACCESSORY -> Icons.Kind.BOW;
            case HAT -> Icons.Kind.HAT;
            case CLOTHES -> Icons.Kind.SHIRT;
        };
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                int s = Math.min(getWidth(), getHeight()) - 4;
                int x = (getWidth() - s) / 2;
                Card.shadow(g, x, 1, s, s, 14);
                g.setColor(worn != null ? Theme.MINT_PALE : Theme.CARD_TOP);
                g.fillRoundRect(x, 1, s, s, 14, 14);
                g.setColor(worn != null ? Theme.MINT : Theme.CARD_EDGE);
                g.setStroke(new BasicStroke(worn != null ? 2f : 1f));
                g.drawRoundRect(x, 1, s, s, 14, 14);
                BufferedImage im = worn == null ? null : Images.wear(worn, pet);
                int p = s * 3 / 5;
                if (im != null) {
                    Images.fit(g, im, x + (s - p) / 2, 1 + (s - p) / 2, p, p);
                } else {
                    Icons.draw(g, kind, x + (s - p) / 2, 1 + (s - p) / 2, p, worn != null ? Theme.ICON : Theme.MINT_LINE);
                }
                g.dispose();
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setToolTipText(slot.label() + ": " + (worn == null ? "안 입었어요" : worn.label()));
        b.setPreferredSize(new Dimension(56, 58));
        b.addActionListener(e -> openDress(From.SLOT));
        return b;
    }

    /** 칩이나 펫 탭의 얼굴 그림을 보이거나 뺀다(O3 잠정). */
    /** 알약 하나라도 그림이나 아이콘을 둔 채 들지 않으면 줄의 알약 모두 그것을 뺀다(O3 잠정). */
    private static void fitFaces(JPanel row) {
        faces(row, true);
        boolean fit = true;
        for (Component k : row.getComponents()) {
            fit &= k.getPreferredSize().width <= k.getWidth();
        }
        faces(row, fit);
    }

    private static void faces(JPanel row, boolean on) {
        for (Component k : row.getComponents()) {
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
     * AdoptDialog.answer). 창이 열린 사이 다른 앱이 그 종류를 데려왔으면 다시 띄우지 않는다(06 22번). 둘 다 있으면 아무것도 하지 않는다.
     */
    void openAdopt() {
        PetKind kind = data.pet(PetKind.DOG) == null ? PetKind.DOG : data.pet(PetKind.CAT) == null ? PetKind.CAT : null;
        if (kind == null) {
            return;
        }
        AdoptDialog d = new AdoptDialog(kind, motion != null && motion.reduced());
        Adopt outcome;
        do {
            JOptionPane pane = d.pane();
            showAdopt.accept(d, pane);
            outcome = d.answer(pane, pets);
            adoptClosed(outcome);
        } while (outcome != Adopt.CANCEL && data.pet(kind) == null);
    }

    private void adoptClosed(Adopt outcome) {
        data.usage().record(() -> PetEvents.adoptClosed(outcome));
    }

    /** 지금 데이터로 머리 카드, 펫 칩, 펫 패널을 다시 채우고 방을 다시 그린다. */
    public void refresh() {
        pointStat.set("보유 포인트", String.format("%,dP", data.getPoints()));
        int joy = rules.satisfaction(data.getPlacedItems());
        joyStat.set("방 꾸미기 만족도", joy + "%");
        joyBar.set(joy / 100.0);
        placedStat.set("배치 아이템", data.getPlacedItems().size() + " / " + ItemId.values().length);
        chips.removeAll();
        petTabs.removeAll();
        ButtonGroup group = new ButtonGroup();
        ButtonGroup tabGroup = new ButtonGroup();
        for (PetKind kind : PetKind.values()) {
            PetState q = data.pet(kind);
            if (q == null) {
                continue;
            }
            // D-80: 펫 칩은 그 펫을 고르기만 한다. 캐릭터 창은 홈 펫 카드, 장신구 칸, "{이름} 꾸미기"로 연다.
            chips.add(petPill(q, group, PetEvents.Via.CHIP));
            // 05 나의 방: 펫 탭의 글은 펫 칩과 같고 누르면 고르기만 한다.
            petTabs.add(petPill(q, tabGroup, PetEvents.Via.PANEL_TAB));
        }
        if (data.getPets().size() < 2) {
            chips.add(adopt);
        }
        dense();
        chips.revalidate();
        petTabs.revalidate();
        PetState p = data.activePet();
        fullName = p.getName();
        name.setText(fullName);
        kindTag.setText(p.getKind().label());
        Level lv = Level.of(p.getExp());
        level.setText("Lv. " + lv.getLevel());
        expText.setText(lv.text());
        expBar.set(lv.ratio());
        dressButton.setText(p.getName() + " 꾸미기");
        slots.removeAll();
        for (Slot slot : Slot.values()) {
            slots.add(slot(slot, p.getWear().get(slot), p.getKind()));
        }
        slots.revalidate();
        // 06 27번의 값(D-49)과 오늘 끝낸 일. 이름은 HTML로 읽히지 않게 바꾼다.
        stateText.setText("<html>오늘 끝낸 일 <b>" + DailyProgress.of(data.getBook(), data.today()).getDone() + "개</b><br>친밀도 <b>"
                + Bond.percent(data.getBook().rewardHistory(), p.getKind()) + "%</b><br>함께한 날 <b>"
                + Bond.days(data.getBook().rewardHistory(), p.getKind()) + "일</b></html>");
        infoText.setText("<html>" + p.getKind().label() + " <b>" + Ui.esc(p.getName()) + "</b><br>자세 " + p.getPose().label() + "</html>");
        portrait.repaint();
        room.repaint();
    }

    /** 펫 칩과 펫 탭 하나(D-81: 지은 이름과 레벨, 종류는 이름 옆에 작게). 누르면 그 펫을 고른다. */
    private Pill petPill(PetState q, ButtonGroup group, PetEvents.Via via) {
        PetKind kind = q.getKind();
        Pill pill = new Pill(q.getName(), null, 13).small(kind.label())
                .picture(PetRigArt.face(kind, Level.of(q.getExp()).getStage(), q.getWear().values()))
                .second("Lv. " + Level.of(q.getExp()).getLevel());
        pill.setSelected(q == data.activePet());
        pill.addActionListener(e -> pets.select(kind, via));
        group.add(pill);
        return pill;
    }
}
