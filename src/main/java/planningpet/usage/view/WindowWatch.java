package planningpet.usage.view;

import java.awt.AWTEvent;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import planningpet.usage.controller.UsageLog;

/**
 * 창 사건으로 남기는 사용 로그(docs/research/usage-log.md 2-1, 2-3). Main이 Toolkit에 한 번 단다. 14곳의 창 코드는 고치지 않는다.
 * <ul>
 * <li>앱 창(Frame): 운영체제가 하는 펼침, 다른 앱에서 돌아옴, 내림, 뒤로 감.</li>
 * <li>그 밖의 창(Dialog): 열림과 닫힘. 이름은 창 제목이고, 제목이 없으면 클래스 이름이다.</li>
 * </ul>
 */
public final class WindowWatch implements AWTEventListener {
    public static final long EVENTS = AWTEvent.WINDOW_EVENT_MASK | AWTEvent.WINDOW_FOCUS_EVENT_MASK | AWTEvent.COMPONENT_EVENT_MASK;

    private final UsageLog log;
    /** 열림을 남기고 아직 닫힘을 남기지 않은 창. */
    private final Set<Dialog> open = Collections.newSetFromMap(new IdentityHashMap<>());

    public WindowWatch(UsageLog log) {
        this.log = log;
    }

    @Override
    public void eventDispatched(AWTEvent e) {
        if (e instanceof WindowEvent w && w.getWindow() instanceof Frame f) {
            frame(w, f);
        } else if (e instanceof ComponentEvent c && c.getComponent() instanceof Dialog d) {
            dialog(c.getID(), d);
        }
    }

    private void frame(WindowEvent w, Frame f) {
        switch (w.getID()) {
            case WindowEvent.WINDOW_DEICONIFIED -> log.shown("펼침", log.screen());
            case WindowEvent.WINDOW_ICONIFIED -> log.log(UsageLog.APP, "앱 창 내림", UsageLog.target("화면", log.screen()));
            case WindowEvent.WINDOW_GAINED_FOCUS -> {
                if (w.getOppositeWindow() == null && f.isShowing()) {
                    log.shown("다른 앱에서 돌아옴", log.screen());
                }
            }
            case WindowEvent.WINDOW_LOST_FOCUS -> {
                // 앱 안의 다른 창으로 옮기면 opposite가 그 창이다. 숨기거나 내린 때는 앱 창 숨김과 앱 창 내림이 맡는다.
                if (w.getOppositeWindow() == null && f.isShowing() && (f.getExtendedState() & Frame.ICONIFIED) == 0) {
                    log.log(UsageLog.APP, "앱 창 뒤로 감", UsageLog.target("화면", log.screen()));
                }
            }
            default -> {
            }
        }
    }

    private synchronized void dialog(int id, Dialog d) {
        if (id == ComponentEvent.COMPONENT_SHOWN && open.add(d)) {
            log.log(UsageLog.WINDOW, "열림", UsageLog.target("창", name(d)));
        } else if (id == ComponentEvent.COMPONENT_HIDDEN && open.remove(d)) {
            log.log(UsageLog.WINDOW, "닫힘", UsageLog.target("창", name(d)));
        }
    }

    /**
     * 앱이 끝날 때 열린 채인 창을 닫힘으로 남긴다. 고르기 창의 닫기와 데이터를 못 읽음 창의 확인은 창이 숨는 사건이 오기 전에 앱이 끝나므로
     * 여기서 닫힘을 남긴다(퍼널 1의 이탈).
     */
    public synchronized void closeAll() {
        List<Dialog> left = new ArrayList<>(open);
        open.clear();
        for (Window d : left) {
            log.log(UsageLog.WINDOW, "닫힘", UsageLog.target("창", name((Dialog) d)));
        }
    }

    static String name(Dialog d) {
        String title = d.getTitle();
        if (title != null && !title.isBlank()) {
            return title;
        }
        String simple = d.getClass().getSimpleName();
        return simple.isEmpty() ? d.getClass().getName() : simple; // 이름 없는 클래스는 바깥 클래스 이름이 붙은 이름이다
    }
}
