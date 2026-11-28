package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

}
