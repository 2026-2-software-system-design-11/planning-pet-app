package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Cursor;
import java.awt.GraphicsEnvironment;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 끌어 놓기의 마우스 모양. 번호는 docs/porting/drag.md C2d 2절. */
class DragCursorsTest {
    /** 창 없는 검사에서는 그린 모양을 만들 수 없어 손, 이동, 기본 모양이다. */
    @Test
    void eCur1HeadlessFallback() {
        assertTrue(GraphicsEnvironment.isHeadless());
        assertEquals(List.of(Cursor.HAND_CURSOR, Cursor.MOVE_CURSOR, Cursor.DEFAULT_CURSOR),
                List.of(DragCursors.OPEN.getType(), DragCursors.GRAB.getType(), DragCursors.NO.getType()));
    }
}
