package planningpet.pet.view;

import java.awt.Dimension;
import java.awt.Window;

/**
 * 캐릭터 창(05 캐릭터 창, D-58). 홈 펫 카드, 나의 방 펫 패널의 장신구 칸과 "{이름} 꾸미기"로 여는 앱 모달 창이고(D-80, D-83) 캐릭터
 * 화면 하나를 담는다. 운영체제 창 틀의 닫기와 Esc로 닫고, 입혀 본 장신구가 있으면 먼저 묻는다(D-61,
 * docs/porting/character.md S8h).
 */
public final class CharacterDialog {
    /** 안의 내용(오른쪽 카드 420, 꾸미기 탭의 장신구 칸과 꾸미기 적용)이 들어가는 최소 크기(D-93). */
    static final Dimension MIN = new Dimension(800, 580);

    /** D-93: 앱 창의 3분의 2쯤이고 MIN보다 작아지지 않는다. */
    static Dimension size(int ownerW, int ownerH) {
        return new Dimension(Math.max(MIN.width, ownerW * 2 / 3), Math.max(MIN.height, ownerH * 2 / 3));
    }

    /** 앱 창 owner의 크기로 정한 창 안 크기. 앱 창을 모르면 1000x680으로 본다(프로토타입 open). */
    static Dimension size(Window owner) {
        return owner == null ? size(1000, 680) : size(owner.getWidth(), owner.getHeight());
    }
}
