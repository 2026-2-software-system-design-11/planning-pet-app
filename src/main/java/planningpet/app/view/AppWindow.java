package planningpet.app.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.controller.AppController;
import planningpet.app.controller.CloseAction;
import planningpet.app.model.AppData;
import planningpet.app.model.RunEvents;
import planningpet.app.model.WindowEvents;
import planningpet.app.model.WindowEvents.Key;
import planningpet.app.model.WindowEvents.Via;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Backdrop;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Motion;
import planningpet.common.view.NavRail;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.StatCard;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.view.PetArt;
import planningpet.reward.controller.RewardController;

/**
 * 앱의 창(05 창 구조): 2030 바쁜 사용자를 위한 클린 워크스페이스 틀.
 * 왼쪽 슬림 사이드바(브랜드, 메뉴, 단축키 안내), 오른쪽 본문 판(컴팩트 헤더 + 화면)과 전역 단축키(Cmd/Ctrl+K, N, 1~5)를 제공한다.
 */
public final class AppWindow {
    /** 05 창 구조의 창 제목. */
    public static final String TITLE = "플래닝펫 (Planning Pet)";
    /** 05 그 밖의 창과 알림의 저장 실패 창 제목. */
    static final String SAVE_FAILED = "저장하지 못했어요";
    private static final String COMMON = "공통";
    /** 사이드바 폭. */
    public static final int SIDEBAR_WIDTH = 176;
    /** 기본 창 크기. */
    public static final int DEFAULT_WIDTH = 1120;
    public static final int DEFAULT_HEIGHT = 720;
    /** 메뉴와 화면 머리의 아이콘(디자인 시스템 9절). 표에 없는 이름은 발자국이다. */
    private static final Map<String, Icons.Kind> ICONS = Map.of("홈", Icons.Kind.HOME, "일정관리", Icons.Kind.CALENDAR,
            "나의 방", Icons.Kind.ROOM, "통계", Icons.Kind.CHART, "설정", Icons.Kind.GEAR);
    private final AppData data;
    private final AppController app;
    private final NavRail nav;
    private final Card navWrap = new Card(new BorderLayout(), Theme.CARD_RADIUS + 2).filled(Theme.SIDE);
    private final Backdrop root = new Backdrop(new BorderLayout(Theme.GAP, 0), navWrap);
    private final Card main = new Card(new BorderLayout(0, 10), Theme.CARD_RADIUS + 2).filled(Theme.PANEL);
    private final JPanel center = new JPanel(new CardLayout());
    /** 화면마다 다른 머리(아이콘, 제목, 부제). 화면과 함께 바뀐다. */
    private final JPanel heads = new JPanel(new CardLayout());
    /** 화면 머리 오른쪽 카드(D-47). 화면과 함께 바뀐다. */
    private final JPanel rights = new JPanel(new CardLayout());
    final StatCard.Value streak = new StatCard.Value();
    final StatCard.Value points = new StatCard.Value();
    final JButton attend = new JButton();
    private final List<Runnable> views = new ArrayList<>();
    private final List<String> screenNames = new ArrayList<>();
    private final ButtonGroup navGroup = new ButtonGroup();
    /** 화면 머리 오른쪽에 자기 카드를 둔 화면의 이름(D-47). */
    private final Set<String> ownRight = new HashSet<>();
    /** 화면 이름마다 창 바탕의 덧그림과 메뉴로 그 화면을 고를 때 부를 일. */
    private final Map<String, BufferedImage> arts = new HashMap<>();
    private final Map<String, Runnable> onShow = new HashMap<>();
    /** "설정" 바로 아래의 둘러보기 끝내기(D-153). 화면이 아니라 메뉴 판 nav에 넣지 않는다. */
    final JButton tourEnd = new JButton("둘러보기 끝내기");
    /** 둘러보는 중인지와 둘러보기 끝내기를 누를 때 부를 일. Main.open이 채운다. */
    public BooleanSupplier touring = () -> false;
    public Runnable onTourEnd = () -> { };
    /** Cmd/Ctrl+K(빠른 추가 초점), Cmd/Ctrl+N(새 일정) 전역 단축키 연결. Main.open이 채운다. */
    public Runnable onQuickFocus = () -> { };
    public Runnable onNewTask = () -> { };
    /** 마우스를 마지막으로 쓴 뒤의 초. 쓴 적이 없으면 null이다. Main.open이 채운다. */
    public Supplier<Long> idle = () -> null;
    private String current = "";
    /** 화면에 뜬 적이 있는가. */
    private boolean opened;
    private final Motion motion;

