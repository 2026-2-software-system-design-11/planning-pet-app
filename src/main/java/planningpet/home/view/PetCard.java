package planningpet.home.view;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import planningpet.app.model.AppData;
import planningpet.common.view.Bar;
import planningpet.common.view.Breath;
import planningpet.common.view.Card;
import planningpet.common.view.Press;
import planningpet.common.view.Motion;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetEvents.From;
import planningpet.pet.model.PetEvents.Tab;
import planningpet.pet.model.PetState;
import planningpet.pet.view.PetGaze;
import planningpet.reward.model.DailyProgress;
import planningpet.reward.model.Level;

/**
 * 홈의 컴팩트 펫 동반자 위젯(2030 모던 워크스페이스).
 * 왼쪽에 스튜디오 아바타 타일, 오른쪽에 펫 이름·레벨 배지·경험치 막대·오늘 달성 진행률·컴팩트 한마디를 간결하게 배치한다.
 */
public final class PetCard extends JComponent {
    private static final int PAD = 14;
    /** 기간 할 일 줄이 있으면 말풍선이 내려오는 높이(D-70). 가장 낮은 카드(156)에서도 말풍선 두 줄이 든다. */
    private static final int PERIOD_H = 14;
    private final AppData data;
    private final Bubble bubble;
    final Bar expBar = new Bar(0, 6).track(Theme.TRACK);
    final Bar doneBar = new Bar(0, 6).track(Theme.TRACK);
    /** 펫 숨쉬기(design-system.md 11절). 다시 그리는 곳은 아바타 칸이다. */
    final Breath breath = new Breath(this, () -> {
        Rectangle tile = PetCardArt.avatarRect(frame());
        return new Rectangle(tile.x, tile.y, tile.width + 2, tile.height + 2);
    });

    /** 펫 따라보기. */
    final PetGaze gaze = new PetGaze();
    Rectangle bubbleBox;
    boolean bubbleCut;
    private boolean over;
    private boolean down;

    public PetCard(AppData data, Bubble bubble, Runnable open) {
        this.data = data;
        this.bubble = bubble;
        setLayout(null);
        add(expBar);
        add(doneBar);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("");
        getAccessibleContext().setAccessibleName("펫 카드. 누르면 캐릭터 창이 열려요");
        Press.watchMouse(this);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                over = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                over = false;
                down = false;
                gaze.leave(PetCard.this::repaint);
                repaint();
            }

