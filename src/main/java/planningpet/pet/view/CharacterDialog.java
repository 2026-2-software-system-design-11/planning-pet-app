package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.BooleanSupplier;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import planningpet.app.model.AppData;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Motion;
import planningpet.common.view.Theme;
import planningpet.pet.controller.PetController;

/**
 * 캐릭터 창(05 캐릭터 창, D-58). 홈 펫 카드, 나의 방 펫 패널의 장신구 칸과 "{이름} 꾸미기"로 여는 앱 모달 창이고(D-80, D-83) 캐릭터
 * 화면 하나를 담는다. 운영체제 창 틀의 닫기와 Esc로 닫고, 입혀 본 장신구가 있으면 먼저 묻는다(D-61). 창은 headless 검사에서 만들 수
 * 없어 크기, 창 안, 열 때의 일과 닫기 판단(into)을 띄우기(open)와 떼어 본다(docs/porting/character.md S8h).
 */
public final class CharacterDialog {
    /** 안의 내용(오른쪽 카드 420, 꾸미기 탭의 장신구 칸과 꾸미기 적용)이 들어가는 최소 크기(D-93). */
    static final Dimension MIN = new Dimension(800, 580);
    /** 다른 앱의 저장을 보는 사이. 두 번이 1초 안이다(D-157). */
    private static final int WATCH_MS = 500;
    private final PetController pets;
    final CharacterScreen screen;
    /** 마우스 단추를 누르고 있는가. 그동안 읽지 않는다. */
    public BooleanSupplier busy = () -> false;
    /** 떠 있는 동안만 다른 앱의 저장을 따라간다(S271). */
    final Timer watch = new Timer(WATCH_MS, e -> follow());

    public CharacterDialog(AppData data, PetController pets) {
        this.pets = pets;
        screen = new CharacterScreen(data, pets);
    }

    /** 큰 펫이 앱의 Motion 시계로 숨쉰다(design-system.md 11절). 창을 닫으면 펫이 안 보여 시계에서 빠진다. */
    public void motion(Motion m) {
        screen.breath.use(m);
    }

    private void follow() {
        if (!busy.getAsBoolean() && !screen.asking) {
            pets.latest();
            screen.follow();
        }
    }

    /** 창을 띄우고 닫힐 때까지 다른 앱의 저장을 따라간다(D-157). */
    public void during(Runnable open) {
        watch.start();
        try {
            open.run();
        } finally {
            watch.stop();
        }
    }

    /** 다른 앱의 저장을 보고 있는지. 앱에서 여는 검사가 본다. */
    public boolean watching() {
        return watch.isRunning();
    }

    /** D-93: 앱 창의 3분의 2쯤이고 MIN보다 작아지지 않는다. */
    static Dimension size(int ownerW, int ownerH) {
        return new Dimension(Math.max(MIN.width, ownerW * 2 / 3), Math.max(MIN.height, ownerH * 2 / 3));
    }

    /** 앱 창 owner의 크기로 정한 창 안 크기. 앱 창을 모르면 1000x680으로 본다(프로토타입 open). */
    static Dimension size(Window owner) {
        return owner == null ? size(1000, 680) : size(owner.getWidth(), owner.getHeight());
    }

    /** 창 안: 본문 판과 같은 그라데이션 바탕에 여백 16. 창 없이 그릴 때도 쓴다. */
    public JComponent content() {
        JPanel p = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setPaint(new GradientPaint(0, 0, Theme.BG_TOP, 0, getHeight(), Theme.BG_BOTTOM));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
            }
        };
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(screen);
        return p;
    }

    /**
     * 열 때의 일: 상태 탭으로(dress면 꾸미기 탭으로) 돌리고 입혀 보던 장신구를 버린 뒤(D-58, D-93) 창 안을 넣고 Esc를 잇는다. 돌려주는
     * 일은 닫기와 Esc가 부르는 판단이다. 입혀 본 것이 저장된 것과 다르면 먼저 묻고(D-61) 이어도 될 때만 close를 부른다.
     */
    Runnable into(JRootPane root, boolean dress, Runnable close) {
        screen.opened(dress);
        root.setContentPane(content());
        Runnable leave = () -> {
            if (screen.confirmLeave()) {
                close.run();
            }
        };
        root.registerKeyboardAction(e -> leave.run(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        return leave;
    }

    /**
     * 창을 띄운다. 제목 "캐릭터", 앱 모달, 앱 창 가운데다. 크기와 최소 크기는 창 안 크기에 운영체제 창 틀만큼 더한다. 창이 떠야 해서
     * 검사하지 않는다.
     */
    public void open(Window owner, boolean dress) {
        JDialog d = AppIcon.on(new JDialog(owner, "캐릭터", Dialog.ModalityType.APPLICATION_MODAL));
        Runnable leave = into(d.getRootPane(), dress, d::dispose);
        d.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        d.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                leave.run();
            }
        });
        d.pack();
        Insets in = d.getInsets();
        int dw = in.left + in.right;
        int dh = in.top + in.bottom;
        Dimension inner = size(owner);
        d.setMinimumSize(new Dimension(MIN.width + dw, MIN.height + dh));
        d.setSize(inner.width + dw, inner.height + dh);
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }
}
