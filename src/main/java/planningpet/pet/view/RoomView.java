package planningpet.pet.view;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.common.view.Breath;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;
import planningpet.shop.model.ItemId;

/**
 * 나의 방의 방(D-13, D-52). 방 그림이 칸을 덮고 놓인 아이템을 아이템마다 정한 자리에 그린다. 미리보기 아이템(D-53)은 놓지 않았어도 그린다.
 * 함께 키우는 펫을 모두 그리고(D-48) 고른 펫 머리 위에 하트와 강조선, 말풍선을 둔다. 말풍선은 평소 하트 하나이고 한 번 말(Bubble의
 * roomLine)이 있으면 하트와 그 말이다(D-56). 펫을 누르면 그 펫 위 말풍선에 하트와 한마디가 다음 데이터 변경까지 뜬다(D-80, 06 16번
 * PETTED). 미리보기 방은 펫과 말풍선을 그리지 않고 마우스를 받지 않는다.
 */
public final class RoomView extends JComponent {
    // 방 안 자리. 디자인 시스템 6절, 10절대로 둔다(프로토타입과 일부러 다름, docs/porting/room.md S7c). 고칠 때는 이 묶음만 고친다.
    /**
     * 펫보다 뒤에 그리는 아이템의 자리: 방 그림(room.png) 폭과 높이에 대한 비율 {x, y, w, h}. 넣은 차례대로 그린다. 벽에 거는 것, 뒤 벽의
     * 왼쪽에서 오른쪽(책장, 소파, 조명, 책상), 바닥의 뒤에서 앞 차례다.
     */
    static final Map<ItemId, double[]> BEHIND = new LinkedHashMap<>();
    /** 펫보다 앞에 그리는 아이템(디자인 시스템 6절의 오른쪽 앞 화분). */
    static final Map<ItemId, double[]> FRONT = new LinkedHashMap<>();
    /** 벽에 걸어 자리 상자 가운데에 맞추는 것. 나머지는 상자 아래에 붙인다. */
    static final Set<ItemId> CENTER = Set.of(ItemId.FRAME);

    static {
        BEHIND.put(ItemId.FRAME, new double[] {0.745, 0.30, 0.07, 0.12});
        BEHIND.put(ItemId.HANGING_PLANT, new double[] {0.60, 0.26, 0.075, 0.17});
        BEHIND.put(ItemId.BOOKSHELF, new double[] {0.01, 0.36, 0.15, 0.26});
        BEHIND.put(ItemId.SOFA, new double[] {0.175, 0.47, 0.17, 0.17});
        BEHIND.put(ItemId.LAMP, new double[] {0.665, 0.40, 0.055, 0.23});
        BEHIND.put(ItemId.DESK, new double[] {0.725, 0.49, 0.11, 0.14});
        BEHIND.put(ItemId.CAT_TOWER, new double[] {0.86, 0.39, 0.13, 0.27});
        BEHIND.put(ItemId.WOOD_BED, new double[] {0.00, 0.60, 0.19, 0.20});
        BEHIND.put(ItemId.RUG, new double[] {0.22, 0.63, 0.56, 0.22});
        BEHIND.put(ItemId.CUSHION, new double[] {0.12, 0.78, 0.085, 0.10});
        BEHIND.put(ItemId.YARN_BALL, new double[] {0.235, 0.74, 0.05, 0.07});
        BEHIND.put(ItemId.BONE, new double[] {0.70, 0.78, 0.06, 0.04});
        FRONT.put(ItemId.PLANT, new double[] {0.80, 0.71, 0.08, 0.15});
    }

    /** 펫 하나의 가운데 x: 그림 상자 폭에 대한 비율(디자인 시스템 10절). 위 방 안 자리 묶음에 든다. */
    static final double ONE_PET = 0.495;
    /** 펫 둘이면 고양이(왼쪽)와 강아지(오른쪽)의 가운데 x. */
    static final double CAT_X = 0.40;
    static final double DOG_X = 0.60;

    /** 그림이 없는 아이템 자리의 흰 바탕. 프로토타입이 Theme 밖에 적은 색이다. */
    static final Color EMPTY = new Color(255, 255, 255, 200);
    /** 펫 발밑 그림자. 프로토타입이 Theme 밖에 적은 색이다. */
    static final Color SHADOW = new Color(0x9A, 0x6A, 0x45, 40);
    private final AppData data;
    /** 펫 말(앱에서는 AppController.getBubble()). 방은 roomLine만 읽는다. */
    private final Bubble bubble;
    /** 미리보기 방(D-53)이면 펫과 말풍선을 그리지 않는다. */
    private final boolean preview;
    private ItemId previewItem;
    /** 누른 펫과 그 말. 저장할 데이터가 아니라 이 view가 들고 있다가 데이터 변경에 비운다(07 Bubble). */
    private PetKind patted;
    private String patLine;
    /** 펫마다의 따라보기(D-127 (8)). */
    final Map<PetKind, PetGaze> gazes = new EnumMap<>(PetKind.class);
    /** 말풍선에 띄운 말과 그 시각. 말이 바뀌면 말한 펫의 입이 말 길이만큼 움직인다(D-127 (5)). */
    private String said;
    private long saidAt;
    /** 펫 숨쉬기(design-system.md 11절). 다시 그리는 곳은 펫마다의 둘레다. */
    final Breath breath = new Breath(this, this::breathArea);

