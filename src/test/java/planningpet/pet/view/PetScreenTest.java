package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.pet.view.CharacterScreenTest.done;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Pill;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.schedule.model.Tasks;
import planningpet.shop.model.ItemId;

/**
 * 나의 방 화면 틀, 머리 카드, 펫 칩, 데려오기 잇기, 펫 패널. 번호는 docs/porting/room.md S7i, S7i2, S7j 2절이다. 창은 띄우지 않고 띄우는
 * 함수를 바꿔 끼운다.
 */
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

    private Pill tab(int i) {
        return (Pill) screen.petTabs.getComponent(i);
    }

    /** d로 만든 나의 방 화면(일정이 든 앱 데이터를 쓸 때). */
    private static PetScreen screen(AppData d) {
        AppController c = new AppController(d, new MemoryStore(), e -> { });
        return new PetScreen(d, c, new PetController(d, c));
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

    /** 펫 탭은 펫 칩과 같은 글이고 패널 안 폭 246을 똑같이 나눈다(사이 8). 누르면 그 펫을 고른다. */
    @Test
    void ePanel1PetTabs() {
        Snap.layOut(screen, 804, 700);
        assertEquals(new Rectangle(0, 0, 246, 49), tab(0).getBounds());
        assertEquals(List.of("나비", "고양이", "Lv. 1", true), List.of(tab(0).getText(), tab(0).small(), tab(0).second(),
                tab(0).isSelected()));
        addDog("바둑이", 130);
        Snap.layOut(screen, 804, 700);
        assertEquals(List.of(new Rectangle(0, 0, 119, 49), new Rectangle(127, 0, 119, 49)),
                List.of(tab(0).getBounds(), tab(1).getBounds()));
        assertEquals(List.of("바둑이", "강아지", "Lv. 3", false), List.of(tab(1).getText(), tab(1).small(), tab(1).second(),
                tab(1).isSelected()));
        tab(1).doClick(0);
        assertEquals(List.of(PetKind.DOG, 1, false, true), List.of(data.getActiveKind(), store.saves, tab(0).isSelected(),
                tab(1).isSelected()));
    }

    /** 그림에서 칠한(투명하지 않은) 픽셀 수. */
    private static long painted(BufferedImage im) {
        return Arrays.stream(Snap.pixels(im)).filter(c -> c >>> 24 != 0).count();
    }

    /** 흰 카드 왼쪽 초상 104는 저장된 자세, 장신구, 단계로 그린다. 하나씩 바꾸면 그림이 바뀌고 3단계는 더 크다. */
    @Test
    void ePanel2Portrait() {
        Snap.layOut(screen, 804, 700);
        assertEquals(new Rectangle(0, 0, 246, 120), screen.whoCard.getBounds());
        assertEquals(List.of(new Rectangle(8, 6, 226, 104), new Rectangle(0, 0, 104, 104)),
                List.of(screen.portrait.getParent().getBounds(), screen.portrait.getBounds()));
        int[] sit = Snap.pixels(Snap.paint(screen.portrait, 104, 104));
        PetState cat = data.activePet();
        cat.setPose(Pose.SLEEP);
        int[] sleep = Snap.pixels(Snap.paint(screen.portrait, 104, 104));
        assertFalse(Arrays.equals(sit, sleep), "자세");
        cat.setWear(Map.of(Slot.HAT, WearId.STRAW_HAT));
        assertFalse(Arrays.equals(sleep, Snap.pixels(Snap.paint(screen.portrait, 104, 104))), "밀짚모자");
        long small = painted(Snap.paint(screen.portrait, 104, 104));
        cat.setExp(1600);
        assertTrue(painted(Snap.paint(screen.portrait, 104, 104)) > small, "3단계");
    }

    /** 이름 줄(발자국 16, 굵은 15, 작은 종류 11), "Lv. n"(아주 굵은 26), 경험치 글(12)과 막대(높이 10). 06 10번의 글이다. */
    @Test
    void ePanel3NameLevelExp() {
        assertEquals(List.of("나비", "고양이", "Lv. 1", "경험치 0 / 50", 0.0), List.of(screen.name.getText(),
                screen.kindTag.getText(), screen.level.getText(), screen.expText.getText(), screen.expBar.ratio()));
        assertEquals(List.of(Theme.bold(15), Theme.font(11), Theme.heavy(26), Theme.font(12)), List.of(screen.name.getFont(),
                screen.kindTag.getFont(), screen.level.getFont(), screen.expText.getFont()));
        assertEquals(List.of(16, 6, Theme.INK_SUB, Theme.INK_SUB), List.of(screen.name.getIcon().getIconWidth(),
                screen.name.getIconTextGap(), screen.kindTag.getForeground(), screen.expText.getForeground()));
        assertEquals(10, screen.expBar.getPreferredSize().height);
        data.activePet().setExp(80);
        screen.refresh();
        assertEquals(List.of("Lv. 2", "경험치 30 / 80", 0.375), List.of(screen.level.getText(), screen.expText.getText(),
                screen.expBar.ratio()));
        data.activePet().setExp(1600);
        screen.refresh();
        assertEquals(List.of("Lv. 10", "최고 레벨", 1.0), List.of(screen.level.getText(), screen.expText.getText(),
                screen.expBar.ratio()));
    }

    /** 탭은 상태, 꾸미기, 정보 차례(글 12)이고 처음은 꾸미기(장신구 칸)다. 상태를 누르면 상태 글이고 다시 채워도 남는다. */
    @Test
    void ePanel4InfoTabs() {
        assertEquals(List.of("상태", "꾸미기", "정보"), Arrays.stream(screen.infoTabs).map(Pill::getText).toList());
        assertEquals(Theme.bold(12), screen.infoTabs[0].getFont());
        assertEquals(List.of(false, true, false), Arrays.stream(screen.infoTabs).map(Pill::isSelected).toList());
        assertEquals(List.of(false, true, false), List.of(screen.stateText.isVisible(), screen.slots.isVisible(),
                screen.infoText.isVisible()));
        screen.infoTabs[0].doClick(0);
        screen.refresh();
        assertEquals(List.of(true, false), List.of(screen.infoTabs[0].isSelected(), screen.infoTabs[1].isSelected()));
        assertEquals(List.of(true, false, false), List.of(screen.stateText.isVisible(), screen.slots.isVisible(),
                screen.infoText.isVisible()));
    }

    /** 상태 글: 오늘 끝낸 일(펫을 가리지 않음), 06 27번의 친밀도와 함께한 날(고른 펫). 값만 굵게, 글 13이다. */
    @Test
    void ePanel8StateText() {
        PetScreen s = screen(Apps.data("2026-11-16T10:00", done("a", 16, PetKind.CAT), done("b", 16, PetKind.CAT),
                done("c", 16, PetKind.DOG), done("d", 15, PetKind.CAT), Tasks.task("e", Tasks.d(16)).task()));
        assertEquals("<html>오늘 끝낸 일 <b>3개</b><br>친밀도 <b>7%</b><br>함께한 날 <b>2일</b></html>", s.stateText.getText());
        assertEquals(Theme.font(13), s.stateText.getFont());
        assertEquals("<html>오늘 끝낸 일 <b>0개</b><br>친밀도 <b>0%</b><br>함께한 날 <b>0일</b></html>", screen.stateText.getText());
    }

    /** 정보 글: 종류와 굵은 이름(꺾쇠와 &는 글자 그대로), 둘째 줄 자세. */
    @Test
    void ePanel9InfoText() {
        assertEquals("<html>고양이 <b>나비</b><br>자세 앉기</html>", screen.infoText.getText());
        data.activePet().setName("<b>콩</b>&");
        data.activePet().setPose(Pose.SLEEP);
        screen.refresh();
        assertEquals("<html>고양이 <b>&lt;b&gt;콩&lt;/b&gt;&amp;</b><br>자세 자기</html>", screen.infoText.getText());
        assertEquals(Theme.font(13), screen.infoText.getFont());
    }

    /** 장신구 칸 하나를 56x58로 그린다. */
    private BufferedImage slotImage(int i) {
        return Snap.paint((JComponent) screen.slots.getComponent(i), 56, 58);
    }

    /** 장신구 칸 넷(칸마다 56x58). 입은 칸은 MINT_PALE 바탕과 MINT 테두리 2, 안 입은 칸은 흰 바탕과 CARD_EDGE 테두리 1이다. */
    @Test
    void ePanel5Slots() {
        assertEquals(4, screen.slots.getComponentCount());
        assertEquals(List.of(56, 58), List.of(screen.slots.getComponent(0).getPreferredSize().width,
                screen.slots.getComponent(0).getPreferredSize().height));
        BufferedImage neck = slotImage(0);
        assertEquals(List.of(Theme.MINT_PALE.getRGB(), Theme.MINT.getRGB()), List.of(neck.getRGB(28, 5), neck.getRGB(28, 1)));
        assertTrue(neck.getRGB(28, 2) != Theme.MINT_PALE.getRGB(), "테두리 2");
        for (int i = 1; i < 4; i++) {
            BufferedImage empty = slotImage(i);
            assertEquals(List.of(Theme.CARD_TOP.getRGB(), Theme.CARD_EDGE.getRGB(), Theme.CARD_TOP.getRGB()),
                    List.of(empty.getRGB(28, 5), empty.getRGB(28, 1), empty.getRGB(28, 2)), "칸 " + i);
        }
    }

    /** 칸 툴팁은 목걸이, 액세서리, 모자, 의상 차례로 "{칸}: {장신구}", 안 입은 칸은 "안 입었어요"다. */
    @Test
    void ePanel6SlotTips() {
        data.activePet().setWear(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.STRAW_HAT));
        screen.refresh();
        assertEquals(List.of("목걸이: 기본 목걸이", "액세서리: 안 입었어요", "모자: 밀짚모자", "의상: 안 입었어요"),
                Arrays.stream(screen.slots.getComponents()).map(c -> ((JComponent) c).getToolTipText()).toList());
    }

    /** 장신구 칸과 "{이름} 꾸미기"(굵은 12, 게임패드 16)를 누르면 캐릭터 창을 꾸미기 탭으로 여는 함수를 부른다. 데이터는 바꾸지 않는다. */
    @Test
    void ePanel7Opens() {
        List<String> opened = new ArrayList<>();
        screen.openCharacter = () -> opened.add("꾸미기");
        ((JButton) screen.slots.getComponent(2)).doClick(0);
        assertEquals(List.of(List.of("꾸미기"), 0), List.of(opened, store.saves));
        assertEquals(List.of("나비 꾸미기", Theme.bold(12), 16, new Insets(6, 10, 8, 10)), List.of(screen.dressButton.getText(),
                screen.dressButton.getFont(), screen.dressButton.getIcon().getIconWidth(), screen.dressButton.getInsets()));
        screen.dressButton.doClick(0);
        assertEquals(List.of(List.of("꾸미기", "꾸미기"), 0), List.of(opened, store.saves));
    }

    /** 이름을 바꾸면(알림으로 다시 채움) 펫 탭, 이름 줄, "{이름} 꾸미기"가 바뀐다. */
    @Test
    void ePanel10Rename() {
        new PetController(data, app).rename(PetKind.CAT, "치즈");
        assertEquals(List.of("치즈", "치즈", "치즈 꾸미기"), List.of(tab(0).getText(), screen.name.getText(),
                screen.dressButton.getText()));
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

    /** 창이 열린 사이 다른 앱이 데려온 강아지를 이 앱이 읽었으면 창은 닫히고 다시 뜨지 않는다(06 22번, S268). */
    @Test
    void eAdopt11AdoptedMeanwhile() {
        screen.showAdopt = (d, pane) -> {
            shown.add(d);
            if (shown.size() == 1) {
                data.addPet(new PetState(PetKind.DOG, "초코"));
                d.ok.doClick(0);
            }
        };
        screen.adopt.doClick(0);
        assertEquals(List.of(1, "초코", PetKind.CAT, 0), List.of(shown.size(), data.pet(PetKind.DOG).getName(),
                data.getActiveKind(), store.saves));
        assertEquals(List.of(), errors);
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

    /**
     * 프로토타입과 일부러 다름(O3 잠정): 펫 탭 하나라도 얼굴 그림을 둔 채 들지 않으면 탭 모두 얼굴 그림을 뺀다. 펫 패널 270(탭 119)에서
     * 나비 126, 바둑이 137이 86, 97이 되고, 360(탭 164)에서는 그림을 둔다. 방의 펫 칩은 그대로다.
     */
    @Test
    void ePanel11NarrowTabFaces() {
        addDog("바둑이", 0);
        Snap.layOut(screen, 804, 700);
        assertEquals(List.of(86, 97, 126), List.of(tab(0).getPreferredSize().width, tab(1).getPreferredSize().width,
                chip(0).getPreferredSize().width));
        Snap.layOut(screen, 1440, 700);
        assertEquals(List.of(164, 126, 137), List.of(tab(0).getWidth(), tab(0).getPreferredSize().width,
                tab(1).getPreferredSize().width));
    }

    /** 프로토타입과 일부러 다름(O3 잠정): 이름 줄에 들지 않는 이름은 끝을 "…"로 줄이고 툴팁에 전체 이름을 보인다. 작은 종류는 첫 줄에 남는다. */
    @Test
    void ePanel12NarrowName() {
        data.activePet().setName("가나다라마바사아자차");
        screen.refresh();
        Snap.layOut(screen, 804, 700);
        assertEquals(List.of("가나다…", "가나다라마바사아자차", 0), List.of(screen.name.getText(), screen.name.getToolTipText(),
                screen.kindTag.getY() / 10));
        Snap.layOut(screen, 1440, 700);
        assertEquals(List.of("가나다라마바사아자차", true), List.of(screen.name.getText(), screen.name.getToolTipText() == null));
    }

    /**
     * 프로토타입과 일부러 다름(E-PANEL-13, docs/porting/README.md 4절 S7k, 잠정): 펫 패널 270(탭 78)에서 "꾸미기"가 아이콘을 둔 채 들지 않아 탭 셋 모두 아이콘을
     * 빼고(꾸미기 84가 60) 글을 줄이지 않는다. 패널 360(탭 108)에서는 아이콘을 둔다.
     */
    @Test
    void ePanel13NarrowInfoTabs() {
        Snap.layOut(screen, 804, 700);
        assertEquals(List.of(78, 60, 50, 50), List.of(screen.infoTabs[1].getWidth(), screen.infoTabs[1].getPreferredSize().width,
                screen.infoTabs[0].getPreferredSize().width, screen.infoTabs[2].getPreferredSize().width));
        Snap.layOut(screen, 1440, 700);
        assertEquals(List.of(108, 84, 74), List.of(screen.infoTabs[1].getWidth(), screen.infoTabs[1].getPreferredSize().width,
                screen.infoTabs[0].getPreferredSize().width));
    }

    /** 흰 카드 안에서 part의 자리. */
    private Rectangle at(Component part) {
        return SwingUtilities.convertRectangle(part.getParent(), part.getBounds(), screen.whoCard);
    }

    /** D-155: 가운데 줄이 349보다 낮으면 흰 카드의 이름 줄과 레벨, 경험치 글과 막대가 한 줄씩이고 초상은 이름 줄이 드는 만큼만 커진다. 744, 760은 창 안 984, 1000이다. */
    @Test
    void ePanel14LowHead() {
        Object[][] cases = {{"나비", 744, 511, 48, "나비"}, {"나비", 760, 529, 66, "나비"}, {"나비", 880, 596, 85, "나비"},
            {"바둑이", 760, 529, 66, "바둑이"}, {"바둑이", 880, 596, 72, "바둑이"}, {"초코우유", 760, 529, 59, "초코우유"},
            {"가나다라마", 744, 511, 48, "가나다…"}, {"가나다라마", 880, 596, 48, "가나다…"}, {"나비", 1200, 596, 104, "나비"},
            {"가나다라마바사아자차", 760, 529, 48, "가나다…"}};
        for (Object[] c : cases) {
            String id = Arrays.toString(c);
            data.activePet().setName((String) c[0]);
            screen.refresh();
            Snap.layOut(screen, (int) c[1], (int) c[2]);
            assertEquals(new Dimension((int) c[3] + 4, (int) c[3]), screen.portrait.getSize(), id);
            assertEquals(List.of(c[4], Theme.heavy(17), 4 + (int) c[3] + 6), List.of(screen.name.getText(), screen.level.getFont(),
                    screen.whoCard.getHeight()), id);
            Rectangle name = at(screen.name);
            Rectangle kind = at(screen.kindTag);
            Rectangle level = at(screen.level);
            Rectangle exp = at(screen.expText);
            Rectangle bar = at(screen.expBar);
            assertTrue(kind.y < name.y + name.height && name.x + name.width + 5 <= kind.x && kind.x + kind.width + 6 <= level.x, id);
            assertTrue(Math.max(name.y + name.height, level.y + level.height) <= exp.y && exp.y <= bar.y
                    && bar.y + bar.height <= exp.y + exp.height && bar.width >= 40, id + bar);
            for (JComponent full : List.of(screen.name, screen.kindTag, screen.level, screen.expText)) {
                assertTrue(full.getWidth() >= full.getPreferredSize().width && full.getHeight() >= full.getPreferredSize().height, id);
                assertTrue(new Rectangle(full.getParent().getSize()).contains(full.getBounds()), id);
            }
        }
        for (int h : new int[] {597, 511, 597}) {
            Snap.layOut(screen, 880, h);
            assertEquals(List.of(h == 597 ? new Dimension(104, 104) : new Dimension(52, 48), Theme.heavy(h == 597 ? 26 : 17)),
                    List.of(screen.portrait.getSize(), screen.level.getFont()));
        }
        assertEquals(120, screen.whoCard.getHeight());
    }

    /** D-155: 어떤 폭과 높이에서도 이름 줄이 초상 48일 때보다 덜 보이지 않고, 종류 글의 조각이 남지 않는다. */
    @Test
    void ePanel15NameNeverShrinksForPortrait() {
        for (String full : List.of("나", "나비", "바둑이", "초코우유", "가나다라마", "WWWWWWWWWW", "가나다라마바사아자차")) {
            for (int exp : new int[] {0, 1600}) {
                data.activePet().setName(full);
                data.activePet().setExp(exp);
                screen.refresh();
                for (int w : new int[] {744, 760, 880, 1200, 1440}) {
                    Snap.layOut(screen, w, 511);
                    String least = screen.name.getText();
                    for (int h = 511; h < 597; h += 5) {
                        Snap.layOut(screen, w, h);
                        String id = full + " " + exp + " " + w + "x" + h;
                        assertEquals(least, screen.name.getText(), id);
                        assertTrue(new Rectangle(screen.kindTag.getParent().getSize()).contains(screen.kindTag.getBounds()), id);
                        assertTrue(screen.portrait.getHeight() >= 48 && screen.portrait.getHeight() <= 104, id);
                    }
                }
            }
        }
    }

    /** D-155: 가장 작은 창에서 펫이 하나든 둘이든 장신구 네 칸(작은 쪽 40 이상), 상태 세 줄, 정보 두 줄, 단추가 겹치지 않고 다 보인다. */
    @Test
    void ePanel16LowPanelShowsAll() {
        for (int pets = 1; pets <= 2; pets++) {
            for (int[] size : new int[][] {{744, 511}, {760, 529}, {880, 596}, {744, 511}}) {
                for (int tab : new int[] {1, 0, 2}) {
                    screen.infoTabs[tab].doClick();
                    Snap.layOut(screen, size[0], size[1]);
                    String id = pets + " " + Arrays.toString(size) + " " + tab;
                    Component row = screen.infoTabs[0].getParent();
                    Component body = screen.tabBody;
                    assertEquals(43, screen.petTabs.getHeight(), id);
                    assertEquals(List.of(9, 43 + 9 + 7), List.of(screen.petTabs.getY(), screen.whoCard.getParent().getY()), id);
                    assertEquals(row.getPreferredSize().height, row.getHeight(), id);
                    assertEquals(screen.dressButton.getPreferredSize().height, screen.dressButton.getHeight(), id);
                    assertTrue(screen.dressButton.getY() >= body.getY() + body.getHeight() && row.getY() + row.getHeight() <= body.getY(), id);
                    for (Component slot : screen.slots.getComponents()) {
                        assertTrue(tab != 1 || Math.min(slot.getWidth(), slot.getHeight()) >= 40, id + slot.getBounds());
                    }
                    for (JComponent text : List.of(screen.stateText, screen.infoText)) {
                        assertTrue(!text.isVisible() || text.getHeight() >= text.getPreferredSize().height, id + text.getBounds());
                    }
                    Rectangle end = SwingUtilities.convertRectangle(screen.dressButton.getParent(), screen.dressButton.getBounds(), screen.side);
                    assertEquals(screen.side.getHeight() - 11, end.y + end.height, id);
                }
            }
            Snap.layOut(screen, 880, 597);
            assertEquals(List.of(49, 12, new Insets(12, 12, 14, 12)), List.of(screen.petTabs.getHeight(), screen.petTabs.getY(), screen.side.getInsets()));
            if (pets == 1) {
                addDog("바둑이", 0);
            }
        }
    }
}
