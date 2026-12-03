package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Images;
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
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;

/**
 * 캐릭터 창의 왼쪽 열(펫 탭, 화살표, 큰 펫 무대, 자세 칸)과 오른쪽 카드, 이름 변경 창. 번호는 docs/porting/character.md S8e, S8e2,
 * S8f, S8h 2절. 고양이 나비(경험치 0)를 고른 앱 데이터에서 시작한다.
 */
@ExtendWith(ThemeOn.class)
class CharacterScreenTest {
    /** 일정이 든 데이터가 필요한 테스트는 screen() 전에 바꾼다. */
    AppData data = Apps.data("2026-11-18T10:00");
    final MemoryStore store = new MemoryStore();
    final List<String> errors = new ArrayList<>();
    AppController app;
    /** 이름 변경 창이 받은 제목. 창은 띄우지 않고 칸에 typed를 쓴 뒤 answer 단추를 고른 것으로 본다. */
    final List<String> asked = new ArrayList<>();
    String typed;
    int answer;

    /** 강아지 바둑이(경험치 0)를 더하고 창 안을 만들어 그린 상태로 돌려준다. */
    CharacterScreen withDog() {
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        return screen();
    }

    CharacterScreen screen() {
        app = new AppController(data, store, errors::add);
        CharacterScreen s = new CharacterScreen(data, new PetController(data, app));
        s.refresh();
        return s;
    }

    CharacterScreen renaming() {
        CharacterScreen s = screen();
        s.ask = (title, pane) -> {
            asked.add(title);
            CharacterScreen.nameField(pane).setText(typed);
            return answer;
        };
        return s;
    }

    static List<Pill> tabs(CharacterScreen s) {
        List<Pill> out = new ArrayList<>();
        for (Component c : s.petTabs.getComponents()) {
            out.add((Pill) c);
        }
        return out;
    }

    static String tab(Pill p) {
        return p.getText() + " " + p.small() + " " + p.second() + " " + p.isSelected();
    }

    static String size(Pill p) {
        return p.getPreferredSize().width + "x" + p.getPreferredSize().height;
    }

    /** 창 밖에서 같은 글로 만든 펫 탭의 크기. Pill은 내용 크기를 알맞은 크기로 내 setPreferredSize(폭 200 이상)가 먹지 않는다. */
    static String alone(String name, PetKind kind, int level) {
        return size(new Pill(name, null, 16).small(kind.label()).smallBelow().picture(PetArt.face(kind, Set.of())).second("Lv. " + level));
    }

    @Test
    void eChr1OneAndTwoTabs() {
        List<Pill> one = tabs(screen());
        assertEquals(List.of("나비 고양이 Lv. 1 true"), one.stream().map(CharacterScreenTest::tab).toList());
        assertEquals(List.of(alone("나비", PetKind.CAT, 1)), one.stream().map(CharacterScreenTest::size).toList());
        assertTrue(one.get(0).getPreferredSize().width < 200);
        assertEquals(58, one.get(0).getPreferredSize().height);
        data.clearPets();
        PetState dog = new PetState(PetKind.DOG, "가나다라마바사아자차");
        dog.setExp(130);
        data.addPet(dog);
        data.addPet(new PetState(PetKind.CAT, "나비"));
        data.setActiveKind(PetKind.DOG);
        List<Pill> two = tabs(screen());
        assertEquals(List.of("나비 고양이 Lv. 1 false", "가나다라마바사아자차 강아지 Lv. 3 true"),
                two.stream().map(CharacterScreenTest::tab).toList());
        assertEquals(List.of(alone("나비", PetKind.CAT, 1), alone(dog.getName(), PetKind.DOG, 3)),
                two.stream().map(CharacterScreenTest::size).toList());
    }

    @Test
    void eChr2PressTab() {
        CharacterScreen s = withDog();
        Pill cat = tabs(s).get(0);
        cat.doClick(0);
        assertEquals(List.of(PetKind.CAT, 0), List.of(data.getActiveKind(), store.saves));
        assertNotSame(cat, tabs(s).get(0));
        assertTrue(tabs(s).get(0).isSelected());
        tabs(s).get(1).doClick(0);
        assertEquals(List.of(PetKind.DOG, 1), List.of(data.getActiveKind(), store.saves));
        assertEquals(List.of(false, true), tabs(s).stream().map(Pill::isSelected).toList());
    }

