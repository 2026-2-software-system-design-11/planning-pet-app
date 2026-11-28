package planningpet.pet.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import planningpet.app.model.AppData;
import planningpet.common.view.Theme;
import planningpet.pet.controller.PetController;

/**
 * 캐릭터 창(05 캐릭터 창, D-58). 홈 펫 카드, 나의 방 펫 패널의 장신구 칸과 "{이름} 꾸미기"로 여는 앱 모달 창이고(D-80, D-83) 캐릭터
 * 화면 하나를 담는다. 운영체제 창 틀의 닫기와 Esc로 닫고, 입혀 본 장신구가 있으면 먼저 묻는다(D-61,
 * docs/porting/character.md S8h).
 */
public final class CharacterDialog {
    /** 안의 내용(오른쪽 카드 420, 꾸미기 탭의 장신구 칸과 꾸미기 적용)이 들어가는 최소 크기(D-93). */
    static final Dimension MIN = new Dimension(800, 580);
    final CharacterScreen screen;

    public CharacterDialog(AppData data, PetController pets) {
        screen = new CharacterScreen(data, pets);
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
}
