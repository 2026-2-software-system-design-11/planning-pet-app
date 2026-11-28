package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Dimension;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 캐릭터 창 틀. 번호는 docs/porting/character.md S8h 2절. 창은 띄우지 않는다. */
class CharacterDialogTest {
    @Test
    void eCdlg1Size() {
        assertEquals(List.of(new Dimension(800, 580), new Dimension(1000, 700), new Dimension(800, 580), new Dimension(800, 580)),
                List.of(CharacterDialog.size(1000, 680), CharacterDialog.size(1500, 1050), CharacterDialog.size(800, 500),
                        CharacterDialog.size(null)));
    }
}