    @Test
    void eChr3ArrowsDimWithOnePet() {
        CharacterScreen one = screen();
        assertEquals(List.of(false, false), List.of(one.prevPet.isEnabled(), one.nextPet.isEnabled()));
        assertEquals(List.of("앞 펫", "다음 펫"), List.of(one.prevPet.getToolTipText(), one.nextPet.getToolTipText()));
        CharacterScreen two = withDog();
        assertEquals(List.of(true, true), List.of(two.prevPet.isEnabled(), two.nextPet.isEnabled()));
    }

    @Test
    void eChr4ArrowPlaces() {
        CharacterScreen s = screen();
        Snap.layOut(s.stage, 400, 300);
        assertEquals(List.of(new Rectangle(12, 130, 40, 40), new Rectangle(348, 130, 40, 40)),
                List.of(s.prevPet.getBounds(), s.nextPet.getBounds()));
        Snap.layOut(s.stage, 251, 181);
        assertEquals(List.of(new Rectangle(12, 70, 40, 40), new Rectangle(199, 70, 40, 40)),
                List.of(s.prevPet.getBounds(), s.nextPet.getBounds()));
    }

    @Test
    void eChr5PressArrows() {
        CharacterScreen s = withDog();
        s.nextPet.doClick(0);
        assertEquals(List.of(PetKind.DOG, 1), List.of(data.getActiveKind(), store.saves));
        s.nextPet.doClick(0);
        assertEquals(List.of(PetKind.CAT, 2), List.of(data.getActiveKind(), store.saves));
        s.prevPet.doClick(0);
        assertEquals(List.of(PetKind.DOG, 3), List.of(data.getActiveKind(), store.saves));
        assertEquals(List.of(false, true), tabs(s).stream().map(Pill::isSelected).toList());
    }

    static List<JToggleButton> poses(CharacterScreen s) {
        List<JToggleButton> out = new ArrayList<>();
        for (Component c : s.poses.getComponents()) {
            out.add((JToggleButton) c);
        }
        return out;
    }

    @Test
    void eChr6PoseOrderNamesTips() {
        CharacterScreen s = screen();
        List<JToggleButton> p = poses(s);
        assertEquals(List.of("앉기", "자기", "기지개", "밥 먹기", "노래"), p.stream().map(JToggleButton::getText).toList());
        assertEquals(List.of("앉기", "자기", "기지개", "밥 먹기", "노래"), p.stream().map(JToggleButton::getToolTipText).toList());
        assertEquals(new Dimension(0, 100), s.poses.getPreferredSize());
        // 다섯 칸을 그려도 멈추지 않고 첫 칸 가운데가 칠해진다(그림 비교는 하지 않는다).
        Snap.layOut(s.poses, 500, 100);
        assertTrue(Snap.paint(s.poses).getRGB(45, 50) >>> 24 > 0);
    }

    @Test
    void eChr7SelectedPose() {
        data.activePet().setPose(Pose.EAT);
        assertEquals(List.of(false, false, false, true, false), poses(screen()).stream().map(JToggleButton::isSelected).toList());
    }

