package planningpet.pet.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JButton;
import planningpet.common.model.Words;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Images;
import planningpet.common.view.Press;
import planningpet.common.view.Theme;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Slot;
import planningpet.pet.model.Wardrobe;
import planningpet.pet.model.WearId;

/**
 * 꾸미기 탭의 장신구 카드 하나(05 캐릭터 창 7번, D-51). 열렸으면 그림과 이름, 안 열렸으면 자물쇠와 "Lv.{레벨} 해금"이다. 입혀 보는
 * 카드는 민트 테두리와 체크 배지다. 누르면 press를 부르고 저장하지 않는다(docs/porting/character.md S8g).
 */
final class WearCard extends JButton {
    final WearId wear;
    /** 고른 펫의 종류. 기본 목걸이 그림이 따른다(D-125). */
    final PetKind kind;
    /** 고른 펫의 레벨에서 열렸는지. */
    final boolean open;
    /** 입혀 보는 중인지. */
    final boolean on;

    WearCard(WearId wear, PetKind kind, int petLevel, boolean on, Runnable press) {
        super(Wardrobe.opensAt(wear) <= petLevel ? wear.label() : "Lv." + Wardrobe.opensAt(wear) + " 해금");
        this.wear = wear;
        this.kind = kind;
        this.open = Wardrobe.opensAt(wear) <= petLevel;
        this.on = on;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        // 레벨이 내려가 잠긴 장신구를 입고 있으면 벗기기만 누를 수 있다. 프로토타입과 일부러 다름: 프로토타입은 누를 수 없어 벗길 수 없었다
        // (docs/porting/README.md 4절 S8g). 05, 06이 정하지 않음, 페르소나 투표 전 잠정.
        setEnabled(open || on);
        setToolTipText(on ? "누르면 벗겨 봐요" : open ? "누르면 입혀 봐요" : lockedTip(Wardrobe.opensAt(wear)));
        addActionListener(e -> press.run());
        Press.watch(this);
    }

    /** 잠긴 카드의 툴팁(05 캐릭터 창 7번). 조사는 레벨 숫자의 받침을 따른다. */
    static String lockedTip(int level) {
        return "레벨 " + level + Words.josa(String.valueOf(level), "이", "가") + " 되면 열려요";
    }

    /** 칸의 아이콘. 칸 목록과 그림 파일이 없는 카드가 쓴다. */
    static Icons.Kind icon(Slot slot) {
        return switch (slot) {
            case NECK -> Icons.Kind.COLLAR;
            case ACCESSORY -> Icons.Kind.BOW;
            case HAT -> Icons.Kind.HAT;
            case CLOTHES -> Icons.Kind.SHIRT;
        };
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Press.of(this).apply(g); // 눌리는 동안 카드 전체가 준다(design-system.md 11절)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        int x = 2;
        int y = 8;
        int cw = getWidth() - 5;
        int ch = getHeight() - 12;
        Card.shadow(g, x, y, cw, ch, 14);
        g.setColor(!open ? Theme.SURFACE_MUTED : on ? Theme.MINT_PALE : Theme.CARD_TOP);
        g.fillRoundRect(x, y, cw, ch, 14, 14);
        g.setColor(on ? Theme.MINT : Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(on ? 2.2f : 1f));
        g.drawRoundRect(x, y, cw, ch, 14, 14);
        int pic = Math.min(cw - 20, ch - 34);
        BufferedImage im = Images.wear(wear, kind);
        if (!open) {
            Icons.draw(g, Icons.Kind.LOCK, x + (cw - pic * 3 / 4) / 2, y + 8, pic * 3 / 4, Theme.INK_SUB);
        } else if (im != null) {
            Images.fit(g, im, x + (cw - pic) / 2, y + 6, pic, pic);
        } else {
            Icons.draw(g, icon(Wardrobe.slotOf(wear)), x + (cw - pic * 3 / 4) / 2, y + 8, pic * 3 / 4, Theme.ICON);
        }
        g.setFont(Theme.bold(12));
        g.setColor(open ? Theme.INK : Theme.INK_SUB);
        String t = getText();
        g.drawString(t, x + (cw - g.getFontMetrics().stringWidth(t)) / 2, y + ch - 10);
        if (on) {
            g.setColor(Theme.CARD_TOP);
            g.fillOval(x + cw - 18, y - 8, 24, 24);
            Icons.draw(g, Icons.Kind.CHECK, x + cw - 16, y - 6, 20, Theme.MINT_DEEP);
        }
        g.dispose();
    }
}
