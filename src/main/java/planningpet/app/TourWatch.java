package planningpet.app;

import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.Tour;
import planningpet.app.model.TourState;

/** 앱 창이 다른 실행의 둘러보기 끝내기를 따라간다(06 31번, D-153). 0.5초마다 tick을 부른다. 둘러보는 중이 아니면 파일을 열지 않는다. */
final class TourWatch {
    private final AppData data;
    private final AppController app;
    private final DataStore store;
    private final Main.Shell shell;
    /** 앱 창을 버리고 최신 값으로 이어 갈 일. 한 번만 부른다. */
    private final Consumer<AppData> end;
    /** 처음부터 시작한 값. 아직이면 null이다. */
    private AppData latest;
    /** 둘러보기가 끝났어도 한 번 더 읽는다. 04:00 바로 전에 다른 실행이 끝낸 것을 놓치지 않는다. */
    private boolean look;
    /** 이 앱 창에서 둘러본 적이 있다. 남은 예시를 지운 뒤에도 그날은 다른 앱의 세 단추 창이 처음부터 시작할 수 있다(S568). */
    private boolean toured;
    private boolean done;

    TourWatch(AppData data, AppController app, DataStore store, Main.Shell shell, Consumer<AppData> end) {
        this.data = data;
        this.app = app;
        this.store = store;
        this.shell = shell;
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
        boolean on = toured && data.today().equals(data.getTourDay());
        TourState now = on || look ? store.tour() : null;
        if (now == null) { // 읽지 않거나 못 읽음
            return;
        }
        boolean waits = shell.input() || shell.asking();
        look = on || waits;
        if (!now.pets()) {
            app.startedOver();
        } else if (!waits && !Objects.equals(now.tourDay(), data.getTourDay())) {
            app.peek(); // 예시만 지웠다.
        }
    }

    /** 입력 창이나 저장 실패 창이 떠 있으면 닫힐 때까지 기다린다(S499, S526, S570). 다른 물음과 결과 창은 닫는다(S525, S527~S530). */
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