    /** 미리보기 방. 펫, 말풍선, 마우스가 없어 펫 말을 읽지 않는다. */
    public RoomView(AppData data) {
        this(data, null, true);
    }

    /** 나의 방의 방. */
    public RoomView(AppData data, Bubble bubble) {
        this(data, bubble, false);
    }

    public RoomView(AppData data, Bubble bubble, boolean preview) {
        this.data = data;
        this.bubble = bubble;
        this.preview = preview;
        setLayout(null);
        if (!preview) {
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    PetKind kind = petAt(e.getX(), e.getY());
                    if (kind != null) {
                        pat(kind);
                    }
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    PetKind hit = petAt(e.getX(), e.getY());
                    setCursor(Cursor.getPredefinedCursor(hit != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    Rectangle f = frame();
                    int n = data.getPets().size();
                    for (int i = 0; i < n; i++) { // 마우스 아래의 펫만 따라본다
                        PetState p = petOf(i, n);
                        Rectangle at = spot(i, n, f);
                        PetGaze gaze = gazes.computeIfAbsent(p.getKind(), k -> new PetGaze());
                        if (p.getKind() == hit) {
                            gaze.at(PetRigArt.headAt(hit, Level.of(p.getExp()).getStage(), f.x + at.x, f.y + at.y, at.width),
                                    e.getPoint(), at.width);
                            repaint();
                        } else {
                            gaze.leave(RoomView.this::repaint);
                        }
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    gazes.values().forEach(g -> g.leave(RoomView.this::repaint));
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            // 화면 전환 같은 다시 그리기로는 지우지 않는다(프로토타입과 같다).
            data.onChange(() -> {
                patted = null;
                patLine = null;
                repaint();
            });
        }
    }

    /** D-80: 그 펫이 하트와 한마디로 반응한다. 저장하지 않고 고른 펫과 메인 말도 바꾸지 않는다. 없는 종류면 그대로다. */
    void pat(PetKind kind) {
        PetState p = data.pet(kind);
        if (p == null) {
            return;
        }
        patted = kind;
        patLine = p.pat();
        repaint();
        data.usage().record(() -> PetEvents.patted(kind, Level.of(p.getExp()).getLevel()));
    }

    /** (x, y)에 그린 펫의 종류. 없으면 null. 펫 상자(발 아래부터 그린 높이까지, 폭은 상자의 5분의 4)로 잰다. */
    PetKind petAt(int x, int y) {
        Rectangle f = frame();
        int n = data.getPets().size();
        for (int i = 0; i < n; i++) {
            PetState p = petOf(i, n);
            Rectangle at = spot(i, n, f);
            int drawn = CharacterScreen.drawnHeight(p, at.width);
            Rectangle box = new Rectangle(f.x + at.x - at.width * 2 / 5, f.y + at.y - drawn, at.width * 4 / 5, drawn);
            if (box.contains(x, y)) {
                return p.getKind();
            }
        }
        return null;
    }

    /** 펫이 앱의 Motion 시계로 숨쉰다. 미리보기 방은 펫이 없어 걸지 않는다. */
    public void motion(Motion m) {
        if (!preview) {
            breath.use(m);
        }
    }

    /** n마리 가운데 i번째 펫의 움직임 시각. 둘이면 강아지는 1.1초 늦어 같은 박자로 숨쉬지 않는다. */
    double petT(int i, int n) {
        return breath.t(n > 1 && i == 1 ? 1.1 : 0);
    }

    /** 펫마다의 둘레(부품 좌표)를 합친 곳. */
    Rectangle breathArea() {
        Rectangle f = frame();
        int n = data.getPets().size();
        Rectangle all = new Rectangle();
        for (int i = 0; i < n; i++) {
            Rectangle at = spot(i, n, f);
            Rectangle one = Breath.around(f.x + at.x, f.y + at.y, at.width);
            all = i == 0 ? one : all.union(one);
        }
        return all;
    }

    /** 놓지 않았어도 놓은 것처럼 그리는 아이템(미리보기 방, D-53). 없으면 null이다. */
    public ItemId getPreviewItem() {
        return previewItem;
    }

    public void setPreviewItem(ItemId item) {
        previewItem = item;
        repaint();
    }

    /** 방 그림이 칸을 덮을 때의 그림 상자. 넘치는 높이는 캐릭터 창 무대처럼 위에서 더 많이 자른다(바닥 쪽에 펫과 아이템이 있다). */
    Rectangle frame() {
        if (Images.ROOM == null) {
            return new Rectangle(0, 0, getWidth(), getHeight());
        }
        return Images.coverBox(Images.ROOM, 0, 0, getWidth(), getHeight(), CharacterScreen.ROOM_TOP);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.clip(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), Theme.IMAGE_RADIUS, Theme.IMAGE_RADIUS));
        Rectangle f = frame();
        if (Images.ROOM != null) {
            g.drawImage(Images.ROOM, f.x, f.y, f.width, f.height, null);
        }
        g.translate(f.x, f.y);
        items(g, BEHIND, f.width, f.height);
        if (!preview) {
            pets(g, f);
        }
        items(g, FRONT, f.width, f.height);
        g.dispose();
    }

    /** 펫 하나면 가운데, 둘이면 고양이 왼쪽과 강아지 오른쪽이다. 저장된 자세와 장신구, 레벨의 단계 크기로 그린다. 말풍선은 말하는 펫 위다. */
    private void pets(Graphics2D g, Rectangle f) {
        PetState active = data.activePet();
        PetState talker = talker();
        int n = data.getPets().size();
        for (int i = 0; i < n; i++) {
            PetState p = petOf(i, n);
            Rectangle at = spot(i, n, f);
            int px = at.x;
            int ground = at.y;
            int size = at.width;
            g.setColor(SHADOW);
            g.fillOval(px - size * 3 / 10, ground - size / 22, size * 3 / 5, size / 11);
            CharacterScreen.drawStage(g, p.getKind(), p.getPose(), p.getWear(), Level.of(p.getExp()).getStage(), px, ground,
                    size, petT(i, n), p == talker && talking(), gazes.get(p.getKind()));
            int top = ground - CharacterScreen.drawnHeight(p, size) * 9 / 10;
            if (p == active) {
                Icons.draw(g, Icons.Kind.HEART, px - size * 11 / 20, top + size / 14, size / 6, Theme.HEART);
                Icons.draw(g, Icons.Kind.HEART, px - size * 7 / 16, top - size / 20, size / 9, Theme.HEART);
                Icons.draw(g, Icons.Kind.SPARK, px + size * 3 / 10, top - size / 30, size / 5, Theme.SPARK);
            }
            if (p == talker) {
                bubble(g, px + size / 5, top - 4, f);
            }
        }
    }

    /** 말풍선의 말이 바뀐 뒤 말 길이 동안 입이 talk_o인가. 바뀌면 끝나는 때에 한 번 다시 그린다(움직임 줄이기에도). */
    boolean talking() {
        String line = line();
        if (!Objects.equals(line, said)) {
            said = line;
            saidAt = Press.motion().now();
            if (line != null) {
                Timer end = new Timer((int) (PetFace.talkSeconds(line) * 1000) + 20, e -> repaint());
                end.setRepeats(false);
                end.start();
            }
        }
        return said != null && PetFace.mouthOpen((Press.motion().now() - saidAt) / 1e9, said, Press.motion().reduced());
    }

    /** 말풍선에 보일 말. 누른 펫의 말이 먼저이고 없으면 null이라 하트 하나를 그린다. */
    String line() {
        String line = patLine != null ? patLine : bubble.getRoomLine();
        return line == null || line.isEmpty() ? null : line;
    }

    /** 말풍선을 띄울 펫. 누른 펫이 반응 중이면 그 펫, 아니면 고른 펫이다. */
    PetState talker() {
        return patLine != null && data.pet(patted) != null ? data.pet(patted) : data.activePet();
    }

    /** 말풍선(디자인 시스템 5절): 흰 바탕, 옅은 그림자, 꼬리가 아래 (tipX, tipY)의 펫을 가리킨다. */
    private void bubble(Graphics2D g, int tipX, int tipY, Rectangle f) {
        g.setFont(Theme.bold(14));
        FontMetrics fm = g.getFontMetrics();
        String line = line();
        int heart = line != null ? 14 : 22;
        // 프로토타입과 일부러 다름: 프로토타입은 그림 폭(0~f.width) 안으로 맞춰 칸이 그림보다 위아래로 길면 말이 칸 밖으로 잘렸다.
        // 보이는 칸(-f.x~-f.x + 칸 폭) 안으로 맞춘다(docs/porting/room.md E-RBUB-4).
        Rectangle b = bubbleBox(line != null ? fm.stringWidth(line) : -1, tipX, tipY, -f.x, -f.x + getWidth());
        int r = line != null ? Theme.BUBBLE_RADIUS : b.height;
        Card.shadow(g, b.x, b.y, b.width, b.height, r);
        Polygon tail = new Polygon(new int[] {tipX - 7, tipX + 7, tipX}, new int[] {b.y + b.height - 3, b.y + b.height - 3, tipY}, 3);
        g.setColor(Theme.CARD_TOP);
        g.fillRoundRect(b.x, b.y, b.width, b.height, r, r);
        g.fill(tail);
        g.setColor(Theme.CARD_EDGE);
        g.drawRoundRect(b.x, b.y, b.width, b.height, r, r);
        if (line != null) {
            Icons.draw(g, Icons.Kind.HEART, b.x + 16, b.y + (b.height - heart) / 2, heart, Theme.HEART);
            g.setColor(Theme.INK);
            g.drawString(line, b.x + 16 + heart + 8, b.y + (b.height + fm.getAscent() - fm.getDescent()) / 2);
        } else {
            Icons.draw(g, Icons.Kind.HEART, b.x + (b.width - heart) / 2, b.y + (b.height - heart) / 2 + 1, heart, Theme.HEART);
        }
    }

    /**
     * 말풍선 상자. 말이 있으면(textW가 0 이상) 글 폭 + 54 x 36이고 꼬리 위 가운데에, 하트 하나면 44 x 40이고 꼬리에서 8 왼쪽에 둔다.
     * 왼쪽 끝은 left + 10과 right - 폭 - 10 사이로 맞추고 아래 끝은 tipY에서 10 위다.
     */
    static Rectangle bubbleBox(int textW, int tipX, int tipY, int left, int right) {
        boolean words = textW >= 0;
        int bw = words ? textW + 14 + 8 + 32 : 44;
        int bh = words ? 36 : 40;
        int bx = Math.max(left + 10, Math.min(right - bw - 10, tipX - (words ? bw / 2 : 8)));
        return new Rectangle(bx, tipY - 10 - bh, bw, bh);
    }

    /** n마리 가운데 i번째 펫. 둘이면 고양이가 먼저다. */
    private PetState petOf(int i, int n) {
        return n > 1 ? data.pet(i == 0 ? PetKind.CAT : PetKind.DOG) : data.getPets().get(0);
    }

    /**
     * 그림 상자 f 안 i번째 펫의 가운데 x, 바닥 y, 상자 한 변(Rectangle의 x, y, width). 바닥은 그림 높이의 0.82와 보이는 높이 - 8 가운데 작은
     * 쪽이고, 상자는 칸 폭의 0.165와 칸 높이의 0.62 가운데 작은 쪽이다.
     */
    Rectangle spot(int i, int n, Rectangle f) {
        int ground = Math.min((int) (f.height * 0.82), getHeight() - f.y - 8);
        int size = (int) Math.min(getWidth() * 0.165, getHeight() * 0.62);
        int px = (int) (f.width * (n > 1 ? (i == 0 ? CAT_X : DOG_X) : ONE_PET));
        return new Rectangle(px, ground, size, size);
    }

    private void items(Graphics2D g, Map<ItemId, double[]> slots, int w, int h) {
        slots.forEach((id, s) -> {
            if (data.getPlacedItems().contains(id) || id == previewItem) {
                item(g, id, Images.item(id), slot(s, w, h));
            }
        });
    }

    /** 비율 {x, y, w, h}를 w x h 그림 상자 안의 자리로 바꾼다. 곱한 값은 버림한다. */
    static Rectangle slot(double[] s, int w, int h) {
        return new Rectangle((int) (s[0] * w), (int) (s[1] * h), (int) (s[2] * w), (int) (s[3] * h));
    }

    /** 아이템 하나를 자리 r에 그린다. 그림이 없으면 흰 상자에 민트 테두리, 상자 아이콘과 이름이다. */
    static void item(Graphics2D g, ItemId id, BufferedImage im, Rectangle r) {
        if (im != null) {
            if (CENTER.contains(id)) {
                Images.fit(g, im, r.x, r.y, r.width, r.height);
            } else {
                Images.fitBottom(g, im, r.x, r.y, r.width, r.height);
            }
            return;
        }
        g.setColor(EMPTY);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g.setColor(Theme.MINT_LINE);
        g.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        int s = Math.min(r.width, r.height) / 2;
        Icons.draw(g, Icons.Kind.BOX, r.x + (r.width - s) / 2, r.y + (r.height - s) / 2 - 6, s, Theme.ICON);
        g.setFont(Theme.bold(12));
        g.setColor(Theme.INK);
        String name = id.label();
        g.drawString(name, r.x + (r.width - g.getFontMetrics().stringWidth(name)) / 2, r.y + r.height - 8);
    }
}
