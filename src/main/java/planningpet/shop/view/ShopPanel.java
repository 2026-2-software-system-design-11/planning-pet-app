package planningpet.shop.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;
import javax.swing.BorderFactory;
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
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.PromptEvents.Answer;
import planningpet.app.model.PromptEvents.Prompt;
import planningpet.common.model.Words;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Card;
import planningpet.common.view.CircleButton;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Pill;
import planningpet.common.view.Prompts;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Switch;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.view.RoomView;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.Item;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;
import planningpet.shop.model.ShopEvents;
import planningpet.shop.model.ShopEvents.Action;
import planningpet.shop.model.ShopEvents.Category;
import planningpet.shop.model.ShopEvents.Mode;

/**
 * 나의 방 아래 칸의 상점(D-53, 05 나의 방 "상점 칸"). 왼쪽 메뉴(꾸미기 상점, 보유한 아이템, 미리보기 스위치, 쇼핑백), 가운데 분류 탭과
 * 검색 칸, 카드 줄과 양옆 화살표, 포인트 얻는 법, 오른쪽 미리보기 칸(고른 아이템을 놓은 방, 이름, 가격, 취소와 동작 단추)이다. 단추가
 * 하는 일(사기, 놓기, 되팔기, 취소)은 ShopController에 넘긴다(docs/porting/room.md S7e, S7e2, S7f, S7f2, S7g).
 */
public final class ShopPanel extends Card {
    private static final int WATCH_MS = 500;
    static final List<String> TABS = List.of("전체", "가구", "장식", "장난감", "기타");
    static final List<Icons.Kind> TAB_ICONS = List.of(Icons.Kind.GRID, Icons.Kind.SOFA, Icons.Kind.PLANT, Icons.Kind.BALL,
            Icons.Kind.DOTS);
    /** 상점 칸 맨 아래 글(D-45, 05 나의 방 "상점 칸"). */
    static final String POINT_GUIDE = "포인트 얻는 법: 할 일과 고정 일정 끝내기 +10P(하루 20번까지), 출석 +20P. 끝내면 경험치도 10 올라요";

    /** 구매 확인 창의 제목(05 구매 확인 창, UC-15). */
    static final String BUY = "아이템 사기";

