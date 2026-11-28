package planningpet.pet.view;

import javax.swing.JButton;
import planningpet.common.model.Words;
import planningpet.common.view.Icons;
import planningpet.pet.model.Slot;
import planningpet.pet.model.Wardrobe;
import planningpet.pet.model.WearId;

/**
 * 꾸미기 탭의 장신구 카드 하나(05 캐릭터 창 7번, D-51). 글은 열렸으면 이름, 안 열렸으면 "Lv.{레벨} 해금"이고 안 열린 카드는 누를 수
 * 없다. 누르면 press를 부르고 저장하지 않는다(docs/porting/character.md S8g).
 */
final class WearCard extends JButton {
    final WearId wear;
    /** 고른 펫의 레벨에서 열렸는지. */
    final boolean open;
    /** 입혀 보는 중인지. */
    final boolean on;

    WearCard(WearId wear, int petLevel, boolean on, Runnable press) {
        super(Wardrobe.opensAt(wear) <= petLevel ? wear.label() : "Lv." + Wardrobe.opensAt(wear) + " 해금");
        this.wear = wear;
        this.open = Wardrobe.opensAt(wear) <= petLevel;
        this.on = on;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setEnabled(open);
        setToolTipText(open ? (on ? "누르면 벗겨 봐요" : "누르면 입혀 봐요") : lockedTip(Wardrobe.opensAt(wear)));
        addActionListener(e -> press.run());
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
}
