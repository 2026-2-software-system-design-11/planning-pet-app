package planningpet.app;

import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.Tour;
import planningpet.app.model.TourState;

/** 앱 창이 다른 실행의 저장(06 22번, D-157)과 둘러보기 끝내기(06 31번, D-153)를 따라간다. 0.5초마다 tick을 부른다. */
final class TourWatch {
    private final AppData data;
    private final AppController app;
    private final DataStore store;
    private final Main.Shell shell;
    /** 앱 창을 버리고 최신 값으로 이어 갈 일. 한 번만 부른다. */
    private final Consumer<AppData> end;
    /** 읽은 뒤 홈이 할 일. */
    private final Runnable follow;
    /** 처음부터 시작한 값. 아직이면 null이다. */
    private AppData latest;
    /** 이 앱 창에서 둘러본 적이 있다. 예시를 지우거나(S568) 04:00이 지나도(S577) 다른 앱의 세 단추 창이 처음부터 시작할 수 있다. */
    private boolean toured;
    private boolean done;

    TourWatch(AppData data, AppController app, DataStore store, Main.Shell shell, Runnable follow, Consumer<AppData> end) {
        this.data = data;
        this.app = app;
        this.store = store;
        this.shell = shell;
        this.follow = follow;
        this.end = end;
        toured = Tour.on(data);
        app.setEnded(next -> {
            latest = next;
            SwingUtilities.invokeLater(this::leave); // 지금 사건이 입력 창을 닫은 뒤에 본다.
        });
    }

    void tick() {
        if (latest != null) {
            leave();
            return;
        }
        toured |= Tour.on(data);
        TourState now = toured && data.getTourDay() != null ? store.tour() : null;
        if (now != null && !now.pets()) {
            app.startedOver();
        } else if (!shell.input() && !shell.asking() && !shell.busy()) {
            app.peek(); // 잠겨 있으면 다음 tick에 읽는다.
            follow.run();
        }
    }

    /** 입력 창이나 확인만 있는 오류 창이 떠 있으면 닫힐 때까지 기다린다(S499, S526, S570, S579). 다른 물음과 결과 창은 닫는다(S525, S527~S530). */
    private void leave() {
        if (done || shell.input()) {
            return;
        }
        if (shell.asking()) {
            shell.closeAsks();
            SwingUtilities.invokeLater(this::leave); // 닫은 창을 부른 쪽이 취소로 끝난 뒤다.
            return;
        }
        done = true;
        store.refresh(latest); // 기다리는 사이 다른 실행이 저장한 것
        end.accept(latest);
    }
}