    private final AppData data;
    private final Shop shop;
    private final ShopController controller;
    final JToggleButton shopMode = new JToggleButton("꾸미기 상점", true);
    final JToggleButton ownedMode = new JToggleButton("보유한 아이템");
    /** 미리보기 칸을 켜고 끈다. 위의 두 탭과 모양이 다른 스위치다(D-82). */
    final Switch previewToggle = new Switch("미리보기", Icons.Kind.EYE, true);
    /** 쇼핑백 그림. 왼쪽 메뉴의 남는 높이에 아래로 붙여 그린다. */
    final JComponent bag = new JComponent() {
        @Override
        protected void paintComponent(Graphics graphics) {
            if (Images.SHOP_BAG != null) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                Images.fitBottom(g, Images.SHOP_BAG, 0, 0, getWidth(), getHeight());
                g.dispose();
            }
        }
    };
    final Pill[] tabs = new Pill[TABS.size()];
    /** 아이템 검색 칸. 비었을 때만 흐린 "아이템 검색..."을 그린다(초점이 있어도 그린다, 프로토타입과 같다). */
    final JTextField search = new JTextField() {
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getText().isEmpty()) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(Theme.INK_DIM);
                g.setFont(getFont());
                g.drawString("아이템 검색...", getInsets().left, (getHeight() + g.getFontMetrics().getAscent()) / 2 - 2);
                g.dispose();
            }
        }
    };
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
    final JPanel previewCard;
    final RoomView previewRoom;
    final CircleButton close = new CircleButton(Icons.Kind.CLOSE, 24, "미리보기 닫기", true);
    final JLabel previewName = new JLabel();
    final JLabel previewPrice = new JLabel();
    final JLabel lack = new JLabel(" ");
    final JButton cancel = new JButton("취소");
    /** 구매하기, 방에 놓기, 방에서 치우기 가운데 하나. */
    final JButton action = new JButton("구매하기");
    /** 보유한 아이템에서 고른 가진 아이템을 산 값 그대로 되판다(D-85). "되팔기 +{값}P". */
    final JButton sell = new JButton("되팔기");
    private String category = "전체";
    /** 고른 아이템. 없으면 null이다. */
    private ItemId selected;
    /** 제목과 내용으로 물음 창을 띄우고 고른 단추의 번호를 돌려준다(창을 닫으면 -1). 검사가 바꿔 끼운다. */
    ToIntBiFunction<String, JOptionPane> ask = (title, pane) -> {
        JDialog dialog = AppIcon.dialog(pane, this, title);
        pane.selectInitialValue();
        dialog.setVisible(true);
        dialog.dispose();
        return Arrays.asList(pane.getOptions()).indexOf(pane.getValue());
    };
    /** 떠 있는 구매 확인 창의 타이머. 두 번이 1초 안이다(D-157). */
    Timer watch;
    /** 구매 확인 창을 띄우는 일을 감싼다(짧은 글의 시간 멈춤, D-147). Main이 넣는다. */
    public Consumer<Runnable> hold = Runnable::run;
    /** 다른 앱이 포인트를 줄였거나 먼저 사서 못 산 까닭의 짧은 글을 보일 곳(D-149, D-157). Main이 넣는다. */
    public Consumer<String> onNote = text -> { };
    /** 마우스가 동작 단추 위인가. 검사가 바꿔 끼운다. */
    BooleanSupplier over = () -> !GraphicsEnvironment.isHeadless() && action.getMousePosition() != null;
    /** 동작 단추가 "구매하기"를 보이는 아이템. 다른 앱이 사도 마우스가 나갈 때까지 남는다(S262). */
    private ItemId offered;
    /** 구매 확인 창부터 이 앱이 사는 동안이다. 그때 산 것은 붙잡지 않는다. */
    private boolean buying;
    /** 글을 치고 멈춘 때 검색을 기록한다(docs/data/events-e.md). */
    final Timer searching = once(400, e -> searched());
    /** 앞에 누른 왼쪽 메뉴. */
    private Mode pressed = Mode.SHOP;
    /** 카드 줄 맨 앞 아이템의 차례. */
    private int first;

    public ShopPanel(AppData data, ShopController controller) {
        super(new BorderLayout(Theme.GAP, 0), Theme.CARD_RADIUS);
        this.data = data;
        this.shop = new Shop(data);
        this.controller = controller;
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        previewRoom = new RoomView(data);
        add(menu(), BorderLayout.WEST);
        add(center(), BorderLayout.CENTER);
        previewCard = preview();
        add(previewCard, BorderLayout.EAST);
        data.onChange(this::refresh);
        // 생성자 끝에서 한 번 채운다(PetScreen과 같은 꼴). 앱 창은 화면을 바꿀 때 이 칸을 다시 채우지 않아, 채우지 않으면 첫 데이터 변경까지
        // 미리보기 칸이 고른 것 없이 취소와 구매하기가 켜지고 되팔기가 보였다(docs/porting/room.md S7k 화면 비교).
        refresh();
    }

    /**
     * 왼쪽 메뉴(폭 146): 하나만 눌리는 탭 둘(05 나의 방 입력 항목 6)과 그 아래 미리보기 스위치(입력 항목 7, D-82), 쇼핑백 그림. 탭을 바꾸면
     * 카드 줄이 처음부터 보인다. 고른 탭의 아이콘은 흰색이다.
     */
    private JComponent menu() {
        ButtonGroup modes = new ButtonGroup();
        JPanel col = new JPanel(new GridLayout(0, 1, 0, 8));
        for (JToggleButton b : List.of(shopMode, ownedMode)) {
            Icons.Kind k = b == shopMode ? Icons.Kind.CART : Icons.Kind.BOX;
            b.setFont(Theme.bold(13));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setIconTextGap(8);
            b.setBorder(BorderFactory.createEmptyBorder(9, 14, 11, 12));
            b.addChangeListener(e -> b.setIcon(Icons.icon(k, 20, b.isSelected() ? Theme.ON_PRIMARY : Theme.ICON)));
            b.setIcon(Icons.icon(k, 20, b.isSelected() ? Theme.ON_PRIMARY : Theme.ICON));
            b.addActionListener(e -> {
                boolean changed = pressed != mode();
                pressed = mode();
                first = 0;
                refresh();
                if (changed) {
                    viewed(Action.MODE, mode());
                }
            });
            modes.add(b);
            col.add(b);
        }
        col.add(previewToggle);
        previewToggle.addActionListener(e -> previewToggled());
        bag.setPreferredSize(new Dimension(130, 40));
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.add(col, BorderLayout.NORTH);
        left.add(bag, BorderLayout.CENTER);
        left.setPreferredSize(new Dimension(146, 0));
        return left;
    }

    /**
     * 가운데: 위에 분류 탭과 검색 칸, 아래에 카드 줄과 양옆 화살표, 맨 아래 포인트 얻는 법. 화살표는 한 줄만큼 넘긴다(05 나의 방 10번).
     */
    private JComponent center() {
        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.add(tabRow(), BorderLayout.CENTER);
        top.add(searchBox(), BorderLayout.EAST);
        prev.addActionListener(e -> {
            page(Action.PREV, Math.max(0, first - perPage()));
        });
        next.addActionListener(e -> {
            page(Action.NEXT, first + perPage());
        });
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(prev, BorderLayout.WEST);
        row.add(cards, BorderLayout.CENTER);
        row.add(next, BorderLayout.EAST);
        JLabel guide = guide();
        JPanel c = new JPanel(new BorderLayout(0, 6)) {
            @Override
            public void doLayout() {
                guide.setSize(getWidth(), guide.getHeight()); // 새 폭의 줄 수로 높이를 재고 놓는다.
                super.doLayout();
            }
        };
        c.add(top, BorderLayout.NORTH);
        c.add(row, BorderLayout.CENTER);
        c.add(guide, BorderLayout.SOUTH);
        return c;
    }

    /**
     * 포인트 얻는 법(11, 안내 아이콘). 한 줄에 다 들어가지 않으면 "끝내면 경험치도..."를, 첫 문장도 안 들어가면 "출석 +20P."부터 둘째 줄로
     * 내려(D-155) D-45 문장을 다 보인다.
     */
    private JLabel guide() {
        JLabel guide = new JLabel(POINT_GUIDE, Icons.icon(Icons.Kind.INFO, 14, Theme.ICON), SwingConstants.LEFT) {
            @Override
            public void setBounds(int x, int y, int w, int h) {
                super.setBounds(x, y, w, h);
                int cut = POINT_GUIDE.indexOf(". ") + 1;
                if (need(POINT_GUIDE.substring(0, cut)) > w) {
                    cut = POINT_GUIDE.indexOf("까지), ") + 4;
                }
                String text = w >= need(POINT_GUIDE) ? POINT_GUIDE : "<html>" + Ui.esc(POINT_GUIDE.substring(0, cut)) + "<br>"
                        + Ui.esc(POINT_GUIDE.substring(cut + 1)) + "</html>";
                if (!text.equals(getText())) {
                    setText(text);
                }
            }

            /** 아이콘 뒤 한 줄에 line을 보이는 폭. */
            private int need(String line) {
                return getFontMetrics(getFont()).stringWidth(line) + 14 + 5;
            }
        };
        guide.setFont(Theme.regular(11));
        guide.setForeground(Theme.INK_SUB);
        guide.setIconTextGap(5);
        guide.setToolTipText(POINT_GUIDE);
        return guide;
    }

    /** 분류 탭 다섯(05 나의 방 8번). 처음은 전체이고 바꾸면 카드 줄이 처음부터 보인다. */
    private JPanel tabRow() {
        JPanel tabRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0)) {
            @Override
            public void doLayout() {
                // 다섯 탭이 한 줄에 안 들어가면(최소 창) 다섯 모두 아이콘을 빼고 글자만 둔다.
                for (Pill p : tabs) {
                    p.pad(p.fullPad());
                    p.showIcon(true);
                }
                boolean icons = tabsWidth() <= getWidth();
                for (Pill p : tabs) {
                    p.showIcon(icons);
                }
                int over = icons ? 0 : tabsWidth() - getWidth();
                ((FlowLayout) getLayout()).setHgap(over > 0 ? 3 : 5);
                if (over > 0) {
                    // 글자만으로도 안 들어가면 사이를 3으로 하고 양옆 여백의 합을 12까지 똑같이 줄인다(D-155).
                    int cut = (Math.max(0, over + 3 - 2 * TABS.size()) + TABS.size() - 1) / TABS.size();
                    for (Pill p : tabs) {
                        p.pad(Math.max(12, (p.fullPad() - cut) / 2 * 2));
                    }
                }
                super.doLayout();
            }

            /** 다섯 탭의 알맞은 폭에 앞의 5와 사이 5 넷을 더한 값. 이 폭이면 한 줄에 다 들어간다. */
            private int tabsWidth() {
                int need = 0;
                for (Pill p : tabs) {
                    need += p.getPreferredSize().width + 5;
                }
                return need;
            }
        };
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < TABS.size(); i++) {
            String name = TABS.get(i);
            Pill p = new Pill(name, TAB_ICONS.get(i), 12);
            p.setSelected(i == 0);
            p.addActionListener(e -> {
                boolean changed = !category.equals(name);
                category = name;
                first = 0;
                refresh();
                if (changed) {
                    viewed(Action.CATEGORY, category());
                }
            });
            group.add(p);
            tabs[i] = p;
            tabRow.add(p);
        }
        return tabRow;
    }

    /** 돋보기가 앞에 있는 검색 칸(05 나의 방 9번). 폭은 상점 칸 폭의 8분의 1을 110에서 170 사이로, 높이 34다. 바꾸면 처음부터 보인다. */
    private JPanel searchBox() {
        search.setFont(Theme.font(13));
        search.setColumns(10);
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.CARD_EDGE, 1, true),
                BorderFactory.createEmptyBorder(6, 30, 6, 10)));
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void changed() {
                first = 0;
                refresh();
                searching.restart();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                changed();
            }
        });
        JLabel glass = new JLabel(Icons.icon(Icons.Kind.SEARCH, 16, Theme.INK_SUB));
        JPanel box = new JPanel(null) {
            @Override
            public void doLayout() {
                search.setBounds(0, 0, getWidth(), getHeight());
                glass.setBounds(9, (getHeight() - 16) / 2, 16, 16);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(Math.max(110, Math.min(170, ShopPanel.this.getWidth() / 8)), 34);
            }
        };
        box.add(glass);
        box.add(search);
        box.setComponentZOrder(glass, 0);
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.add(box);
        return wrap;
    }

    private void previewToggled() {
        refresh();
        data.usage().record(() -> ShopEvents.previewToggled(previewToggle.isSelected()));
    }

    private void page(Action action, int to) {
        int was = first;
        first = to;
        refresh();
        if (first != was) {
            viewed(action, null);
        }
    }

    private Mode mode() {
        return ownedMode.isSelected() ? Mode.OWNED : Mode.SHOP;
    }

    private Category category() {
        return Category.values()[TABS.indexOf(category)];
    }

    private void viewed(Action action, Enum<?> value) {
        data.usage().record(() -> ShopEvents.viewChanged(action, value,
                (int) Arrays.stream(cards.getComponents()).filter(c -> c instanceof ShopCard).count()));
    }

    private void searched() {
        if (!search.getText().isBlank()) {
            data.usage().record(() -> ShopEvents.searched(search.getText().length(),
                    shop.find(category, search.getText(), ownedMode.isSelected()).size(), mode()));
        }
    }

    /** 카드 줄에 들어가는 카드 수. 적어도 둘이고, 아직 배치 전이면 여섯이다. */
    int perPage() {
        int w = cards.getWidth() > 0 ? cards.getWidth() : 6 * (ShopCard.W + 10);
        return Math.max(2, (w + 10) / (ShopCard.W + 10));
    }

    /**
     * 오른쪽 미리보기 칸(폭 206, 모서리 16): 머리(제목과 닫기), 고른 아이템을 놓은 방, 이름과 가격, 취소와 동작 단추, 그 아래 모자란
     * 포인트나 되팔기 단추.
     */
    private JPanel preview() {
        Card c = new Card(new BorderLayout(0, 6), 16);
        c.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        JLabel title = new JLabel("미리보기", Icons.icon(Icons.Kind.ROOM, 16, Theme.ICON), SwingConstants.LEFT);
        title.setFont(Theme.bold(14));
        title.setIconTextGap(6);
        close.addActionListener(e -> {
            previewToggle.setSelected(false);
            previewToggled();
        });
        JPanel head = new JPanel(new BorderLayout());
        head.add(title, BorderLayout.WEST);
        head.add(close, BorderLayout.EAST);
        c.add(head, BorderLayout.NORTH);
        c.add(previewRoom, BorderLayout.CENTER);
        previewName.setFont(Theme.bold(14));
        previewPrice.setFont(Theme.heavy(14));
        previewPrice.setIconTextGap(4);
        JPanel line = new JPanel(new BorderLayout());
        line.add(previewName, BorderLayout.WEST);
        line.add(previewPrice, BorderLayout.EAST);
        for (JButton b : List.of(cancel, action)) {
            b.setFont(Theme.bold(13));
            b.setBorder(BorderFactory.createEmptyBorder(8, 8, 10, 8));
        }
        cancel.addActionListener(e -> {
            selected = null;
            refresh();
        });
        action.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        action.setIconTextGap(5);
        action.addActionListener(e -> act());
        action.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                release();
            }
        });
        sell.setFont(Theme.bold(12));
        sell.setBorder(BorderFactory.createEmptyBorder(5, 8, 7, 8));
        sell.addActionListener(e -> sellSelected());
        // 동작 단추는 가장 긴 글과 아이콘이 다 들고 취소가 남는 폭이다. 글이 바뀌어도 단추가 움직이지 않는다(D-155).
        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0)) {
            @Override
            public void doLayout() {
                Insets in = action.getInsets();
                int w = in.left + 16 + action.getIconTextGap() + action.getFontMetrics(action.getFont()).stringWidth("방에서 치우기")
                        + in.right;
                cancel.setBounds(0, 0, getWidth() - 8 - w, getHeight());
                action.setBounds(getWidth() - w, 0, w, getHeight());
            }
        };
        buttons.add(cancel);
        buttons.add(action);
        lack.setFont(Theme.bold(12));
        lack.setForeground(Theme.SUNDAY);
        lack.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel under = new JPanel(new BorderLayout());
        under.add(lack, BorderLayout.NORTH);
        under.add(sell, BorderLayout.SOUTH);
        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.add(line, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.CENTER);
        bottom.add(under, BorderLayout.SOUTH);
        c.add(bottom, BorderLayout.SOUTH);
        c.setPreferredSize(new Dimension(206, 0));
        return c;
    }

    /**
     * 고른다. 이미 고른 카드를 다시 누르면 고르기를 푼다(05 나의 방 10번). 고르면 꺼 둔 미리보기 칸이 다시 켜진다(05 입력 항목 7).
     * 분류, 검색어, 왼쪽 메뉴를 바꿔 고른 아이템이 카드 줄에서 빠져도 고르기는 남는다(프로토타입과 같다. 05, 06이 정하지 않음, 페르소나
     * 투표 전 잠정, README.md 나의 방 절 O5).
     */
    void select(ItemId item) {
        selected = item == null || item == selected ? null : item;
        if (selected != null) {
            previewToggle.setSelected(true);
            if (searching.isRunning()) {
                searching.stop();
                searched();
            }
            data.usage().record(() -> ShopEvents.selected(data, item(selected), category(), !search.getText().isBlank(), mode()));
        }
        refresh();
    }

    /** 동작 단추(05 나의 방 입력 항목 12): 가진 아이템이면 놓거나 치우고, 아니면 구매 확인 창에서 구매하기(1)를 골랐을 때만 산다(D-85). 모자라거나 이미 샀으면 까닭을 보인다(D-149, D-157). */
    private void act() {
        if (selected == null) {
            return;
        }
        if (data.getOwnedItems().contains(selected)) {
            if (selected == offered) { // 붙잡은 "구매하기"를 눌렀다(S262).
                onNote.accept(Shop.boughtText(selected));
                release();
            } else {
                controller.toggle(selected);
            }
        } else {
            buying = true;
            try {
                buy();
            } finally {
                buying = false;
            }
        }
    }

    private void buy() {
        int[] answer = new int[1];
        AppData opened = data.copy();
        JOptionPane pane = buyPane(item(selected), data.getPoints());
        ItemId wanted = selected;
        hold.accept(() -> answer[0] = Prompts.ask(data, Prompt.BUY, wanted, null,
                () -> watched(pane, follow(pane, item(wanted), opened)), Answer.CANCEL, Answer.YES));
        if (answer[0] == 1) {
            BuyResult result = controller.buy(selected);
            String why = result == null ? null : switch (result.outcome()) {
                case BOUGHT, NOT_SAVED -> null;
                case NOT_ENOUGH -> Shop.spentText(opened, data);
                case ALREADY_OWNED -> Shop.boughtText(selected);
            };
            if (why != null) {
                onNote.accept(why);
            }
        }
    }

    /**
     * 구매 확인 창의 내용(05 구매 확인 창, D-85): "{아이템}{을/를} {값}P에 살까요? 남는 포인트 {남는}P"와 취소, 구매하기. 처음 단추는
     * 구매하기다(프로토타입 Ask와 같다. 05는 처음 단추를 적지 않았다).
     */
    static JOptionPane buyPane(Item item, int points) {
        String[] options = {"취소", "구매하기"};
        return new JOptionPane(question(item, points), JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options, options[1]);
    }

    private static String question(Item item, int points) {
        String name = item.id().label();
        return name + Words.josa(name, "을", "를") + " " + item.price() + "P에 살까요? 남는 포인트 " + (points - item.price()) + "P";
    }

    /** 확인 창이 답할 때까지만 0.5초마다 최신 값을 읽고 tick을 부른다(D-157). 고른 단추의 번호를 돌려준다. */
    private int watched(JOptionPane pane, Runnable tick) {
        watch = new Timer(WATCH_MS, e -> {
            controller.latest();
            tick.run();
        });
        watch.start();
        try {
            return ask.applyAsInt(BUY, pane);
        } finally {
            watch.stop();
        }
    }

    /** 확인 창의 글과 구매하기를 지금 포인트에 맞춘다(S261, S279). opened는 창을 띄울 때의 값이다. 다른 앱이 그 아이템을 샀으면 그대로 둔다. */
    private Runnable follow(JOptionPane pane, Item item, AppData opened) {
        JLabel line = part(pane, JLabel.class, l -> question(item, opened.getPoints()).equals(l.getText()));
        JButton buy = part(pane, JButton.class, b -> "구매하기".equals(b.getText()));
        return () -> {
            int left = data.getPoints() - item.price();
            String text = left >= 0 ? question(item, data.getPoints()) : -left + "P 모자라요. " + Shop.spentText(opened, data);
            if (!data.getOwnedItems().contains(item.id()) && !text.equals(line.getText())) {
                line.setText(text);
                buy.setEnabled(left >= 0);
                fit(SwingUtilities.getWindowAncestor(pane));
            }
        };
    }

    private static <T extends Component> T part(Container in, Class<T> type, Predicate<T> is) {
        for (Component c : in.getComponents()) {
            T found = type.isInstance(c) && is.test(type.cast(c)) ? type.cast(c) : c instanceof Container k ? part(k, type, is) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** 바뀐 글에 맞춘다. 가운데를 두어 단추가 제자리다. */
    private static void fit(Window w) {
        if (w != null) {
            int middle = w.getX() + w.getWidth() / 2;
            w.pack();
            w.setLocation(middle - w.getWidth() / 2, w.getY());
        }
    }

    /**
     * 되팔기(05 나의 방 입력 항목 13, D-85): 고른 가진 아이템을 산 값 그대로 되팔고 고르기를 푼다. 다른 앱이 먼저 되팔아 바뀐 것이 없으면 고른
     * 채 둔다(프로토타입과 같다). 저장에 실패했을 때의 고르기는 정하지 않아 푼 채 둔다(README.md 나의 방 절 O4).
     */
    private void sellSelected() {
        ItemId item = selected;
        if (item == null || !data.getOwnedItems().contains(item)) {
            return;
        }
        selected = null;
        Change<Integer> sold = controller.sell(item);
        if (!sold.failed() && !sold.changed()) {
            selected = item;
        }
        refresh();
    }

    /** 아이템 하나. 07의 Shop에 하나를 찾는 함수가 없어 전체 목록에서 찾는다(docs/porting/room.md S7f2). 없으면 null이다. */
    Item item(ItemId id) {
        return shop.find("전체", "", false).stream().filter(i -> i.id() == id).findFirst().orElse(null);
    }

    private static Timer once(int ms, ActionListener act) {
        Timer t = new Timer(ms, act);
        t.setRepeats(false);
        return t;
    }

    /** 지금 데이터로 다시 채운다. 데이터가 바뀔 때도 부른다. */
    public void refresh() {
        refill();
        refreshPreview();
    }

    /** 카드 줄을 지금 분류, 검색, 쪽으로 다시 채운다. */
    private void refill() {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(TABS.get(i).equals(category));
        }
        List<Item> list = shop.find(category, search.getText(), ownedMode.isSelected());
        int per = perPage();
        // 되팔아 목록이 줄어 이 쪽이 목록 밖이면 마지막 쪽으로 간다. 목록이 비면 처음 쪽이다.
        if (first >= list.size()) {
            first = Math.max(0, (list.size() - 1) / per * per);
        }
        cards.removeAll();
        cards.setLayout(new GridLayout(1, per, 10, 0));
        for (Item item : list.subList(first, Math.min(list.size(), first + per))) {
            ShopCard card = new ShopCard(item, data.getOwnedItems().contains(item.id()),
                    data.getPlacedItems().contains(item.id()));
            card.setSelected(item.id() == selected);
            card.addActionListener(e -> select(item.id()));
            cards.add(card);
        }
        if (list.isEmpty()) {
            showEmpty(ownedMode.isSelected() && data.getOwnedItems().isEmpty()
                    ? "아직 가진 아이템이 없어요. 상점에서 사면 바로 방에 놓여요." : "맞는 아이템이 없어요.");
        }
        // 마지막 쪽의 남는 자리를 빈 칸으로 채워 카드 폭을 다른 쪽과 같게 둔다. 빈 칸은 투명하다. 프로토타입은 다시 그릴 때마다 Theme.clear가
        // 돌았고, 본 구현의 화살표, 탭, 메뉴는 이 칸만 다시 채워 불투명한 판이 남았다(docs/porting/room.md S7k 화면 비교).
        for (int i = cards.getComponentCount(); i < per && !list.isEmpty(); i++) {
            JPanel gap = new JPanel();
            gap.setOpaque(false);
            cards.add(gap);
        }
        prev.setEnabled(first > 0);
        next.setEnabled(first + per < list.size());
        cards.revalidate();
        cards.repaint();
    }

    /** 미리보기 칸을 스위치, 고른 아이템, 포인트, 보유와 배치, 왼쪽 메뉴대로 다시 채운다(05 나의 방 "상점 칸", D-85). */
    private void refreshPreview() {
        previewCard.setVisible(previewToggle.isSelected());
        previewRoom.setPreviewItem(selected);
        Item item = item(selected);
        boolean owned = item != null && data.getOwnedItems().contains(selected);
        previewName.setText(item == null ? "아이템을 골라 보세요" : selected.label());
        previewName.setForeground(item == null ? Theme.INK_SUB : Theme.INK);
        previewPrice.setText(item == null ? "" : owned ? "보유 중" : item.price() + "P");
        previewPrice.setIcon(item == null || owned ? null : Icons.icon(Icons.Kind.COIN, 16, Theme.COIN));
        int lackBy = item == null || owned ? 0 : item.price() - data.getPoints();
        if (!owned || selected != offered || buying || !over.getAsBoolean()) {
            offered = owned ? null : selected;
            action.setText(!owned ? "구매하기" : data.getPlacedItems().contains(selected) ? "방에서 치우기" : "방에 놓기");
            action.setIcon(Icons.icon(owned ? Icons.Kind.ROOM : Icons.Kind.CART, 16, Theme.ON_PRIMARY));
            action.setEnabled(item != null && lackBy <= 0);
        }
        cancel.setEnabled(item != null);
        lack.setText(lackBy > 0 ? lackBy + "P 모자라요" : " ");
        // D-85: 되팔기는 보유한 아이템에서 고른 가진 아이템에만 보이고, 그때 모자란 포인트 자리는 숨는다.
        boolean canSell = owned && ownedMode.isSelected();
        sell.setVisible(canSell);
        sell.setText(canSell ? "되팔기 +" + item.price() + "P" : "되팔기");
        lack.setVisible(!canSell);
    }

    /** 붙잡은 동작 단추를 놓는다(S262). */
    private void release() {
        offered = null;
        refreshPreview();
    }

    /** 카드 자리에 가운데 맞춘 안내 글 하나를 둔다(13, {@code INK_SUB}). 맞는 아이템이 없을 때와 가진 아이템이 없을 때 쓴다. */
    private void showEmpty(String text) {
        JLabel empty = new JLabel(text, SwingConstants.CENTER);
        empty.setFont(Theme.font(13));
        empty.setForeground(Theme.INK_SUB);
        cards.setLayout(new BorderLayout());
        cards.add(empty);
    }
}
