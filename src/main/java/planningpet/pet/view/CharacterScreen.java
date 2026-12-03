package planningpet.pet.view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToIntBiFunction;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import planningpet.app.model.AppData;
import planningpet.app.model.PromptEvents.Answer;
import planningpet.app.model.PromptEvents.Prompt;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Bar;
import planningpet.common.view.Breath;
import planningpet.common.view.Card;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Pill;
import planningpet.common.view.Prompts;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.Bond;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetEvents.Place;
import planningpet.pet.model.PetEvents.Tab;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.Wardrobe;
import planningpet.pet.model.WearId;
import planningpet.reward.model.DailyProgress;
import planningpet.reward.model.Level;
import planningpet.shop.model.ItemId;

/**
 * 캐릭터 창 안(05 캐릭터 창, D-47~D-51, D-58). 큰 카드에 왼쪽 열(펫 탭, 방 속 큰 펫과 화살표, 자세 다섯 칸)과 오른쪽 카드(이름,
 * 레벨, 친밀도, 경험치, 성장 단계, 상태와 꾸미기와 정보 탭, 꾸미기 적용)를 둔다. 데이터가 바뀌면 다시 그린다(docs/porting/character.md
 * S8e, S8e2, S8f, S8g, S8h).
 */
final class CharacterScreen extends JPanel {
    private final AppData data;
    private final PetController pets;
    /**
     * 펫 탭 줄. 고양이, 강아지 차례이고 왼쪽 열 폭을 똑같이 나눈다(나의 방 펫 탭과 같은 꼴). 프로토타입과 일부러 다름: 프로토타입은
     * FlowLayout(사이 10)이라 작은 창에서 둘째 탭이 둘째 줄로 넘어가 보이지 않았다(05 "펫마다 하나", docs/porting/README.md 4절 S8e).
     * 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    final JPanel petTabs = new JPanel(new GridLayout(1, 0, 8, 0));
    /** 자세 다섯 칸(D-50 차례). */
    final JPanel poses = new JPanel(new GridLayout(1, Pose.values().length, 10, 0));
    /**
     * 방 그림의 넘치는 높이에서 위로 자르는 몫(디자인 시스템 6절). 프로토타입과 일부러 다름: 프로토타입 캐릭터 창은 가운데(0.5)를
     * 기준으로 자른다(docs/porting/README.md 4절 S8c2).
     */
    static final double ROOM_TOP = 0.65;
    /** 아직 적용하지 않은 장신구(D-51). draftKind의 펫 것이다. */
    final Map<Slot, WearId> draft = new EnumMap<>(Slot.class);
    /** 입혀 보기 전의 장신구. draft와 다른 칸만 적용한다(D-131). */
    private final Map<Slot, WearId> worn = new EnumMap<>(Slot.class);
    private PetKind draftKind;
    /** 창의 펫. 열 때의 고른 펫이고 이 창에서 고르면 바뀐다. 다른 앱이 고른 펫을 바꿔도 그대로다(S267). 열기 전이면 null이다. */
    private PetKind own;
    /** 큰 펫 양옆 화살표. 고른 펫을 바꾼다(D-80). 펫이 하나면 흐리다. */
    final CircleButton prevPet = new CircleButton(Icons.Kind.LEFT, 40, "앞 펫", false);
    final CircleButton nextPet = new CircleButton(Icons.Kind.RIGHT, 40, "다음 펫", false);
    /** 방 그림 위 큰 펫 무대. */
    final JComponent stage = stage();
    /** 큰 펫의 숨쉬기(design-system.md 11절). 자세 칸과 성장 단계는 멈춘 그림이라 걸지 않는다(D-122). */
    final Breath breath = new Breath(stage, () -> Breath.around(stage.getWidth() / 2.0, ground(stage.getHeight()),
            petSize(stage.getWidth(), stage.getHeight())));
    /** 왼쪽 열(펫 탭, 방 카드, 자세 칸). */
    final JPanel left = new JPanel(new BorderLayout(0, 10));
    /** 오른쪽 카드(폭 420). */
    final JPanel right = new Card(new BorderLayout(0, 10), 20);
    /** 이름 줄의 이름(발자국)과 그 옆 작은 종류(D-81). */
    final JLabel name = new JLabel();
    final JLabel kindTag = new JLabel();
    final JButton rename = new JButton("이름 변경");
    /**
     * 이름 줄. 이름이 "이름 변경" 단추 앞까지 들어가지 않으면 끝을 "…"로 줄이고 툴팁에 전체 이름을 보인다(Ui.fit, 홈 펫 카드와 같은
     * 꼴). 프로토타입과 일부러 다름: 프로토타입은 줄이지 않아 10자 안의 넓은 이름("WWWWWWWWWW")이 단추와 13 겹쳤다(docs/porting/README.md
     * 4절 S8f). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    final JPanel nameLine = new JPanel(new BorderLayout()) {
        @Override
        public void doLayout() {
            fitName(getWidth());
            super.doLayout();
        }
    };
    /** 줄이기 전 이름. */
    private String fullName = "";
    final JLabel level = new JLabel();
    /** 친밀도 알약의 글(06 27번)과 그 분홍 바탕. */
    final JLabel bond = new JLabel();
    final JPanel bondPill = new JPanel(new BorderLayout()) {
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(0xFFECEE));
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
            g.dispose();
        }
    };
    final JLabel expText = new JLabel();
    final Bar expBar = new Bar(0, 12);
    /** 성장 단계 그림(D-50). */
    final JComponent stages = growth();
    /** 상태, 꾸미기, 정보 탭(05 캐릭터 창 5번). 탭 글이 내용 판의 이름이다. */
    final Pill[] tabs = {new Pill("상태", Icons.Kind.CHART, 14), new Pill("꾸미기", Icons.Kind.SHIRT, 14),
        new Pill("정보", Icons.Kind.INFO, 14)};
    private final CardLayout tabCards = new CardLayout();
    private final JPanel tabBody = new JPanel(tabCards);
    /** 꾸미기 탭의 내용 판. 왼쪽 칸 목록, 오른쪽 고른 칸의 장신구 카드다(05 캐릭터 창 6번, 7번). */
    final JPanel dress = new JPanel(new BorderLayout(10, 0));
    /** 칸 목록(목걸이, 액세서리, 모자, 의상 차례). */
    final JToggleButton[] slotButtons = new JToggleButton[Slot.values().length];
    /** 고른 칸의 장신구 카드 줄. 넷이 안 되면 빈 칸으로 채운다. */
    final JPanel wears = new JPanel(new GridLayout(1, 4, 10, 0));
    /** 꾸미기 탭에서 고른 칸. 처음은 목걸이이고 창을 다시 열어도 그대로다(계획 Q3). */
    private Slot slot = Slot.NECK;
    /** 꾸미기 적용(주 행동, 05 캐릭터 창 8번). 꾸미기 탭에서만 보이고 입혀 본 것이 저장된 것과 같으면 흐리다. */
    final JButton apply = new JButton("꾸미기 적용");
    final JLabel stateText = new JLabel();
    final JLabel infoText = new JLabel();
    /** 꾸미기 적용 확인 창의 제목(05). */
    static final String LEAVE = "꾸미기";
    /** 제목과 내용으로 물음 창을 띄우고 고른 단추의 번호를 돌려준다(창을 닫으면 -1). 검사가 바꿔 끼운다. */
    ToIntBiFunction<String, JOptionPane> ask = (title, pane) -> {
        JDialog dialog = AppIcon.dialog(pane, this, title);
        pane.selectInitialValue();
        dialog.setVisible(true);
        dialog.dispose();
        return Arrays.asList(pane.getOptions()).indexOf(pane.getValue());
    };

    /** 물음 창이 떠 있는가. 그동안 다른 앱의 저장을 읽지 않는다(D-157). */
    boolean asking;
    /** 창을 열며 앱이 탭을 고르는 중인가. 그동안 탭 누름을 기록하지 않는다. */
    private boolean opening;
    /** 떠 있는 이름 변경 창의 칸. 없으면 null이다. */
    private JTextField naming;
    /** 이름 변경 창을 열 때의 이름이나 다른 앱을 따라간 이름. 칸이 이것과 같으면 건드리지 않은 것이다(S249). */
    private String named;

    CharacterScreen(AppData data, PetController pets) {
        super(new BorderLayout());
        this.data = data;
        this.pets = pets;
        Card main = new Card(new BorderLayout(Theme.GAP + 4, 0), 24);
        main.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        main.add(left(), BorderLayout.CENTER);
        main.add(right(), BorderLayout.EAST);
        add(main);
        // 창(D-58)은 메인 창 밖이라 앱 틀의 투명 처리가 닿지 않는다. 다시 그린 부품도 투명하게 한다.
        data.onChange(() -> {
            refresh();
            Theme.clear(this);
        });
        Theme.clear(this);
    }

    /** 창의 펫. 열기 전이면 고른 펫이다. */
    private PetState pet() {
        return own == null || data.pet(own) == null ? data.activePet() : data.pet(own);
    }

    /** 이 창에서 펫을 골랐다. */
    private void chosen() {
        if (own != null) {
            own = data.getActiveKind();
        }
        refresh();
        Theme.clear(this);
    }

    private JComponent left() {
        left.add(petTabs, BorderLayout.NORTH);
        Card roomCard = new Card(new BorderLayout(), 18);
        roomCard.setBorder(BorderFactory.createEmptyBorder(5, 5, 7, 5));
        roomCard.add(stage);
        stage.add(prevPet);
        stage.add(nextPet);
        prevPet.addActionListener(e -> stepPet(-1));
        nextPet.addActionListener(e -> stepPet(1));
        left.add(roomCard, BorderLayout.CENTER);
        poses.setPreferredSize(new Dimension(0, 100));
        left.add(poses, BorderLayout.SOUTH);
        return left;
    }

    private JComponent right() {
        right.setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));
        JPanel upper = new JPanel(new BorderLayout(0, 10));
        upper.add(head(), BorderLayout.NORTH);
        Card growthCard = new Card(new BorderLayout(0, 4), 16);
        growthCard.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JLabel title = new JLabel("성장 단계");
        title.setFont(Theme.bold(15));
        growthCard.add(title, BorderLayout.NORTH);
        growthCard.add(stages, BorderLayout.CENTER);
        upper.add(growthCard, BorderLayout.CENTER);
        right.add(upper, BorderLayout.NORTH);
        right.add(lower(), BorderLayout.CENTER);
        right.setPreferredSize(new Dimension(420, 0));
        return right;
    }

    /** 탭 줄과 그 아래 고른 탭의 내용, 맨 아래 꾸미기 적용. 처음은 상태 탭이다. */
    private JComponent lower() {
        ButtonGroup group = new ButtonGroup();
        JPanel tabRow = new JPanel(new GridLayout(1, 3, 8, 0));
        for (Pill t : tabs) {
            group.add(t);
            tabRow.add(t);
            t.addActionListener(e -> {
                tabCards.show(tabBody, t.getText());
                apply.setVisible(t == tabs[1]);
                if (!opening) {
                    data.usage().record(() -> PetEvents.tabViewed(Place.DIALOG, Tab.values()[Arrays.asList(tabs).indexOf(t)]));
                }
            });
        }
        tabs[0].setSelected(true);
        tabBody.add(text(stateText), "상태");
        tabBody.add(dress(), "꾸미기");
        tabBody.add(text(infoText), "정보");
        tabCards.show(tabBody, "상태");
        apply.setVisible(false);
        apply.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        apply.setFont(Theme.bold(16));
        apply.setIcon(Icons.icon(Icons.Kind.PAW, 20, Color.WHITE));
        apply.setIconTextGap(8);
        apply.setBorder(BorderFactory.createEmptyBorder(10, 60, 12, 60));
        apply.addActionListener(e -> applyDraft(PetEvents.WearVia.APPLY_BUTTON));
        JPanel applyRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        applyRow.add(apply);
        JPanel lower = new JPanel(new BorderLayout(0, 10));
        lower.add(tabRow, BorderLayout.NORTH);
        lower.add(tabBody, BorderLayout.CENTER);
        lower.add(applyRow, BorderLayout.SOUTH);
        return lower;
    }

    /** 꾸미기 탭: 왼쪽 칸 목록, 오른쪽 고른 칸의 장신구 카드. 카드는 refresh가 채운다. */
    private JComponent dress() {
        JPanel list = new JPanel(new GridLayout(0, 1, 0, 4));
        ButtonGroup group = new ButtonGroup();
        for (Slot s : Slot.values()) {
            JToggleButton b = new JToggleButton(s.label(), Icons.icon(WearCard.icon(s), 18, Theme.ICON), s == slot);
            b.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
            b.setFont(Theme.bold(13));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setIconTextGap(8);
            b.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
            b.addActionListener(e -> {
                if (slot != s) {
                    data.usage().record(() -> PetEvents.slotPicked(s));
                }
                slot = s;
                refresh();
            });
            group.add(b);
            slotButtons[s.ordinal()] = b;
            list.add(b);
        }
        JPanel listWrap = new JPanel(new BorderLayout());
        listWrap.add(list, BorderLayout.NORTH);
        listWrap.setPreferredSize(new Dimension(112, 0));
        wears.setPreferredSize(new Dimension(0, 116));
        JPanel wearWrap = new JPanel(new BorderLayout());
        wearWrap.add(wears, BorderLayout.NORTH);
        dress.add(listWrap, BorderLayout.WEST);
        dress.add(wearWrap, BorderLayout.CENTER);
        return dress;
    }

    /** 장신구 카드를 누르면 입혀 보고, 입혀 보는 카드면 벗겨 본다(D-51). 저장하지 않는다. */
    private void tryOn(WearId w) {
        Slot s = Wardrobe.slotOf(w);
        boolean on = draft.get(s) != w;
        if (on) {
            draft.put(s, w);
        } else {
            draft.remove(s);
        }
        refresh();
        data.usage().record(() -> PetEvents.wearTried(w, pet().getKind(), on));
    }

    private static JComponent text(JLabel l) {
        l.setFont(Theme.font(14));
        l.setVerticalAlignment(SwingConstants.TOP);
        l.setBorder(BorderFactory.createEmptyBorder(6, 8, 0, 8));
        return l;
    }

    /**
     * 캐릭터 창을 열 때 부른다(D-58). 입혀 보던 장신구를 버리고 저장된 것에서 시작한다. 늘 상태 탭으로 열고, dress(장신구 칸,
     * "{이름} 꾸미기")면 꾸미기 탭으로 연다(D-93).
     */
    void opened(boolean dress) {
        own = data.getActiveKind();
        draftKind = null;
        Pill tab = tabs[dress ? 1 : 0];
        if (!tab.isSelected()) {
            opening = true;
            try {
                tab.doClick(0);
            } finally {
                opening = false;
            }
        }
        refresh();
        Theme.clear(this);
    }

    /** 지금 고른 탭 이름(상태, 꾸미기, 정보). */
    String tab() {
        for (Pill t : tabs) {
            if (t.isSelected()) {
                return t.getText();
            }
        }
        return "";
    }

    /**
     * D-61: 입혀 본 장신구가 저장된 것과 다르면 적용, 버리기, 취소를 묻는다. 창을 닫거나 다른 펫을 고르기 전에 부른다. 하던 일을 이어도
     * 되면 true다. 취소, 물음 창 닫기, 적용의 저장 실패면 false이고 입혀 본 것을 그대로 둔다.
     */
    boolean confirmLeave() {
        PetState p = pet();
        if (draft.equals(p.getWear())) {
            return true;
        }
        asking = true;
        int answer;
        try {
            answer = Prompts.ask(data, Prompt.LEAVE_WEAR, null, null, () -> ask.applyAsInt(LEAVE, leavePane()), Answer.YES, Answer.DISCARD,
                    Answer.CANCEL);
        } finally {
            asking = false;
        }
        if (answer == 0) {
            return applyDraft(PetEvents.WearVia.LEAVE_PROMPT);
        }
        if (answer == 1) {
            draft.clear();
            draft.putAll(p.getWear());
            refresh();
            return true;
        }
        return false;
    }

    /** 입혀 본 것을 적용한다. 저장했으면 저장된 것에서 다시 시작하고(레벨이 모자라게 된 칸은 저장된 값이다, S306) 참이다. */
    private boolean applyDraft(PetEvents.WearVia via) {
        if (pets.applyWear(pet().getKind(), worn, new EnumMap<>(draft), via).failed()) {
            return false;
        }
        draftKind = null;
        refresh();
        return true;
    }

    /** 꾸미기 적용 확인 창의 내용(05). 처음 단추는 적용이다(계획 Q4). */
    static JOptionPane leavePane() {
        String[] options = {"적용", "버리기", "취소"};
        return new JOptionPane("입혀 본 장신구를 적용할까요?", JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options,
                options[0]);
    }

    /** 이름 변경 창의 제목(05). */
    static final String RENAME = "이름 변경";

    /**
     * 이름 변경 창의 내용(05): 지금 이름이 든 칸(12열, 10자까지, 창이 뜨면 초점), 흐린 안내, 취소와 저장. 처음 단추는 저장이다
     * (계획 Q4).
     */
    static JOptionPane renamePane(PetState p) {
        JTextField field = new JTextField(p.getName(), 12);
        Ui.limit(field, 10);
        Ui.focusWhenShown(field);
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.add(field, BorderLayout.NORTH);
        panel.add(Ui.hint("10자까지. 비워 두면 " + PetState.defaultName(p.getKind()) + "로 불러요"), BorderLayout.SOUTH);
        String[] options = {"취소", "저장"};
        return new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options, options[1]);
    }

    /** 이름 변경 창 내용의 이름 칸. */
    static JTextField nameField(JOptionPane pane) {
        return (JTextField) ((JPanel) pane.getMessage()).getComponent(0);
    }

    /**
     * 저장(1)이면 칸의 글로 rename을 부른다(06 30번). 건드리지 않은 칸이면 이름을 쓰지 않는다(S249). 취소와 창 닫기(-1)는 바꾸지 않는다.
     * 저장 실패는 rename이 되돌리고 알린다.
     */
    private void askRename() {
        PetState p = pet();
        JOptionPane pane = renamePane(p);
        naming = nameField(pane);
        named = naming.getText();
        int answer;
        try {
            answer = Prompts.ask(data, Prompt.RENAME, null, null, () -> ask.applyAsInt(RENAME, pane), Answer.CANCEL, Answer.YES);
        } finally {
            naming = null;
        }
        if (answer == 1) {
            String text = nameField(pane).getText();
            pets.rename(p.getKind(), text.equals(named) ? null : text);
        }
    }

    /** 다른 앱의 저장을 읽은 뒤 떠 있는 이름 변경 창의 건드리지 않은 칸에 새 이름을 보인다. 커서 자리는 둔다(S249). */
    void follow() {
        if (naming != null && pet() != null && naming.getText().equals(named) && !named.equals(pet().getName())) {
            named = pet().getName();
            int at = naming.getCaretPosition();
            naming.setText(named);
            naming.setCaretPosition(Math.min(at, named.length()));
        }
    }

    /** width 폭의 이름 줄에서 단추, 발자국과 그 사이, 띄움 8, 작은 종류를 뺀 폭에 이름을 맞춘다. */
    private void fitName(int width) {
        int room = width - rename.getPreferredSize().width - name.getIcon().getIconWidth() - name.getIconTextGap() - 8
                - kindTag.getPreferredSize().width;
        String shown = Ui.fit(fullName, name.getFontMetrics(name.getFont()), room);
        name.setText(shown);
        name.setToolTipText(shown.equals(fullName) ? null : fullName);
    }

    /** 성장 단계: 같은 앉은 그림의 세 크기를 화살표로 잇고 지금 단계에 연민트 바탕을 깐다(D-50). 큰 펫처럼 입혀 보는 장신구(draft)로 그린다(D-120). */
    private JComponent growth() {
        JComponent v = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                PetState p = pet();
                int now = Level.of(p.getExp()).getStage();
                int cell = getWidth() / 3;
                int size = Math.min(cell - 30, getHeight() - 8);
                for (int i = 1; i <= 3; i++) {
                    int cx = cell * (i - 1) + cell / 2;
                    if (i == now) {
                        g.setColor(Theme.MINT_PALE);
                        g.fillRoundRect(cx - cell / 2 + 12, 0, cell - 24, getHeight(), 16, 16);
                    }
                    drawStage(g, p.getKind(), Pose.SIT, draft, i, cx, getHeight() - 6, size);
                    if (i < 3) {
                        Icons.draw(g, Icons.Kind.RIGHT, cell * i - 9, getHeight() / 2 - 9, 18, Theme.MINT_DEEP);
                    }
                }
                g.dispose();
            }
        };
        v.setPreferredSize(new Dimension(0, 84));
        v.setToolTipText("레벨 1~3, 4~6, 7~10에서 자라요");
        return v;
    }

    /** 이름 줄(이름, 작은 종류, "이름 변경"), "Lv. n"과 친밀도 알약, 경험치 글과 막대를 세 줄로 놓는다. */
    private JComponent head() {
        name.setFont(Theme.heavy(22));
        name.setIcon(Icons.icon(Icons.Kind.PAW, 24, Theme.ICON));
        name.setIconTextGap(8);
        rename.setFont(Theme.bold(13));
        rename.setIcon(Icons.icon(Icons.Kind.PENCIL, 16, Theme.ICON));
        rename.setIconTextGap(6);
        rename.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 14));
        rename.addActionListener(e -> askRename());
        kindTag.setFont(Theme.font(14));
        kindTag.setForeground(Theme.INK_SUB);
        JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        nameRow.add(name);
        nameRow.add(Box.createHorizontalStrut(8));
        nameRow.add(kindTag);
        JPanel nameWrap = new JPanel(new GridBagLayout());
        nameWrap.add(nameRow);
        nameLine.add(nameWrap, BorderLayout.WEST);
        nameLine.add(rename, BorderLayout.EAST);
        level.setFont(Theme.heavy(30));
        bond.setFont(Theme.bold(14));
        bond.setForeground(new Color(0xD8414E));
        bond.setIcon(Icons.icon(Icons.Kind.HEART, 16, Theme.HEART));
        bond.setHorizontalTextPosition(SwingConstants.LEFT);
        bond.setIconTextGap(6);
        bond.setToolTipText("경험치를 받은 날이 30일이면 100%예요. 쉬어도 줄지 않아요");
        bondPill.setBorder(BorderFactory.createEmptyBorder(4, 14, 6, 14));
        bondPill.add(bond);
        JPanel lv = new JPanel(new BorderLayout());
        lv.add(level, BorderLayout.WEST);
        JPanel pillWrap = new JPanel(new GridBagLayout());
        pillWrap.add(bondPill);
        lv.add(pillWrap, BorderLayout.EAST);
        expText.setFont(Theme.bold(13));
        JPanel exp = new JPanel(new BorderLayout(12, 0));
        exp.add(expText, BorderLayout.WEST);
        JPanel barWrap = new JPanel(new GridBagLayout());
        GridBagConstraints k = new GridBagConstraints();
        k.weightx = 1;
        k.fill = GridBagConstraints.HORIZONTAL;
        barWrap.add(expBar, k);
        exp.add(barWrap, BorderLayout.CENTER);
        JPanel head = new JPanel(new GridLayout(0, 1, 0, 2));
        head.add(nameLine);
        head.add(lv);
        head.add(exp);
        return head;
    }

    /** 큰 펫의 상자 한 변: 무대 폭의 0.62배와 높이의 0.74배 가운데 작은 쪽. */
    static int petSize(int w, int h) {
        return (int) Math.min(w * 0.62, h * 0.74);
    }

    /** 큰 펫이 발을 붙이는 바닥: 무대 높이의 0.9. */
    static int ground(int h) {
        return h * 9 / 10;
    }

    /** 단계를 정해 자세 pose로 그린다(D-50). 상자는 size이고 단계 그림이 그 안에서 자란다(D-124). 움직이지 않는다(t=0, 자세 칸과 성장 단계). */
    static void drawStage(Graphics2D g, PetKind kind, Pose pose, Map<Slot, WearId> wear, int stage, int x, int ground,
            int size) {
        PetRigArt.drawAt(g, kind, stage, pose, wear.values(), 0, 99, x, ground, size); // 멈춘 그림은 자세의 얼굴
    }

    /** 움직임 시각 t(초)로 숨쉬며 상황 표정으로 그린다(design-system.md 11절, D-127). 방, 펫 패널 초상, 캐릭터 창의 큰 펫이다. */
    static void drawStage(Graphics2D g, PetKind kind, Pose pose, Map<Slot, WearId> wear, int stage, int x, int ground,
            int size, double t) {
        drawStage(g, kind, pose, wear, stage, x, ground, size, t, false, null);
    }

    /** 입 talk(talk_o)과 따라보기 gaze(null은 안 봄)도 얹는다. 나의 방의 펫이다(D-127). */
    static void drawStage(Graphics2D g, PetKind kind, Pose pose, Map<Slot, WearId> wear, int stage, int x, int ground,
            int size, double t, boolean talk, PetGaze gaze) {
        boolean look = gaze != null && gaze.on();
        PetRigArt.drawAt(g, kind, stage, pose, wear.values(), t, 99, x, ground, size, PetMood.face(kind, look), talk,
                look ? gaze.x() : 0, look ? gaze.y() : 0);
    }

    /** 큰 펫 그림의 실제 높이(바닥에서 머리 끝까지). 하트와 강조선 자리를 잰다. */
    static int drawnHeight(PetState p, int size) {
        return (int) (size * PetRigArt.heightRatio(p.getKind(), Level.of(p.getExp()).getStage(), p.getPose()));
    }

    /** 방 그림 위 큰 펫. 입혀 보는 장신구(draft)로 그린다. 양옆 화살표는 펫을 바꾼다(D-80). 자세는 아래 자세 칸에서 고른다. */
    private JComponent stage() {
        return new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                int w = getWidth();
                g.clip(new RoundRectangle2D.Double(0, 0, w, getHeight(), Theme.IMAGE_RADIUS, Theme.IMAGE_RADIUS));
                if (Images.ROOM != null) {
                    Images.cover(g, Images.ROOM, 0, 0, w, getHeight(), ROOM_TOP);
                }
                PetState p = pet();
                int ground = ground(getHeight());
                int size = petSize(w, getHeight());
                BufferedImage rug = Images.item(ItemId.RUG);
                if (rug != null) {
                    Images.fitBottom(g, rug, w / 2 - size * 3 / 5, ground - size / 5, size * 6 / 5, size / 4);
                }
                g.setColor(new Color(0x9A, 0x6A, 0x45, 40));
                g.fillOval(w / 2 - size * 3 / 10, ground - size / 22, size * 3 / 5, size / 11);
                drawStage(g, p.getKind(), p.getPose(), draft, Level.of(p.getExp()).getStage(), w / 2, ground, size, breath.t());
                BufferedImage yarn = Images.item(ItemId.YARN_BALL);
                if (yarn != null) {
                    Images.fitBottom(g, yarn, w / 2 - size * 3 / 5, ground - size / 6, size / 5, size / 5);
                }
                int top = ground - drawnHeight(p, size);
                Icons.draw(g, Icons.Kind.HEART, w / 2 - size * 2 / 5, top + size / 8, size / 7, Theme.HEART);
                Icons.draw(g, Icons.Kind.HEART, w / 2 - size * 3 / 10, top + size / 30, size / 10, Theme.HEART);
                Icons.draw(g, Icons.Kind.SPARK, w / 2 + size / 4, top + size / 6, size / 6, Theme.SPARK);
                g.dispose();
            }

            @Override
            public void doLayout() {
                // 프로토타입은 크기가 바뀔 때(componentResized) 같은 자리에 놓는다. 창 없이도 배치되게 배치에서 놓는다.
                prevPet.setBounds(12, (getHeight() - 40) / 2, 40, 40);
                nextPet.setBounds(getWidth() - 52, (getHeight() - 40) / 2, 40, 40);
            }
        };
    }

    /** D-80: 앞이나 다음 펫을 고른다. 입혀 본 장신구가 있으면 먼저 묻는다(D-61). */
    private void stepPet(int delta) {
        if (data.getPets().size() > 1 && confirmLeave()) {
            if (pet().getKind() == data.getActiveKind()) { // 아니면 펫이 둘이라 다른 펫이 벌써 고른 펫이다.
                pets.step(delta);
            }
            chosen();
        }
    }

    /** 자세 칸 하나. 그림 아래에 이름을 늘 적고 고른 자세는 민트 테두리다(D-84). 누르면 바로 바뀐다(D-50). 큰 펫처럼 입혀 보는 장신구로 그린다(D-120). */
    private JComponent poseCard(PetState p, Pose pose) {
        JToggleButton b = new JToggleButton(pose.label(), pose == p.getPose()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                Press.of(this).apply(g); // 눌리는 동안 칸 전체가 준다(design-system.md 11절)
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                int w = getWidth() - 5;
                int h = getHeight() - 6;
                Card.shadow(g, 2, 2, w, h, 16);
                g.setColor(isSelected() ? Theme.MINT_PALE : Theme.CARD_TOP);
                g.fillRoundRect(2, 2, w, h, 16, 16);
                g.setColor(isSelected() ? Theme.MINT : Theme.CARD_EDGE);
                g.setStroke(new BasicStroke(isSelected() ? 2.2f : 1f));
                g.drawRoundRect(2, 2, w, h, 16, 16);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setFont(Theme.bold(12));
                FontMetrics fm = g.getFontMetrics();
                int label = fm.getHeight() + 8;
                int size = Math.min(w - 8, h - label - 6);
                drawStage(g, p.getKind(), pose, draft, 3, 2 + w / 2, h - label, size);
                g.setColor(isSelected() ? Theme.ICON : Theme.INK);
                g.drawString(getText(), 2 + (w - fm.stringWidth(getText())) / 2, h - 4 - fm.getDescent());
                g.dispose();
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setToolTipText(pose.label());
        b.addActionListener(e -> pets.pose(p.getKind(), pose));
        Press.watch(b);
        return b;
    }

    /** 입혀 보는 장신구를 고른 펫이 바뀌면 그 펫의 저장된 것으로 되돌리고, 펫 탭과 자세 칸을 다시 만들고 오른쪽 글을 채운다. */
    void refresh() {
        PetState p = pet();
        if (p.getKind() != draftKind) {
            draftKind = p.getKind();
            draft.clear();
            worn.clear();
        }
        // D-131: 입혀 보지 않은 칸은 저장된 것을 따라간다. 다른 앱이 적용한 것이 입혀 본 것으로 남아 적용이나 물음에 들지 않는다.
        for (Slot s : Slot.values()) {
            if (draft.get(s) == worn.get(s)) {
                draft.put(s, p.getWear().get(s));
            }
        }
        draft.values().removeIf(Objects::isNull);
        worn.clear();
        worn.putAll(p.getWear());
        petTabs.removeAll();
        ButtonGroup g = new ButtonGroup();
        for (PetKind kind : PetKind.values()) {
            PetState q = data.pet(kind);
            if (q == null) {
                continue;
            }
            // D-81: 지은 이름과 레벨. 종류는 레벨 옆에 작게(D-155).
            Pill tab = new Pill(q.getName(), null, 16).small(kind.label()).smallBelow()
                    .picture(PetRigArt.face(kind, Level.of(q.getExp()).getStage(), q.getWear().values()))
                    .second("Lv. " + Level.of(q.getExp()).getLevel());
            tab.setPreferredSize(new Dimension(Math.max(200, tab.getPreferredSize().width), 58));
            tab.setSelected(q == p);
            tab.addActionListener(e -> {
                // D-61: 입혀 본 것이 있으면 묻고, 취소면 고른 펫과 탭을 그대로 둔다.
                if (kind != pet().getKind() && confirmLeave()) {
                    pets.select(kind, PetEvents.Via.CHAR_TAB);
                    chosen();
                } else {
                    refresh();
                }
            });
            g.add(tab);
            petTabs.add(tab);
        }
        petTabs.revalidate();
        prevPet.setEnabled(data.getPets().size() > 1);
        nextPet.setEnabled(data.getPets().size() > 1);
        poses.removeAll();
        for (Pose pose : Pose.values()) {
            poses.add(poseCard(p, pose));
        }
        poses.revalidate();
        Level lv = Level.of(p.getExp());
        fullName = p.getName();
        name.setText(fullName);
        kindTag.setText(p.getKind().label());
        level.setText("Lv. " + lv.getLevel());
        int percent = Bond.percent(data.getBook().rewardHistory(), p.getKind());
        bond.setText("친밀도 " + percent + "%");
        expText.setText(lv.text());
        expBar.set(lv.ratio());
        for (Slot s : Slot.values()) {
            slotButtons[s.ordinal()].setSelected(s == slot);
        }
        wears.removeAll();
        for (WearId w : WearId.values()) {
            if (Wardrobe.slotOf(w) == slot) {
                wears.add(new WearCard(w, p.getKind(), lv.getLevel(), w == draft.get(slot), () -> tryOn(w)));
            }
        }
        for (int i = wears.getComponentCount(); i < 4; i++) {
            wears.add(new JPanel());
        }
        wears.revalidate();
        wears.repaint();
        apply.setEnabled(!draft.equals(p.getWear()));
        stage.repaint();
        stateText.setText("<html>오늘 끝낸 일 <b>" + DailyProgress.of(data.getBook(), data.today()).getDone() + "개</b><br><br>친밀도 <b>"
                + percent + "%</b> (함께한 날 " + Bond.days(data.getBook().rewardHistory(), p.getKind()) + "일)<br><br>누적 경험치 <b>"
                + p.getExp() + "</b></html>");
        String names = p.getWear().values().stream().map(WearId::label).collect(Collectors.joining(", "));
        infoText.setText("<html>종류 <b>" + p.getKind().label() + "</b><br><br>이름 <b>" + Ui.esc(p.getName()) + "</b><br><br>자세 <b>"
                + p.getPose().label() + "</b><br><br>입은 장신구 <b>" + (names.isEmpty() ? "없음" : names) + "</b></html>");
        stages.repaint();
    }
}
