package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.geom.Ellipse2D;
import java.util.Collection;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.controller.Change;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Icons;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.RoundField;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetEvents.Adopt;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.WearId;

/**
 * 펫 데려오기 창(05 "펫 데려오기 창", UC-20, D-48). 나의 방의 "+"로 연다(PetScreen.openAdopt, docs/porting/room.md S7h, S7i2).
 * 모양은 2026-11-23 상점 예시의 "캐릭터 해금" 창을 옮겼다(디자인 시스템 10절 "펫 데려오기 창"): 위에 발자국과 제목의 하늘빛 머리 띠,
 * 흰 본문 가운데 큰 펫과 강조선, 굵은 물음, 예시의 가격 알약 자리에 이름 줄, 아래에 같은 높이의 취소와 데려오기 큰 알약.
 * 예시의 가격(1,000P)은 명세에 없어 넣지 않는다. 창은 05대로 `JOptionPane`이고 닫기와 Esc는 운영체제 창 틀과 `JOptionPane`이 맡는다.
 */
public final class AdoptDialog {
    /** 창 안 폭. 예시 창(470)을 앱 글자 크기에 맞춰 줄이되, 글자와 펫이 창에서 차지하는 몫은 예시와 비슷하게 둔다. */
    static final int W = 356;
    static final int HEAD = 52;
    static final int PET_BOX = 156;
    /** 본문 아래 색: 흰색에 `DAY`를 0.75 섞은 아주 옅은 하늘빛. */
    static final Color BOTTOM = PickScene.mix(Theme.CARD_TOP, Theme.DAY, 0.75);

    /** 데려올 종류. 아직 없는 쪽 하나를 "+"가 넘긴다. */
    final PetKind kind;
    public final JPanel panel = new Backdrop();
    final JLabel head;
    final JLabel ask;
    /** 이름 칸. 고르기 창의 이름 줄과 같은 부품이다(07 `AdoptDialog *-- RoundField`). */
    public final RoundField name = new RoundField(null, null);
    final JLabel hint;
    public final JButton cancel = new JButton("취소");
    public final JButton ok = new JButton("데려오기");
    final Stage stage;

    public AdoptDialog(PetKind kind) {
        this(kind, false);
    }

    /** still이면 움직임 줄이기(D-122)라 펫이 튀지도 숨쉬지도 않는다. */
    public AdoptDialog(PetKind kind, boolean still) {
        this.kind = kind;
        panel.setLayout(new BorderLayout());
        head = new Head(kind.label() + " 데려오기");
        panel.add(head, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(6, 22, 22, 22));
        stage = new Stage(kind, still);
        body.add(stage);
        body.add(Box.createVerticalStrut(6));
        ask = new JLabel(kind.label() + "를 데려올까요?", SwingConstants.CENTER);
        ask.setFont(Theme.heavy(22));
        ask.setForeground(Theme.INK);
        // 배율이 1이 아닌 화면에서 글자 폭이 조금 늘어도 잘리지 않게 양옆에 여유를 둔다.
        ask.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        body.add(PickDialog.center(ask));
        body.add(Box.createVerticalStrut(14));
        hint = Ui.hint("비워 두면 " + PetState.defaultName(kind) + "로 불러요");
        body.add(PickDialog.center(nameRow()));
        body.add(Box.createVerticalStrut(18));
        body.add(buttons());
        panel.add(body, BorderLayout.CENTER);
        cancel.addActionListener(e -> choose(cancel));
        ok.addActionListener(e -> choose(ok));
    }

    /** 누른 단추를 창 내용을 담은 `JOptionPane`의 값으로 둔다. 값이 바뀌면 띄운 창이 닫힌다(프로토타입 show와 같다). */
    private void choose(JButton b) {
        JOptionPane pane = (JOptionPane) SwingUtilities.getAncestorOfClass(JOptionPane.class, panel);
        if (pane != null) {
            pane.setValue(b);
        }
    }

    /**
     * owner 위에 pane을 담은 모달 창을 띄우고 닫힐 때까지 기다린다. 제목은 머리 띠 글, 이름 칸에 초점, Enter는 데려오기다(05). 창이 떠야
     * 해서 검사하지 않는다. 앱 창 위에 띄우는 Main의 Shell이 부른다.
     */
    public void show(Component owner, JOptionPane pane) {
        Ui.focusWhenShown(name);
        JDialog d = AppIcon.dialog(pane, owner, head.getText());
        d.getRootPane().setDefaultButton(ok);
        d.setVisible(true);
        d.dispose();
    }

