package planningpet.app.view;

import java.awt.AWTEvent;
import java.awt.event.AWTEventListener;
import java.awt.event.InputEvent;
import javax.swing.MenuSelectionManager;

/** 마우스 단추를 누르고 있거나(끌기를 포함) 메뉴나 펼친 목록이 떠 있는가. 그동안 화면을 다시 채우면 누름이나 메뉴가 없어진다(D-157). */
public final class Busy implements AWTEventListener {
    /** eventDispatched를 받을 사건. */
    public static final long EVENTS = AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK;
    private static final int BUTTONS = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON2_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK;
    private boolean pressed;
    /** 마지막 사건의 때(nanoTime). 없었으면 null이다. */
    private Long last;

    /** 누르고 있는 단추를 사건마다 다시 적어, 떼는 사건을 놓쳐도 다음 움직임에 풀린다. */
    @Override
    public void eventDispatched(AWTEvent e) {
        last = System.nanoTime();
        pressed = (((InputEvent) e).getModifiersEx() & BUTTONS) != 0;
    }

    /** 마우스를 마지막으로 쓴 뒤의 초. 쓴 적이 없으면 null이다. */
    public Long idleSeconds() {
        return last == null ? null : (System.nanoTime() - last) / 1_000_000_000L;
    }

    public boolean now() {
        return pressed || MenuSelectionManager.defaultManager().getSelectedPath().length > 0;
    }
}
