package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.common.view.RoundButtonUI;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.pet.model.PetKind;

/** 펫 데려오기 창의 내용. 번호는 docs/porting/room.md S7h 2절이다. 띄우기와 답은 S7i가 본다. */
@ExtendWith(ThemeOn.class)
class AdoptDialogTest {
    @Test
    void eAdopt1TitleAndAsk() {
        AdoptDialog dog = new AdoptDialog(PetKind.DOG);
        AdoptDialog cat = new AdoptDialog(PetKind.CAT);
        assertEquals(List.of("강아지 데려오기", "강아지를 데려올까요?"), List.of(dog.head.getText(), dog.ask.getText()));
        assertEquals(List.of("고양이 데려오기", "고양이를 데려올까요?"), List.of(cat.head.getText(), cat.ask.getText()));
        assertEquals(List.of(Theme.heavy(19), 24, Theme.heavy(22), Theme.INK), List.of(dog.head.getFont(),
                dog.head.getIcon().getIconWidth(), dog.ask.getFont(), dog.ask.getForeground()));
    }

    @Test
    void eAdopt2NameRow() {
        AdoptDialog d = new AdoptDialog(PetKind.DOG);
        JLabel label = (JLabel) d.name.getParent().getComponent(0);
        assertEquals(List.of("이름", 20, Theme.bold(15), d.name), List.of(label.getText(), label.getIcon().getIconWidth(),
                label.getFont(), label.getLabelFor()));
        assertEquals(List.of(Theme.font(15), 12, "반려동물 이름", ""), List.of(d.name.getFont(), d.name.getColumns(),
                d.name.getAccessibleContext().getAccessibleName(), d.name.getText()));
        d.name.setText("가나다라마바사아자차카");
        assertEquals("가나다라마바사아자차", d.name.getText());
        assertEquals("비워 두면 바둑이로 불러요", d.hint.getText());
        assertEquals("비워 두면 나비로 불러요", new AdoptDialog(PetKind.CAT).hint.getText());
        assertSame(d.hint, d.name.getParent().getComponent(2));
    }

    @Test
    void eAdopt3Buttons() {
        AdoptDialog d = new AdoptDialog(PetKind.CAT);
        JPanel row = (JPanel) d.ok.getParent();
        assertEquals(List.of(d.cancel, d.ok), List.of(row.getComponents()));
        assertEquals(List.of("취소", "데려오기"), List.of(d.cancel.getText(), d.ok.getText()));
        assertEquals(List.of(new Dimension(120, 50), new Dimension(180, 50)), List.of(d.cancel.getPreferredSize(),
                d.ok.getPreferredSize()));
        assertEquals(List.of(Theme.bold(18), Theme.bold(18)), List.of(d.cancel.getFont(), d.ok.getFont()));
        assertEquals(Boolean.TRUE, d.ok.getClientProperty(RoundButtonUI.PRIMARY));
        assertEquals(null, d.cancel.getClientProperty(RoundButtonUI.PRIMARY));
        Snap.layOut(d.panel, AdoptDialog.W, d.panel.getPreferredSize().height);
        // 프로토타입과 일부러 다름: 프로토타입은 줄이 311로 놓여 취소 121x48, 데려오기 177x48이었다.
        assertEquals(List.of(312, 50), List.of(row.getWidth(), row.getHeight()));
        assertEquals(List.of(new Rectangle(0, 0, 120, 50), new Rectangle(132, 0, 180, 50)), List.of(d.cancel.getBounds(),
                d.ok.getBounds()));
    }

    @Test
    void eAdopt4SizeAndHead() {
        for (PetKind kind : PetKind.values()) {
            AdoptDialog d = new AdoptDialog(kind);
            assertEquals(new Dimension(356, 416), d.panel.getPreferredSize());
            assertEquals(new Dimension(356, 419), d.pane().getPreferredSize());
            Snap.layOut(d.panel, 356, 416);
            assertEquals(List.of(0, 0, 356, 52), List.of(d.head.getX(), d.head.getY(), d.head.getWidth(), d.head.getHeight()));
            BufferedImage img = Snap.paint(d.panel);
            assertEquals(Theme.COOL_BOTTOM.getRGB(), img.getRGB(2, 2));
            assertEquals(Theme.CARD_EDGE.getRGB(), img.getRGB(2, 51));
            assertEquals(Theme.CARD_TOP.getRGB(), img.getRGB(2, 52));
            java.awt.Color bot = new java.awt.Color(img.getRGB(2, 415)); org.junit.jupiter.api.Assertions.assertTrue(Math.abs(bot.getRed() - AdoptDialog.BOTTOM.getRed()) <= 2 && Math.abs(bot.getGreen() - AdoptDialog.BOTTOM.getGreen()) <= 2 && Math.abs(bot.getBlue() - AdoptDialog.BOTTOM.getBlue()) <= 2);
        }
        assertEquals(PickScene.mix(Theme.CARD_TOP, Theme.DAY, 0.75), AdoptDialog.BOTTOM);
    }

    @Test
    void eAdopt5Stage() {
        AdoptDialog dog = new AdoptDialog(PetKind.DOG);
        AdoptDialog cat = new AdoptDialog(PetKind.CAT);
        assertEquals(List.of(new Dimension(312, 162), new Dimension(312, 162)), List.of(dog.stage.getPreferredSize(),
                cat.stage.getPreferredSize()));
        assertSame(dog.stage, dog.stage.getParent().getComponent(0));
        BufferedImage d = Snap.paint(dog.stage, 312, 162);
        BufferedImage c = Snap.paint(cat.stage, 312, 162);
        assertNotEquals(0, d.getRGB(156, 120) >>> 24);
        assertNotEquals(0, c.getRGB(156, 120) >>> 24);
        assertNotEquals(d.getRGB(156, 120), c.getRGB(156, 120));
        assertEquals(0, d.getRGB(2, 2) >>> 24);
        assertEquals(0, d.getRGB(309, 159) >>> 24);
    }

    @Test
    void eAdopt6Pane() {
        AdoptDialog d = new AdoptDialog(PetKind.DOG);
        JOptionPane pane = d.pane();
        assertEquals(List.of(0, AdoptDialog.BOTTOM), List.of(pane.getOptions().length, pane.getBackground()));
        assertEquals(new Insets(0, 0, 0, 0), pane.getInsets());
        for (Component c : pane.getComponents()) {
            assertFalse(c instanceof JPanel p && p.getComponentCount() == 0);
            assertFalse(c instanceof JPanel p && p.isOpaque());
        }
        assertSame(d.panel, pane.getMessage());
        assertTrue(d.panel.isOpaque());
    }


    /** 펫 자리의 시계: 붙으면 40밀리초마다 돌고 떼면 멈춘다. 처음 그림은 시각 0, 튀지 않음(99)이고 그 뒤 시각과 튄 뒤 시간이 같다. */
    @Test
    void eAdopt7Clock() {
        AdoptDialog.Stage s = new AdoptDialog(PetKind.CAT).stage;
        assertEquals(null, s.clock);
        s.addNotify();
        try {
            Timer clock = s.clock;
            assertTrue(clock.isRunning() && clock.isRepeats());
            assertEquals(40, clock.getDelay());
            s.removeNotify();
            assertFalse(clock.isRunning());
            s.addNotify();
            assertTrue(clock == s.clock && clock.isRunning());
        } finally {
            s.removeNotify();
        }
        assertEquals(List.of(0.0, 99.0), List.of(s.t, s.since));
        s.tick(s.start + 200_000_000L);
        assertEquals(List.of(0.2, 0.2), List.of(s.t, s.since));
    }
}