    /**
     * 닫힌 창의 답(05 펫 데려오기 창 2번). 데려오기면 이름 칸의 글로 adopt를 부르고, 취소와 창 닫기(값 null)는 아무것도 하지 않는다. 돌려주는
     * 값은 닫힌 까닭이다. 프로토타입과 일부러 다름(O6, docs/porting/README.md 4절 S7i2): 저장에 실패해 데려오지 못했으면 PetScreen이 쓴 이름을 둔 채
     * 다시 띄운다(고르기 창과 같은 꼴). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
     */
    Adopt answer(JOptionPane pane, PetController pets) {
        if (pane.getValue() != ok) {
            return Adopt.CANCEL;
        }
        Change<PetKind> made = pets.adopt(kind, name.getText());
        return made.changed() ? Adopt.ADOPTED : made.failed() ? Adopt.SAVE_FAILED : Adopt.OTHER_APP_FIRST;
    }

    /**
     * 창 안을 담은 `JOptionPane`. 버튼은 본문 안에 있으므로 JOptionPane의 빈 버튼 줄을 없애고, 본문 둘레의 틈은 본문 아래 색으로 칠한다.
     * 창 없이 그리는 검사도 이것을 쓴다.
     */
    public JOptionPane pane() {
        JOptionPane pane = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[0]);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setBackground(BOTTOM);
        for (Component c : pane.getComponents()) {
            if (c instanceof JPanel p && p.getComponentCount() == 0) {
                pane.remove(c);
            }
        }
        clearAround(pane);
        return pane;
    }

    private void clearAround(Container c) {
        for (Component child : c.getComponents()) {
            if (child == panel) {
                continue;
            }
            if (child instanceof JPanel p) {
                p.setOpaque(false);
            }
            if (child instanceof Container k) {
                clearAround(k);
            }
        }
    }

    /** 이름 줄: 연필과 "이름", 둥근 이름 칸, 칸 아래 그 종류의 기본 이름 안내(05). 고르기 창의 이름 줄과 같은 글과 부품이다. */
    private JPanel nameRow() {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        Ui.limit(name, 10);
        name.setFont(Theme.font(15));
        name.setColumns(12);
        name.getAccessibleContext().setAccessibleName("반려동물 이름");
        JLabel label = new JLabel("이름", Icons.icon(Icons.Kind.PENCIL, 20, Theme.ICON), SwingConstants.LEFT);
        label.setFont(Theme.bold(15));
        label.setIconTextGap(6);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        label.setLabelFor(name);
        hint.setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 8));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 0, 0, 12);
        row.add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 0, 0);
        row.add(name, c);
        c.gridy = 1;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(4, 0, 0, 0);
        row.add(hint, c);
        row.setPreferredSize(new Dimension(W - 64, row.getPreferredSize().height));
        return row;
    }

    /** 버튼 줄: 예시처럼 취소가 좁고 주 행동 데려오기가 넓다(4 대 6). 동작은 띄우는 쪽이 단다. */
    private JPanel buttons() {
        JPanel buttons = new JPanel(new GridBagLayout());
        buttons.setOpaque(false);
        for (JButton b : new JButton[] {cancel, ok}) {
            b.setFont(Theme.bold(18));
            b.setBorder(BorderFactory.createEmptyBorder(12, 20, 13, 20));
        }
        ok.putClientProperty(RoundButtonUI.PRIMARY, Boolean.TRUE);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.weightx = 0.4;
        c.insets = new Insets(0, 0, 0, 6);
        buttons.add(cancel, c);
        c.gridx = 1;
        c.weightx = 0.6;
        c.insets = new Insets(0, 6, 0, 0);
        buttons.add(ok, c);
        int inner = W - 44;
        cancel.setPreferredSize(new Dimension((int) ((inner - 12) * 0.4), 50));
        ok.setPreferredSize(new Dimension((int) ((inner - 12) * 0.6), 50));
        buttons.setAlignmentX(0.5f);
        // 프로토타입과 일부러 다름: 최대 폭을 inner로 두면 가운데 맞춤이 줄을 311로 놓아 GridBag이 가장 작은 크기(높이 48)로
        // 떨어진다. 폭은 본문에 맡겨 줄이 본문 안 폭 312를 다 쓰고 단추가 알맞은 크기 120x50, 180x50이 된다(디자인 시스템 10절).
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        return buttons;
    }

    /** 창 바탕: 흰색에서 아래로 아주 옅은 하늘빛(예시 본문 `#FCFCFC`에서 `#F5FAFE`). */
    private static final class Backdrop extends JPanel {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(W, super.getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setPaint(new GradientPaint(0, HEAD, Theme.CARD_TOP, 0, getHeight(), BOTTOM));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.dispose();
        }
    }

    /** 머리 띠: 하늘빛 바탕(`COOL_BOTTOM`, 예시 `#DDF1FE`), 발자국 24와 아주 굵은 19 제목, 아래 `CARD_EDGE` 선. 닫기는 운영체제 창 틀이 맡아 그리지 않는다. */
    private static final class Head extends JLabel {
        Head(String title) {
            super(title, Icons.icon(Icons.Kind.PAW, 24, Theme.ICON), SwingConstants.LEFT);
            setFont(Theme.heavy(19));
            setForeground(Theme.INK);
            setIconTextGap(10);
            setBorder(BorderFactory.createEmptyBorder(0, 20, 1, 20));
            setPreferredSize(new Dimension(W, HEAD));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(Theme.COOL_BOTTOM);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(Theme.CARD_EDGE);
            g.fillRect(0, getHeight() - 1, getWidth(), 1);
            g.dispose();
            PickScene.hints((Graphics2D) graphics);
            super.paintComponent(graphics);
        }
    }

    /**
     * 큰 펫 자리: 데려올 펫이 앉기 자세와 기본 목걸이로 앉아 있고(05: 데려온 펫은 앉기 자세, 기본 목걸이) 왼쪽 위에 강조선, 발밑에 옅은 그림자다.
     * 창이 뜰 때 한 번 튀고 보이는 동안 숨쉰다(고르기 창 카드와 같은 PetRigArt 시간 값, E-ADOPT-7).
     */
    static final class Stage extends JComponent {
        private final PetKind kind;
        /** 새 펫이 입은 장신구(기본 목걸이, D-51). */
        private final Collection<WearId> wear;
        /** 만든 때. System.nanoTime 값이고 테스트가 tick(long)에 넘길 시각을 여기서 센다. */
        final long start = System.nanoTime();
        /** 펫의 움직임 시각과 튄 뒤 시간. 프로토타입은 둘 다 만든 뒤 지난 초라 처음 0.35초 동안 튄다. 처음 그림은 튀지 않은 99다. */
        double t;
        double since = 99;
        /** 화면에 붙어 있는 동안 40밀리초마다 펫을 움직이는 시계. 처음 붙일 때 만든다. */
        Timer clock;
        /** 움직임 줄이기(D-122)이면 시계를 만들지 않아 처음 그림(시각 0, 튀지 않음)에 머문다. */
        final boolean still;

        Stage(PetKind kind, boolean still) {
            this.kind = kind;
            this.still = still;
            this.wear = new PetState(kind, "").getWear().values();
            setAlignmentX(0.5f);
            // 높이는 더 큰 고양이 앉기 그림(0.88)에 맞춰 강아지 창과 고양이 창의 크기가 같다. 위 18은 강조선, 아래 6은 그림자 자리다.
            setPreferredSize(new Dimension(W - 44, (int) Math.ceil(PET_BOX * PetRigArt.pickHeight(PetKind.CAT)) + 24));
            setMaximumSize(getPreferredSize());
        }

        @Override
        public void addNotify() {
            super.addNotify();
            if (still) {
                return;
            }
            if (clock == null) {
                clock = new Timer(40, e -> {
                    if (isShowing()) {
                        tick(System.nanoTime());
                        repaint();
                    }
                });
            }
            clock.start();
        }

        @Override
        public void removeNotify() {
            if (clock != null) {
                clock.stop();
            }
            super.removeNotify();
        }

        /** now(System.nanoTime 값) 때의 시각을 센다. 프로토타입처럼 움직임 시각과 튄 뒤 시간이 같다. */
        void tick(long now) {
            t = (now - start) / 1e9;
            since = t;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            PickScene.hints(g);
            double cx = getWidth() / 2.0;
            double ground = getHeight() - 6;
            g.setColor(PickScene.alpha(Theme.CARD_SHADOW, 40));
            g.fill(new Ellipse2D.Double(cx - PET_BOX * 0.36, ground - 7, PET_BOX * 0.72, 12));
            PetRigArt.drawAt(g, kind, 1, Pose.SIT, wear, t, since, cx, ground, PET_BOX * PetRigArt.sitScale(kind, 1, PetRigArt.pickHeight(kind)));
            double petTop = ground - PET_BOX * PetRigArt.pickHeight(kind);
            Icons.draw(g, Icons.Kind.SPARK, (int) (cx - PET_BOX * 0.72), (int) (petTop - 8), 40, Theme.SPARK);
            g.dispose();
        }
    }
}