    @Test
    void eChr8PressPose() {
        CharacterScreen s = screen();
        poses(s).get(1).doClick(0);
        assertEquals(List.of(Pose.SLEEP, 1), List.of(data.activePet().getPose(), store.saves));
        assertEquals(List.of(false, true, false, false, false), poses(s).stream().map(JToggleButton::isSelected).toList());
        poses(s).get(1).doClick(0);
        assertEquals(List.of(Pose.SLEEP, 2), List.of(data.activePet().getPose(), store.saves));
        assertTrue(poses(s).get(1).isSelected());
        store.failing = true;
        poses(s).get(2).doClick(0);
        assertEquals(List.of(Pose.SLEEP, 2), List.of(data.activePet().getPose(), store.saves));
        assertEquals(List.of(false, true, false, false, false), poses(s).stream().map(JToggleButton::isSelected).toList());
        assertEquals(List.of("자세 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void eChr9DraftFollowsPet() {
        PetState dog = new PetState(PetKind.DOG, "바둑이");
        dog.setWear(Map.of(Slot.HAT, WearId.BERET));
        data.addPet(dog);
        CharacterScreen s = screen();
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), s.draft);
        s.draft.put(Slot.HAT, WearId.STRAW_HAT);
        s.refresh();
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.STRAW_HAT), s.draft);
        // 입혀 본 것이 있어 화살표가 먼저 묻는다(S8g2 E-LEAVE-6). 버리기를 고른다.
        s.ask = (title, pane) -> 1;
        s.nextPet.doClick(0);
        assertEquals(Map.of(Slot.HAT, WearId.BERET), s.draft);
        s.prevPet.doClick(0);
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), s.draft);
    }

    @Test
    void eChr10BigPetBoxAndGround() {
        assertEquals(List.of(222, 270), List.of(CharacterScreen.petSize(400, 300), CharacterScreen.ground(300)));
        assertEquals(List.of(186, 360), List.of(CharacterScreen.petSize(300, 400), CharacterScreen.ground(400)));
        PetState cat = data.activePet();
        assertEquals(126, CharacterScreen.drawnHeight(cat, 222));
        cat.setExp(990);
        cat.setPose(Pose.SLEEP);
        assertEquals(180, CharacterScreen.drawnHeight(cat, 222));
        // 방 그림, 러그, 펫, 털실 공, 하트를 그려도 멈추지 않고 무대 가운데가 칠해진다(그림 비교는 하지 않는다).
        assertTrue(Snap.paint(screen().stage, 400, 300).getRGB(200, 150) >>> 24 > 0);
    }

    /** 방 그림은 넘치는 높이의 65%를 위에서 자른다. 프로토타입과 일부러 다름(docs/porting/README.md 4절 S8c2, 디자인 시스템 6절). */
    @Test
    void eChr12RoomCropsTop() {
        assertEquals(new Rectangle(0, -65, 600, 400), Images.coverBox(Images.ROOM, 0, 0, 600, 300, CharacterScreen.ROOM_TOP));
        assertEquals(new Rectangle(-25, 0, 450, 300), Images.coverBox(Images.ROOM, 0, 0, 400, 300, CharacterScreen.ROOM_TOP));
    }

    /** 펫 탭 줄이 왼쪽 열 폭을 나눈다. 프로토타입과 일부러 다름(docs/porting/README.md 4절 S8e). 304는 최소 창의 왼쪽 열 폭이다. */
    @Test
    void eChr11TabsShareLeftColumn() {
        CharacterScreen one = screen();
        Snap.layOut(one.left, 304, 400);
        assertEquals(List.of(new Rectangle(0, 0, 304, 58)), tabs(one).stream().map(Pill::getBounds).toList());
        CharacterScreen two = withDog();
        Snap.layOut(two.left, 304, 400);
        assertEquals(new Rectangle(0, 0, 304, 58), two.petTabs.getBounds());
        assertEquals(List.of(new Rectangle(0, 0, 148, 58), new Rectangle(156, 0, 148, 58)),
                tabs(two).stream().map(Pill::getBounds).toList());
    }

    /** D-155: 가장 작은 창(왼쪽 열 304)에서 펫이 둘이어도 두세 글자 이름이 다 보인다. 종류는 레벨 옆이다. */
    @Test
    void eChr22WholeNamesInSmallestWindow() {
        CharacterScreen s = withDog();
        Snap.layOut(s.left, 304, 400);
        for (Pill p : tabs(s)) {
            int name = p.getFontMetrics(Theme.bold(16)).stringWidth(p.getText());
            int second = p.getFontMetrics(Theme.bold(15)).stringWidth(p.second()) + 5 + p.getFontMetrics(Theme.font(13)).stringWidth(p.small());
            assertEquals(84 + Math.max(name, second), p.getPreferredSize().width);
            assertTrue(84 + name <= p.getWidth(), p.getText());
            assertTrue(8 + 38 + 8 + second + 8 <= p.getWidth(), p.getText() + " " + second);
        }
    }

    /** 끝낸 할 일 하나. 그날 pet에게 10P와 경험치 10을 주었다. pet이 null이면 보상이 없다. */
    static Task done(String id, int day, PetKind pet) {
        Tasks.Spec t = Tasks.task(id, Tasks.d(day)).done(Tasks.d(day));
        return (pet == null ? t : t.reward(10, 10, Tasks.d(day), pet)).task();
    }

    @Test
    void eChr13NameRowAndLevel() {
        CharacterScreen s = screen();
        assertEquals(List.of("나비", "고양이", "이름 변경", "Lv. 1"),
                List.of(s.name.getText(), s.kindTag.getText(), s.rename.getText(), s.level.getText()));
        assertEquals(List.of(Theme.heavy(22), Theme.font(14), Theme.bold(13), Theme.heavy(30)),
                List.of(s.name.getFont(), s.kindTag.getFont(), s.rename.getFont(), s.level.getFont()));
        assertEquals(List.of(24, 8, 16), List.of(s.name.getIcon().getIconWidth(), s.name.getIconTextGap(),
                s.rename.getIcon().getIconWidth()));
        assertEquals(Theme.INK_SUB, s.kindTag.getForeground());
        assertEquals(420, s.right.getPreferredSize().width);
        PetState dog = new PetState(PetKind.DOG, "바둑이");
        dog.setExp(130);
        data.addPet(dog);
        data.setActiveKind(PetKind.DOG);
        s.refresh();
        assertEquals(List.of("바둑이", "강아지", "Lv. 3"), List.of(s.name.getText(), s.kindTag.getText(), s.level.getText()));
    }

    @Test
    void eChr14BondPill() {
        assertEquals("친밀도 0%", screen().bond.getText());
        data = Apps.data("2026-11-18T10:00", done("a", 17, PetKind.CAT), done("b", 18, PetKind.CAT), done("c", 18, PetKind.CAT),
                done("d", 16, PetKind.DOG));
        CharacterScreen s = screen();
        assertEquals("친밀도 7%", s.bond.getText());
        assertEquals(List.of(new Color(0xD8414E), 16, SwingConstants.LEFT), List.of(s.bond.getForeground(),
                s.bond.getIcon().getIconWidth(), s.bond.getHorizontalTextPosition()));
        assertEquals("경험치를 받은 날이 30일이면 100%예요. 쉬어도 줄지 않아요", s.bond.getToolTipText());
        Snap.layOut(s.bondPill, 120, 30);
        assertEquals(0xFFECEE, Snap.paint(s.bondPill).getRGB(60, 1) & 0xFFFFFF);
        Task[] days = new Task[31];
        for (int i = 0; i < days.length; i++) {
            days[i] = done("t" + i, i - 12, PetKind.CAT);
        }
        data = Apps.data("2026-11-18T10:00", days);
        assertEquals("친밀도 100%", screen().bond.getText());
    }

    @Test
    void eChr15ExpTextAndBar() {
        CharacterScreen s = screen();
        assertEquals(List.of("경험치 0 / 50", 0.0, 12), List.of(s.expText.getText(), s.expBar.ratio(),
                s.expBar.getPreferredSize().height));
        data.activePet().setExp(80);
        s.refresh();
        assertEquals(List.of("경험치 30 / 80", 0.375), List.of(s.expText.getText(), s.expBar.ratio()));
        data.activePet().setExp(1600);
        s.refresh();
        assertEquals(List.of("최고 레벨", 1.0), List.of(s.expText.getText(), s.expBar.ratio()));
    }

    /** 300x84 성장 단계 그림에서 칸마다 바탕 왼쪽 끝 안(칸 x + 13, 가운데 높이)이 연민트인지. 펫 그림과 화살표는 닿지 않는다. */
    static List<Boolean> paleCells(CharacterScreen s) {
        BufferedImage im = Snap.paint(s.stages, 300, 84);
        List<Boolean> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            out.add(im.getRGB(i * 100 + 13, 42) == Theme.MINT_PALE.getRGB());
        }
        return out;
    }

    @Test
    void eChr16GrowthStageNow() {
        CharacterScreen s = screen();
        assertEquals(List.of(true, false, false), paleCells(s));
        data.activePet().setExp(240);
        assertEquals(List.of(false, true, false), paleCells(s));
        data.activePet().setExp(750);
        assertEquals(List.of(false, false, true), paleCells(s));
        assertEquals(new Dimension(0, 84), s.stages.getPreferredSize());
        assertEquals("레벨 1~3, 4~6, 7~10에서 자라요", s.stages.getToolTipText());
    }

    @Test
    void eChr17StateText() {
        PetState cat = new PetState(PetKind.CAT, "나비");
        cat.setExp(20);
        data = Apps.data("2026-11-18T10:00", done("a", 18, PetKind.CAT), done("b", 18, PetKind.CAT), done("c", 18, PetKind.DOG),
                Tasks.task("d", Tasks.d(18)).task(), done("e", 17, PetKind.CAT));
        data.clearPets();
        data.addPet(cat);
        assertEquals("<html>오늘 끝낸 일 <b>3개</b><br><br>친밀도 <b>7%</b> (함께한 날 2일)<br><br>누적 경험치 <b>20</b></html>",
                screen().stateText.getText());
    }

    @Test
    void eChr18InfoText() {
        PetState cat = data.activePet();
        cat.setName("<b>콩</b>&");
        cat.setPose(Pose.EAT);
        cat.setWear(Map.of(Slot.HAT, WearId.STRAW_HAT, Slot.NECK, WearId.BASIC_NECKLACE));
        CharacterScreen s = screen();
        assertEquals("<html>종류 <b>고양이</b><br><br>이름 <b>&lt;b&gt;콩&lt;/b&gt;&amp;</b><br><br>자세 <b>밥 먹기</b><br><br>입은 장신구 "
                + "<b>기본 목걸이, 밀짚모자</b></html>", s.infoText.getText());
        cat.setWear(Map.of());
        s.refresh();
        assertTrue(s.infoText.getText().endsWith("입은 장신구 <b>없음</b></html>"));
    }

    /** 탭 글, 고른 탭, 보이는 내용 판(상태 글, 꾸미기 판, 정보 글 차례). */
    static String tabs3(CharacterScreen s) {
        return Arrays.stream(s.tabs).map(t -> t.getText() + (t.isSelected() ? "*" : "")).toList() + " " + s.tab() + " "
                + List.of(s.stateText.isVisible(), s.dress.isVisible(), s.infoText.isVisible());
    }

    @Test
    void eChr19SwitchTabs() {
        CharacterScreen s = screen();
        assertEquals("[상태*, 꾸미기, 정보] 상태 [true, false, false]", tabs3(s));
        s.tabs[2].doClick(0);
        assertEquals("[상태, 꾸미기, 정보*] 정보 [false, false, true]", tabs3(s));
        s.tabs[1].doClick(0);
        assertEquals("[상태, 꾸미기*, 정보] 꾸미기 [false, true, false]", tabs3(s));
        s.tabs[0].doClick(0);
        assertEquals("[상태*, 꾸미기, 정보] 상태 [true, false, false]", tabs3(s));
    }

    @Test
    void eChr20Opened() {
        CharacterScreen s = screen();
        s.tabs[2].doClick(0);
        s.draft.put(Slot.HAT, WearId.STRAW_HAT);
        s.opened(false);
        assertEquals("[상태*, 꾸미기, 정보] 상태 [true, false, false]", tabs3(s));
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), s.draft);
        s.draft.put(Slot.HAT, WearId.STRAW_HAT);
        s.opened(true);
        assertEquals("[상태, 꾸미기*, 정보] 꾸미기 [false, true, false]", tabs3(s));
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE), s.draft);
    }

    /** 이름이 단추 앞까지 들어가지 않으면 줄이고 툴팁에 전체 이름. 프로토타입과 일부러 다름(docs/porting/README.md 4절 S8f). 388은 오른쪽 카드 안 폭. */
    @Test
    void eChr21LongNameFits() {
        data.activePet().setName("가나다라마바사아자차");
        CharacterScreen s = screen();
        Snap.layOut(s.nameLine, 388, 31);
        assertEquals("가나다라마바사아자차", s.name.getText());
        assertEquals(null, s.name.getToolTipText());
        data.activePet().setName("WWWWWWWWWW");
        s.refresh();
        Snap.layOut(s.nameLine, 388, 31);
        assertTrue(s.name.getText().endsWith("…"), s.name.getText());
        assertEquals("WWWWWWWWWW", s.name.getToolTipText());
        Rectangle tag = SwingUtilities.convertRectangle(s.kindTag.getParent(), s.kindTag.getBounds(), s.nameLine);
        assertTrue(tag.x + tag.width <= s.rename.getX(), tag + " " + s.rename.getBounds());
    }

    @Test
    void eRename1Pane() {
        JOptionPane pane = CharacterScreen.renamePane(data.activePet());
        JTextField field = CharacterScreen.nameField(pane);
        JLabel hint = (JLabel) ((JPanel) pane.getMessage()).getComponent(1);
        int focus = field.getAncestorListeners().length - new JTextField().getAncestorListeners().length;
        assertEquals(List.of("나비", 12, 1, "10자까지. 비워 두면 나비로 불러요", Theme.INK_DIM, JOptionPane.PLAIN_MESSAGE),
                List.of(field.getText(), field.getColumns(), focus, hint.getText(), hint.getForeground(), pane.getMessageType()));
        assertEquals(List.of(List.of("취소", "저장"), "저장"), List.of(Arrays.asList(pane.getOptions()), pane.getInitialValue()));
        JOptionPane dog = CharacterScreen.renamePane(new PetState(PetKind.DOG, "콩"));
        assertEquals("10자까지. 비워 두면 바둑이로 불러요", ((JLabel) ((JPanel) dog.getMessage()).getComponent(1)).getText());
    }

    @Test
    void eRename2Answers() {
        CharacterScreen s = renaming();
        typed = "보리";
        for (int a : new int[] {0, -1}) {
            answer = a;
            s.rename.doClick(0);
        }
        assertEquals(List.of("나비", 0), List.of(data.activePet().getName(), store.saves));
        answer = 1;
        s.rename.doClick(0);
        assertEquals(List.of("보리", 1, "보리"), List.of(data.activePet().getName(), store.saves, s.name.getText()));
        store.failing = true;
        typed = "콩";
        s.rename.doClick(0);
        assertEquals(List.of("보리", List.of("펫 이름 바꾸기 저장에 실패해서 바꾸기 전으로 돌렸어요.")), List.of(data.activePet().getName(), errors));
        assertEquals(List.of("이름 변경", "이름 변경", "이름 변경", "이름 변경"), asked);
    }

    @Test
    void eRename3FieldLimit() {
        JTextField field = CharacterScreen.nameField(CharacterScreen.renamePane(data.activePet()));
        field.setText("가나다라마바사아자차카");
        assertEquals("가나다라마바사아자차", field.getText());
        field.setText("😀".repeat(11));
        assertEquals("😀".repeat(10), field.getText());
    }

    @Test
    void tPet3BlankNameIsDefault() {
        data.activePet().setName("콩");
        CharacterScreen s = renaming();
        typed = "  ";
        answer = 1;
        s.rename.doClick(0);
        assertEquals(List.of("나비", "나비"), List.of(data.activePet().getName(), s.name.getText()));
    }

    @Test
    void tPet7RenameSays() {
        data.activePet().setName("콩");
        CharacterScreen s = renaming();
        typed = "보리";
        answer = 1;
        s.rename.doClick(0);
        assertEquals(List.of("보리", "이제 내 이름은 보리야."), List.of(data.activePet().getName(), app.getBubble().getLine()));
    }
}