            /** 펫 그림 위면 마우스 쪽을 따라보고, 나가면 제자리로 온다(D-127 (8)). */
            @Override
            public void mouseMoved(MouseEvent e) {
                Rectangle tile = PetCardArt.avatarRect(frame());
                PetState p = data.activePet();
                if (PetCardArt.petBox(p, tile).contains(e.getPoint())) {
                    gaze.at(PetCardArt.head(p, tile), e.getPoint(), PetCardArt.petBox(p, tile).width / 0.8);
                    repaint();
                } else {
                    gaze.leave(PetCard.this::repaint);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                down = true;
                requestFocusInWindow();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean click = down && contains(e.getPoint());
                down = false;
                repaint();
                if (click && SwingUtilities.isLeftMouseButton(e)) {
                    data.usage().record(() -> PetEvents.opened(From.HOME_CARD, Tab.STATUS));
                    open.run();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "open");
        getActionMap().put("open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                data.usage().record(() -> PetEvents.opened(From.HOME_KEY, Tab.STATUS));
                open.run();
            }
        });
        data.onChange(this::refresh);
        refresh();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.PUSH_BUTTON;
                }
            };
        }
        return accessibleContext;
    }

    private void refresh() {
        expBar.set(Level.of(data.activePet().getExp()).ratio());
        DailyProgress d = progress();
        doneBar.set(d.getDone(), d.getTotal());
        getAccessibleContext().setAccessibleDescription(nameText() + " " + levelText() + ", " + expText() + ", " + doneText()
                + (periodText() == null ? "" : ", " + periodText()) + (bubbleText().isBlank() ? "" : ", " + bubbleText()));
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(330, 168);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(260, 148);
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        if (bubbleCut && bubbleBox != null && bubbleBox.contains(e.getPoint())) {
            return "<html><div style='width:260px'>" + Ui.esc(bubbleText()) + "</div></html>";
        }
        return "캐릭터 창 열기";
    }

    /** 펫이 앱의 Motion 시계로 숨쉰다. 안 보이면(다른 메뉴, 창 숨김, 최소화) 시계에서 빠진다. */
    public void motion(Motion m) {
        breath.use(m);
    }

    private Rectangle frame() {
        return new Rectangle(1, 1, getWidth() - 2, getHeight() - 4);
    }

    private static int infoX(Rectangle f) {
        Rectangle tile = PetCardArt.avatarRect(f);
        return tile.x + tile.width + PetCardArt.GAP;
    }

    private static int infoW(Rectangle f) {
        return Math.max(40, f.x + f.width - PAD - infoX(f));
    }

    @Override
    public void doLayout() {
        Rectangle f = frame();
        int x = infoX(f);
        int w = infoW(f);
        int top = f.y + 12;
        expBar.setBounds(x, top + 34, w, 6);
        doneBar.setBounds(x, top + 62, w, 6);
    }

    String nameText() {
        return data.activePet().getName();
    }

    String kindText() {
        return data.activePet().getKind().label();
    }

    String levelText() {
        return "Lv. " + Level.of(data.activePet().getExp()).getLevel();
    }

    String expText() {
        return Level.of(data.activePet().getExp()).text();
    }

    private DailyProgress progress() {
        return DailyProgress.of(data.getBook(), data.today());
    }

    String doneText() {
        DailyProgress d = progress();
        return "오늘 끝낸 일 " + d.getDone() + " / " + d.getTotal();
    }

    String periodText() {
        return data.getBook().periodNote(data.today());
    }

    String bubbleText() {
        return bubble.getLine() == null ? "" : bubble.getLine();
    }

    /** 눌리는 동안 경험치 막대까지 카드 전체가 준다(design-system.md 11절). 장면은 계속 숨쉰다. */
    @Override
    public void paint(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Rectangle f = frame();
        Press.of(this).apply(g, f.x, f.y, f.width, f.height);
        super.paint(g);
        g.dispose();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        Rectangle f = frame();
        int r = Theme.CARD_RADIUS;
        Card.shadow(g, f.x, f.y, f.width, f.height, r);
        g.setPaint(new GradientPaint(0, f.y, Theme.CARD_TOP, 0, f.y + f.height, Theme.CARD_BOTTOM));
        g.fill(new RoundRectangle2D.Double(f.x, f.y, f.width, f.height, r, r));
        Rectangle tile = PetCardArt.avatarRect(f);
        PetCardArt.avatar(g, data.activePet(), tile, breath.t(), gaze);
        info(g, f);
        boolean[] cut = {false};
        int bubbleTop = f.y + 12 + 76 + (periodText() == null ? 0 : PERIOD_H);
        bubbleBox = PetCardArt.bubble(g, bubbleText(), infoX(f), bubbleTop, infoW(f), f.y + f.height - 10, cut);
        bubbleCut = cut[0];
        g.setColor(down ? Theme.MINT : over ? Theme.MINT_LINE : Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(down ? 1.8f : 1f));
        g.draw(new RoundRectangle2D.Double(f.x + 0.5, f.y + 0.5, f.width - 1, f.height - 1, r, r));
        if (isFocusOwner()) {
            g.setColor(Theme.FOCUS_RING);
            g.setStroke(new BasicStroke(1.8f));
            g.draw(new RoundRectangle2D.Double(f.x + 3, f.y + 3, f.width - 6, f.height - 6, Math.max(4, r - 3), Math.max(4, r - 3)));
        }
        g.dispose();
    }

    private void info(Graphics2D g, Rectangle f) {
        int x = infoX(f);
        int w = infoW(f);
        int top = f.y + 13;

        // Row 1: 이름 + 종류 + 우측 레벨 배지
        String level = levelText();
        g.setFont(Theme.bold(11));
        FontMetrics lfm = g.getFontMetrics();
        int pillW = lfm.stringWidth(level) + 14;
        int pillH = 20;
        int pillX = x + w - pillW;
        g.setColor(Theme.MINT_PALE);
        g.fillRoundRect(pillX, top, pillW, pillH, 10, 10);
        g.setColor(Theme.MINT_LINE);
        g.drawRoundRect(pillX, top, pillW - 1, pillH - 1, 10, 10);
        g.setColor(Theme.ICON);
        g.drawString(level, pillX + 7, top + (pillH + lfm.getAscent() - lfm.getDescent()) / 2);

        String kind = kindText();
        g.setFont(Theme.font(11));
        int kw = g.getFontMetrics().stringWidth(kind);
        g.setFont(Theme.heavy(16));
        String name = Ui.fit(nameText(), g.getFontMetrics(), Math.max(20, pillX - x - kw - 12));
        g.setColor(Theme.INK);
        g.drawString(name, x, top + 16);
        int kx = x + g.getFontMetrics().stringWidth(name) + 6;
        g.setFont(Theme.font(11));
        g.setColor(Theme.INK_SUB);
        g.drawString(kind, kx, top + 16);

        // Row 2: 경험치 라벨 + 우측 수치 (막대는 top+34)
        String exp = expText();
        String nums = exp.startsWith("경험치 ") ? exp.substring(4) : exp;
        g.setFont(Theme.font(11));
        g.setColor(Theme.INK_SUB);
        g.drawString("EXP", x, top + 30);
        FontMetrics efm = g.getFontMetrics();
        g.setColor(Theme.INK_SUB);
        g.drawString(nums, x + w - efm.stringWidth(nums), top + 30);

        // Row 3: 오늘 달성률 라벨 + 수치 (막대는 top+62)
        DailyProgress d = progress();
        String doneLabel = "오늘 완료";
        String doneNums = d.getDone() + " / " + d.getTotal();
        g.setFont(Theme.bold(11));
        g.setColor(Theme.INK_SUB);
        g.drawString(doneLabel, x, top + 58);
        FontMetrics dfm = g.getFontMetrics();
        g.setColor(Theme.INK);
        g.drawString(doneNums, x + w - dfm.stringWidth(doneNums), top + 58);

        // Row 4: 오늘 기간 안에 할 일(막대 아래, D-70). 없으면 줄이 없다
        String period = periodText();
        if (period != null) {
            g.setFont(Theme.font(11));
            g.setColor(Theme.INK_SUB);
            g.drawString(Ui.fit(period, g.getFontMetrics(), w), x, top + 81);
        }
    }
}
