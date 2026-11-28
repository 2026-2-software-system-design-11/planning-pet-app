package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Pill;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.shop.model.ItemId;

/** 나의 방 화면 틀, 머리 카드, 펫 칩, 데려오기 잇기. 번호는 docs/porting/room.md S7i, S7i2 2절이다. 창은 띄우지 않고 띄우는 함수를 바꿔 끼운다. */
@ExtendWith(ThemeOn.class)
class PetScreenTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final List<String> errors = new ArrayList<>();
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, errors::add);
    private final PetScreen screen = new PetScreen(data, app, new PetController(data, app));
    /** 바꿔 끼운 띄우는 함수가 받은 창. */
    private final List<AdoptDialog> shown = new ArrayList<>();

    PetScreenTest() {
        // Main이 화면을 넣을 때처럼 데이터 변경 알림에 다시 채우기를 건다(Main에 거는 일은 S7k).
        data.onChange(screen::refresh);
    }

    /** 강아지를 이름 name, 경험치 exp로 더한다. 고른 펫은 그대로다. */
    private void addDog(String name, int exp) {
        PetState dog = new PetState(PetKind.DOG, name);
        dog.setExp(exp);
        data.addPet(dog);
        screen.refresh();
    }

    private Pill chip(int i) {
        return (Pill) screen.chips.getComponent(i);
    }

    /** 처음은 0P, 0%와 빈 막대, 0 / 13이다(T-SHOP-8의 머리 카드 몫). 카드는 포인트, 만족도와 막대, 배치 아이템 차례다. */
    @Test
    void eRhead1HeadCards() {
        assertEquals(List.of("<html>보유 포인트 <b>0P</b></html>", "<html>방 꾸미기 만족도 <b>0%</b></html>",
                "<html>배치 아이템 <b>0 / 13</b></html>"), List.of(screen.pointStat.getText(), screen.joyStat.getText(),
                screen.placedStat.getText()));
        assertEquals(0.0, screen.joyBar.ratio());
        data.setPoints(100);
        data.setOwnedItems(Set.of(ItemId.CUSHION, ItemId.PLANT));
        data.setPlacedItems(Set.of(ItemId.CUSHION, ItemId.PLANT));
        screen.refresh();
        assertEquals(List.of("<html>보유 포인트 <b>100P</b></html>", "<html>방 꾸미기 만족도 <b>6%</b></html>",
                "<html>배치 아이템 <b>2 / 13</b></html>"), List.of(screen.pointStat.getText(), screen.joyStat.getText(),
                screen.placedStat.getText()));
        assertEquals(0.06, screen.joyBar.ratio(), 1e-9);
        data.setPoints(1000);
        screen.refresh();
        assertEquals("<html>보유 포인트 <b>1,000P</b></html>", screen.pointStat.getText());
        data.setPoints(-20);
        screen.refresh();
        assertEquals("<html>보유 포인트 <b>-20P</b></html>", screen.pointStat.getText());
        JComponent row = screen.headRight();
        assertEquals(3, row.getComponentCount());
        assertTrue(((JComponent) row.getComponent(0)).isAncestorOf(screen.pointStat));
        JComponent joy = (JComponent) row.getComponent(1);
        assertTrue(joy.isAncestorOf(screen.joyStat) && joy.isAncestorOf(screen.joyBar));
        assertEquals(new Insets(8, 16, 12, 16), joy.getInsets());
        assertEquals(List.of(70, 10), List.of(screen.joyBar.getPreferredSize().width, screen.joyBar.getPreferredSize().height));
        assertTrue(((JComponent) row.getComponent(2)).isAncestorOf(screen.placedStat));
    }

    /** 데이터가 바뀌면(Main이 건 알림) 머리 카드를 다시 채운다. */
    @Test
    void eRhead2Redraw() {
        app.change("포인트", () -> {
            data.setPoints(250);
            data.setOwnedItems(Set.of(ItemId.WOOD_BED));
            data.setPlacedItems(Set.of(ItemId.WOOD_BED));
        });
        assertEquals(List.of("<html>보유 포인트 <b>250P</b></html>", "<html>방 꾸미기 만족도 <b>18%</b></html>",
                "<html>배치 아이템 <b>1 / 13</b></html>"), List.of(screen.pointStat.getText(), screen.joyStat.getText(),
                screen.placedStat.getText()));
    }

    /** 펫 패널 폭은 가운데 줄 폭의 4분의 1을 270~360으로, 사이 12, 나머지가 방 카드다. 상점 칸은 높이 236이다. */
    @Test
    void eRhead3Middle() {
        int[][] want = {{804, 522, 534, 270}, {1200, 888, 900, 300}, {1600, 1228, 1240, 360}};
        for (int[] w : want) {
            Snap.layOut(screen, w[0], 700);
            assertEquals(new Rectangle(0, 0, w[0], 452), screen.middle.getBounds());
            assertEquals(new Rectangle(0, 0, w[1], 452), screen.roomCard.getBounds());
            assertEquals(new Rectangle(w[2], 0, w[3], 452), screen.side.getBounds());
            assertEquals(new Rectangle(5, 5, w[1] - 10, 440), screen.room.getBounds());
            assertEquals(new Rectangle(0, 464, w[0], 236), screen.shop.getBounds());
        }
        assertEquals(new Insets(12, 12, 14, 12), screen.side.getInsets());
    }

    /** 펫마다 칩 하나(고양이, 강아지 차례): 이름, 작은 종류, "Lv. n", 고른 펫의 칩만 눌림. 펫이 하나면 끝에 "+"다. */
    @Test
    void eChip1Chips() {
        assertEquals(2, screen.chips.getComponentCount());
        assertEquals(List.of("나비", "고양이", "Lv. 1", true), List.of(chip(0).getText(), chip(0).small(), chip(0).second(),
                chip(0).isSelected()));
        assertEquals(screen.adopt, screen.chips.getComponent(1));
        addDog("바둑이", 130);
        assertEquals(2, screen.chips.getComponentCount());
        assertEquals(List.of("나비", true), List.of(chip(0).getText(), chip(0).isSelected()));
        assertEquals(List.of("바둑이", "강아지", "Lv. 3", false), List.of(chip(1).getText(), chip(1).small(), chip(1).second(),
                chip(1).isSelected()));
    }

    /** 칩을 누르면 그 펫을 고른다. 이미 고른 칩은 아무것도 하지 않는다. 저장에 실패하면 고른 펫과 칩이 그대로다. */
    @Test
    void eChip2Select() {
        addDog("바둑이", 0);
        chip(1).doClick(0);
        assertEquals(List.of(PetKind.DOG, 1, false, true), List.of(data.getActiveKind(), store.saves, chip(0).isSelected(),
                chip(1).isSelected()));
        chip(1).doClick(0);
        assertEquals(1, store.saves);
        store.failing = true;
        chip(0).doClick(0);
        assertEquals(List.of(PetKind.DOG, false, true), List.of(data.getActiveKind(), chip(0).isSelected(), chip(1).isSelected()));
        assertEquals(List.of("고른 펫 바꾸기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** "+"는 원 40과 툴팁 "펫 데려오기"이고 펫이 둘이면 없다. */
    @Test
    void eChip3Adopt() {
        assertEquals(List.of(40, 40, "펫 데려오기", "펫 데려오기"), List.of(screen.adopt.getPreferredSize().width,
                screen.adopt.getPreferredSize().height, screen.adopt.getToolTipText(),
                screen.adopt.getAccessibleContext().getAccessibleName()));
        addDog("바둑이", 0);
        assertFalse(List.of(screen.chips.getComponents()).contains(screen.adopt));
    }

    /** 칩 줄은 방 안 (14, 12)이고 폭은 알맞은 폭과 방 폭 - 28 가운데 작은 쪽이다. */
    @Test
    void eChip4Place() {
        Snap.layOut(screen, 804, 700);
        assertEquals(new Rectangle(14, 12, screen.chips.getPreferredSize().width, 49), screen.chips.getBounds());
        data.getPets().get(0).setName("WWWWWWWWWW");
        addDog("WWWWWWWWWW", 0);
        Snap.layOut(screen, 804, 700);
        assertTrue(screen.chips.getPreferredSize().width > 484);
        assertEquals(new Rectangle(14, 12, 484, 49), screen.chips.getBounds());
    }

    /**
     * 프로토타입과 일부러 다름(O3 잠정): 둘째 칩이 줄에 들지 않으면 칩 모두 얼굴 그림을 빼 둘째 칩이 첫 줄에 남는다. 가운데 줄 804는 앱 창 안
     * 1000, 788은 창 안 984(창 틀 양옆 8의 짐작)다.
     */
    @Test
    void eChip5NarrowFaces() {
        data.getPets().get(0).setName("WWWWWWWWWW");
        addDog("WWWWWWWWWW", 0);
        Snap.layOut(screen, 804, 700);
        assertEquals(List.of(234, 250, 0), List.of(chip(0).getWidth(), chip(1).getX(), chip(1).getY()));
        Snap.layOut(screen, 788, 700);
        assertEquals(List.of(194, 210, 0, 412), List.of(chip(0).getWidth(), chip(1).getX(), chip(1).getY(),
                screen.chips.getWidth()));
        Snap.layOut(screen, 804, 700);
        assertEquals(234, chip(1).getWidth());
    }

    /** "+"는 아직 없는 종류로 창을 띄우고 데려오기면 이름 칸의 글로 데려온다(T-PET-1의 화면 몫). 둘 다 있으면 띄우지 않는다. */
    @Test
    void eAdopt8Open() {
        screen.showAdopt = (d, pane) -> {
            shown.add(d);
            d.name.setText(" ");
            d.ok.doClick(0);
        };
        screen.adopt.doClick(0);
        assertEquals(List.of(PetKind.DOG, "강아지 데려오기"), List.of(shown.get(0).kind, shown.get(0).head.getText()));
        assertEquals(List.of(2, PetKind.DOG, "바둑이", 1), List.of(data.getPets().size(), data.getActiveKind(),
                data.pet(PetKind.DOG).getName(), store.saves));
        assertFalse(List.of(screen.chips.getComponents()).contains(screen.adopt));
        screen.openAdopt();
        assertEquals(1, shown.size());
        data.clearPets();
        data.addPet(new PetState(PetKind.DOG, "초코"));
        screen.openAdopt();
        assertEquals(PetKind.CAT, shown.get(1).kind);
        assertEquals("나비", data.pet(PetKind.CAT).getName());
    }

    /** 취소, 창 닫기(값 null), 아무것도 누르지 않고 닫힘은 데려오지 않고 저장하지 않는다. */
    @Test
    void eAdopt9CancelAndClose() {
        List<BiConsumer<AdoptDialog, JOptionPane>> answers = List.of(
                (d, pane) -> d.cancel.doClick(0), (d, pane) -> pane.setValue(null), (d, pane) -> { });
        for (var answer : answers) {
            screen.showAdopt = answer;
            screen.adopt.doClick(0);
            assertEquals(List.of(1, 0), List.of(data.getPets().size(), store.saves));
        }
    }

    /** 프로토타입과 일부러 다름(O6 잠정): 데려오기 저장에 실패하면 쓴 이름을 둔 채 같은 창을 다시 띄운다. */
    @Test
    void eAdopt10SaveFailed() {
        store.failing = true;
        List<String> names = new ArrayList<>();
        screen.showAdopt = (d, pane) -> {
            shown.add(d);
            names.add(d.name.getText());
            if (shown.size() == 1) {
                d.name.setText("초코");
            } else {
                store.failing = false;
            }
            d.ok.doClick(0);
        };
        screen.adopt.doClick(0);
        assertEquals(List.of("", "초코"), names);
        assertTrue(shown.get(0) == shown.get(1));
        assertEquals(List.of(2, "초코", 1), List.of(data.getPets().size(), data.pet(PetKind.DOG).getName(), store.saves));
        assertEquals(List.of("펫 데려오기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    /** 다시 띄운 창의 취소는 아무것도 하지 않고 창을 더 띄우지 않는다. */
    @Test
    void eAdopt10CancelAfterFail() {
        store.failing = true;
        screen.showAdopt = (d, pane) -> {
            shown.add(d);
            (shown.size() == 1 ? d.ok : d.cancel).doClick(0);
        };
        screen.adopt.doClick(0);
        assertEquals(List.of(2, 1, 0), List.of(shown.size(), data.getPets().size(), store.saves));
    }
}
