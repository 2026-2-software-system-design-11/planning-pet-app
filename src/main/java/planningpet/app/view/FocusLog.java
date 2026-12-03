package planningpet.app.view;

import java.awt.Window;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.util.function.Supplier;
import javax.swing.Timer;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.WindowEvents;

/** 앱 창이 활성 창이 되거나 아니게 된 것을 5초씩 묶어 기록한다(docs/data/events-b.md). */
final class FocusLog implements WindowFocusListener {
    private final AppData data;
    private final AppController app;
    private final Supplier<String> screen;
    /** 마우스를 마지막으로 쓴 뒤의 초. 쓴 적이 없으면 null이다. */
    private final Supplier<Long> idle;
    private final Timer timer = new Timer(5_000, e -> flush());
    private int merged;
    private long first;
    private long last;
    private boolean gained;
    private String at;
    private Long idleBefore;

    FocusLog(AppData data, AppController app, Supplier<String> screen, Supplier<Long> idle) {
        this.data = data;
        this.app = app;
        this.screen = screen;
        this.idle = idle;
        timer.setRepeats(false);
    }

    @Override
    public void windowGainedFocus(WindowEvent e) {
        changed(true, e.getOppositeWindow());
    }

    @Override
    public void windowLostFocus(WindowEvent e) {
        changed(false, e.getOppositeWindow());
    }

    /** other는 같은 앱의 상대 창이고 다른 앱이면 null이다. 처음부터 시작해 버린 앱 창(D-153)은 기록하지 않는다. */
    void changed(boolean now, Window other) {
        if (other != null || app.over()) {
            return;
        }
        last = System.nanoTime();
        if (merged++ == 0) {
            first = last;
            idleBefore = idle.get();
            timer.restart();
        }
        gained = now;
        at = screen.get();
    }

    /** 묶은 것을 하나로 남긴다. 없으면 아무것도 하지 않는다. */
    void flush() {
        if (merged > 0) {
            long now = System.nanoTime();
            int count = merged;
            merged = 0;
            data.usage().record(() -> WindowEvents.focusChanged(gained, at, idleBefore, count, (now - first) / 1_000_000, (now - last) / 1_000_000));
        }
    }
}