    /** 타이머 없는 Motion으로 만든다. 창을 띄우지 않는 검사가 쓴다. */
    public AppWindow(AppData data, AppController app) {
        this(data, app, new Motion(System::nanoTime, data.isReduceMotion()));
    }

    /** 앞에 잰 창 내용의 크기. 잰 적이 없으면 null이다. */
    private Dimension seen;

    /** motion은 앱에 하나인 움직임 시계다(Main은 Motion.swing). 데이터 변경 알림마다 설정 "움직임 줄이기"를 넘긴다(D-122). */
    public AppWindow(AppData data, AppController app, Motion motion) {
        this.data = data;
        this.app = app;
        this.motion = motion;
        nav = new NavRail(motion);
        RewardController reward = new RewardController(data, app);
        navWrap.setBorder(BorderFactory.createEmptyBorder(16, 10, 12, 10));
        navWrap.add(logo(), BorderLayout.NORTH);
        JPanel navTop = new JPanel(new BorderLayout());
        navTop.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        navTop.add(nav, BorderLayout.NORTH);
        JPanel below = new JPanel(new BorderLayout());
        below.add(tourRail(), BorderLayout.NORTH);
        navTop.add(below, BorderLayout.CENTER);
        navWrap.add(navTop, BorderLayout.CENTER);
        navWrap.add(shortcutGuide(), BorderLayout.SOUTH);
        navWrap.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));
        root.add(navWrap, BorderLayout.WEST);
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));
        main.add(topRow(), BorderLayout.NORTH);
        main.add(center, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        root.setPreferredSize(new Dimension(DEFAULT_WIDTH, DEFAULT_HEIGHT));
        attend.addActionListener(e -> reward.attend(WindowEvents.Screen.of(current)));
        installShortcuts();
        Timer settled = new Timer(500, e -> resized());
        settled.setRepeats(false);
        root.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                settled.restart();
            }
        });
        root.addHierarchyListener(e -> {
            if (root.isShowing()) {
                first();
            }
        });
        watch(this::refresh);
    }

    /** 2030 바쁜 사용자를 위한 전역 키보드 단축키(Cmd/Ctrl+K 빠른 추가, Cmd/Ctrl+N 새 일정, Cmd/Ctrl+1~5 화면 이동). */
    private void installShortcuts() {
        int mask = menuShortcutMask();
        var im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        var am = root.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_K, mask), "quick-add");
        am.put("quick-add", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                used(Key.K);
                if (screenNames.contains("홈")) {
                    selectNav("홈", Via.SHORTCUT);
                }
                onQuickFocus.run();
            }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, mask), "new-task");
        am.put("new-task", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                used(Key.N);
                onNewTask.run();
            }
        });
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            String key = "nav-" + (i + 1);
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, mask), key);
            am.put(key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (idx < screenNames.size()) {
                        used(Key.values()[Key.NAV_1.ordinal() + idx]);
                        selectNav(screenNames.get(idx), Via.SHORTCUT);
                    }
                }
            });
        }
    }

    private static int menuShortcutMask() {
        try {
            return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        } catch (java.awt.HeadlessException e) {
            return KeyEvent.CTRL_DOWN_MASK;
        }
    }

    private void selectNav(String name, Via via) {
        onShow.getOrDefault(name, () -> { }).run();
        show(name, via);
    }

    /** 사람이 via로 고른 화면을 보이고 기록한다. */
    void show(String name, Via via) {
        String before = current;
        show(name);
        data.usage().record(() -> WindowEvents.screenViewed(name, before, via, app.quickTyped()));
    }

    /** 이 창이 처음 화면에 떴다. */
    private void first() {
        if (!opened) {
            opened = true;
            Window frame = SwingUtilities.getWindowAncestor(root);
            if (frame != null) {
                frame.addWindowFocusListener(new FocusLog(data, app, this::current, () -> idle.get()));
            }
            data.usage().record(() -> WindowEvents.screenViewed(current, null, Via.INITIAL, app.quickTyped()));
        }
    }

    private void used(Key key) {
        data.usage().record(() -> WindowEvents.shortcutUsed(key, current));
    }

    /** 크기가 바뀐 뒤 멈추면 기록한다. 처음 자리를 잡은 크기와 그대로인 크기는 아니다(docs/data/events-f.md). */
    void resized() {
        Dimension now = root.getSize();
        if (seen != null && !now.equals(seen)) {
            data.usage().record(() -> WindowEvents.resized(now.width, now.height));
        }
        seen = now;
    }

    /** 창 내용(창 바탕). */
    public JComponent root() {
        return root;
    }

    /** 데이터 변경 알림과 다시 그리기 신호를 함께 받는다. */
    public void watch(Runnable refresh) {
        data.onChange(refresh);
        views.add(refresh);
    }

    /** 화면 전환이나 주 옮기기처럼 model을 바꾸지 않을 때 화면을 다시 그린다(D-46). */
    public void redraw() {
        views.forEach(Runnable::run);
    }

    /** 앱의 움직임 시계. 움직이는 부품이 받는다. */
    public Motion motion() {
        return motion;
    }

    /** 지금 보이는 화면의 이름. */
    public String current() {
        return current;
    }

    /** 메뉴 단추와 화면을 함께 넣는다. 화면 위에 아이콘, 제목, 부제를 둔다(D-33). 처음 넣은 화면을 고른다. */
    public void addScreen(String name, String subtitle, JComponent screen) {
        addScreen(name, subtitle, screen, null);
    }

    /** right가 있으면 화면 머리 오른쪽에 공통 카드(연속 접속, 출석, 보유 포인트) 대신 그것을 둔다(D-47). */
    public void addScreen(String name, String subtitle, JComponent screen, JComponent right) {
        screenNames.add(name);
        int index = screenNames.size();
        Icons.Kind kind = ICONS.getOrDefault(name, Icons.Kind.PAW);
        JToggleButton b = new JToggleButton(name);
        menuRow(b, kind);
        if (index <= 5) {
            b.setToolTipText(name + " (단축키 " + Ui.shortcutPrefix() + index + ")");
        }
        navGroup.add(b);
        nav.add(b);
        JLabel icon = new JLabel(Icons.icon(kind, 28, Theme.ICON));
        JLabel title = new JLabel(name);
        title.setFont(Theme.heavy(22));
        JLabel sub = new JLabel(subtitle, SwingConstants.LEFT) {
            @Override
            public void setBounds(int x, int y, int w, int h) {
                super.setBounds(x, y, w, h);
                boolean full = w >= getFontMetrics(Theme.font(13)).stringWidth(subtitle);
                boolean one = full || w >= getFontMetrics(Theme.font(12)).stringWidth(subtitle);
                String text = one ? subtitle : twoLines(subtitle);
                if (!text.equals(getText()) || (full ? 13 : 12) != getFont().getSize()) {
                    setFont(Theme.font(full ? 13 : 12));
                    setText(text);
                }
            }
        };
        sub.setFont(Theme.font(13));
        sub.setForeground(Theme.INK_SUB);
        JPanel words = new JPanel(new BorderLayout(0, 2));
        words.add(title, BorderLayout.NORTH);
        words.add(sub, BorderLayout.SOUTH);
        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 0));
        head.add(icon, BorderLayout.WEST);
        head.add(words, BorderLayout.CENTER);
        heads.add(head, name);
        if (right != null) {
            JPanel r = new JPanel(new BorderLayout());
            r.add(right, BorderLayout.EAST);
            rights.add(r, name);
            ownRight.add(name);
        }
        center.add(screen, name);
        b.addActionListener(e -> selectNav(name, Via.MENU));
        if (navGroup.getButtonCount() == 1) {
            b.setSelected(true);
            nav.select(b);
            current = name;
        }
    }

    /** 메뉴 한 줄의 모양. */
    private static void menuRow(AbstractButton b, Icons.Kind kind) {
        b.putClientProperty(RoundButtonUI.NAV, Boolean.TRUE);
        b.setFont(Theme.font(15)); // 고르면 NavRail이 Bold로 바꾼다(D-122)
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIcon(Icons.icon(kind, 19, Theme.ICON));
        b.setDisabledIcon(Icons.icon(kind, 19, Theme.INK_DIM));
        b.setIconTextGap(10);
        b.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 10));
    }

    /** 둘러보기 끝내기 한 줄. 고르는 메뉴가 없는 판이라 마우스를 올린 모양만 그린다. */
    private NavRail tourRail() {
        NavRail rail = new NavRail(motion);
        rail.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0)); // 메뉴 사이와 같다
        menuRow(tourEnd, ICONS.getOrDefault(tourEnd.getText(), Icons.Kind.PAW));
        tourEnd.addActionListener(e -> onTourEnd.run());
        rail.add(tourEnd);
        rail.setVisible(false); // refresh가 둘러보는 중인지 보고 보인다
        return rail;
    }

    /** 그 화면일 때 창 바탕의 사이드바 아래에 art를 그린다. */
    public void backdrop(String name, BufferedImage art) {
        arts.put(name, art);
        root.art(arts.get(current));
    }

    /** 메뉴 단추로 그 화면을 고를 때마다 shown을 부른다. 이미 보이는 화면을 다시 눌러도 부른다. */
    public void onShow(String name, Runnable shown) {
        onShow.put(name, shown);
    }

    /** 그 화면과 화면 머리, 오른쪽 카드를 보이고 그 메뉴만 고른다. model을 바꾸지 않아 알림 없이 다시 그린다(D-46). */
    public void show(String name) {
        current = name;
        root.art(arts.get(name));
        flip(center, name);
        flip(heads, name);
        flip(rights, ownRight.contains(name) ? name : COMMON);
        for (Component c : nav.getComponents()) {
            JToggleButton b = (JToggleButton) c;
            b.setSelected(b.getText().equals(name));
            if (b.getText().equals(name)) {
                nav.select(b);
            }
        }
        redraw();
    }

    private static void flip(JPanel cards, String name) {
        ((CardLayout) cards.getLayout()).show(cards, name);
    }

    /** 사이드바 상단 컴팩트 브랜드 헤더: 작은 원형 펫 엠블럼 + 깔끔한 워드마크. */
    private JPanel logo() {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(2, 4, 14, 4)));
        JComponent face = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int s = Math.min(getWidth(), getHeight());
                g.setColor(Theme.MINT_PALE);
                g.fillRoundRect(0, (getHeight() - s) / 2, s, s, 10, 10);
                g.setColor(Theme.MINT_LINE);
                g.drawRoundRect(0, (getHeight() - s) / 2, s - 1, s - 1, 10, 10);
                PetArt.drawLogo(g, 3, (getHeight() - s) / 2.0 + 3, s - 6, s - 6);
                g.dispose();
            }
        };
        face.setPreferredSize(new Dimension(38, 38));
        JLabel name = new JLabel("플래닝펫", SwingConstants.LEFT);
        name.setFont(Theme.heavy(16));
        JLabel en = new JLabel("Planning Pet", SwingConstants.LEFT);
        en.setFont(Theme.font(11));
        en.setForeground(Theme.INK_SUB);
        JPanel words = new JPanel(new GridLayout(2, 1, 0, 0));
        words.add(name);
        words.add(en);
        p.add(face, BorderLayout.WEST);
        p.add(words, BorderLayout.CENTER);
        return p;
    }

    /** 사이드바 하단 컴팩트 단축키 카드. 바쁜 사용자가 마우스 없이 빠르게 쓰도록 돕는다. */
    private JPanel shortcutGuide() {
        String mod = Ui.shortcutPrefix();
        JPanel box = new JPanel(new GridLayout(0, 1, 0, 4)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.SURFACE_MUTED);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(Theme.CARD_EDGE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g.dispose();
            }
        };
        box.setBorder(BorderFactory.createEmptyBorder(9, 10, 9, 10));
        JLabel head = new JLabel("빠른 단축키");
        head.setFont(Theme.bold(11));
        head.setForeground(Theme.INK_SUB);
        box.add(head);
        box.add(shortcutRow(mod + "K", "빠른 추가"));
        box.add(shortcutRow(mod + "N", "일정 추가"));
        box.add(shortcutRow(mod + "1–5", "화면 전환"));
        return box;
    }

    private static JPanel shortcutRow(String key, String label) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        JLabel k = new JLabel(key);
        k.setFont(Theme.bold(11));
        k.setForeground(Theme.ICON);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(11));
        l.setForeground(Theme.INK_SUB);
        row.add(l, BorderLayout.WEST);
        row.add(k, BorderLayout.EAST);
        return row;
    }

    /** 본문 위 줄: 왼쪽은 화면 머리, 오른쪽은 연속 접속, 출석, 보유 포인트. */
    private JPanel topRow() {
        JPanel row = new JPanel(new BorderLayout(Theme.GAP, 0));
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                BorderFactory.createEmptyBorder(0, 0, 10, 0)));
        row.add(heads, BorderLayout.CENTER);
        attend.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        attend.setFont(Theme.bold(12));
        attend.setBorder(BorderFactory.createEmptyBorder(6, 12, 7, 12));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(StatCard.of(Icons.Kind.FLAME, streak, attend));
        right.add(StatCard.of(Icons.Kind.COIN, points, null));
        rights.add(right, COMMON);
        row.add(rights, BorderLayout.EAST);
        return row;
    }

    /** 카드 값과 출석 단추(06 11번: 오늘 출석했으면 "출석 완료"로 흐림). */
    private void refresh() {
        streak.set("연속 접속", data.getStreak() + "일");
        points.set("보유", String.format("%,dP", data.getPoints()));
        boolean attended = data.today().equals(data.getAttendanceDay());
        attend.setText(attended ? "출석 완료" : "출석 +20P");
        attend.setEnabled(!attended);
        motion.setReduced(data.isReduceMotion());
        tourEnd.getParent().setVisible(touring.getAsBoolean());
    }

    /** 가운데에 가장 가까운 띄어쓰기에서 두 줄로 나눈 HTML. 띄어쓰기가 없으면 그대로다. */
    static String twoLines(String text) {
        int mid = text.length() / 2;
        int best = -1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ' ' && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) {
                best = i;
            }
        }
        return best < 0 ? text : "<html>" + text.substring(0, best) + "<br>" + text.substring(best + 1) + "</html>";
    }

    /** 06 25번 창 닫기(seq-uc19). 창의 닫기 버튼이 부른다. 트레이가 없으면 끝내고, 있으면 숨기고 처음이면 안내한다. */
    public void close(boolean traySupported, Runnable hide, Runnable notice) {
        close(app, traySupported, hide, notice);
    }

    /** 최소화된 채 남은 창의 닫기도 앱 창의 닫기다(S580). */
    public static void close(AppController app, boolean traySupported, Runnable hide, Runnable notice) {
        CloseAction action = app.onClose(traySupported);
        if (action == CloseAction.QUIT) {
            app.quit(RunEvents.Via.CLOSE_NO_TRAY);
            return;
        }
        hide.run();
        if (action == CloseAction.HIDE_WITH_NOTICE) {
            notice.run();
        }
    }

    /** 창(05 창 구조, D-47). 닫기 버튼은 closing을 부른다(06 25번). 창을 띄우는 일은 Main이 한다. */
    public static JFrame frame(JComponent content, Runnable closing) {
        JFrame f = AppIcon.on(new JFrame(TITLE));
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closing.run();
            }
        });
        f.setContentPane(content);
        f.setMinimumSize(new Dimension(1000, 680));
        f.pack();
        f.setLocationRelativeTo(null);
        return f;
    }

    /** 저장 실패 창(05 그 밖의 창과 알림). */
    public static void saveFailed(String text) {
        AppIcon.dialog(savePane(text), null, SAVE_FAILED).setVisible(true);
    }

    /** 저장 실패 창 내용. */
    static JOptionPane savePane(String text) {
        return new JOptionPane(text, JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[] {"확인"}, "확인");
    }
}
