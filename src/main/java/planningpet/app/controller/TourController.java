package planningpet.app.controller;

import java.util.function.ToIntBiFunction;
import planningpet.app.model.AppData;
import planningpet.app.model.Tour;
import planningpet.app.model.TourEvents;

/** 둘러보기 끝내기(06 31번, D-153). */
public final class TourController {
    private final AppData data;
    private final AppController app;

    public TourController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
    }

    /** 처음부터 시작하기. 최신 값으로 다시 보고 change 하나로 바꾼다(06 22번). 바꿔 저장했으면 참이다. 저장에 실패했거나 바꿀 것이 없으면 거짓이다. */
    public boolean startOver() {
        boolean[] done = new boolean[1];
        TourEvents.Lost[] lost = new TourEvents.Lost[1];
        boolean saved = app.change("처음부터 시작하기", () -> {
            lost[0] = TourEvents.Lost.of(data);
            done[0] = Tour.startOver(data);
        });
        if (saved && done[0]) {
            data.usage().record(() -> TourEvents.startedOver(lost[0]));
        }
        return saved && done[0];
    }

    /**
     * 둘러보기 끝내기를 누름. 최신 값으로 둘러보는 중이면 ask에 물음 글과 가운데 단추의 글을 넘겨 묻고, 고른 단추가 첫째(0)면 처음부터 시작하고
     * 둘째(1)면 clearSamples(더 묻지 않는 예시 지우기)를 부른다. 그 밖은 취소다. 물음은 저장하지 않으므로 먼저 새로 읽는다(06 3번과 같다).
     */
    public void end(ToIntBiFunction<String, String> ask, Runnable clearSamples) {
        app.refresh();
        if (app.over() || !Tour.on(data)) {
            return;
        }
        long from = System.nanoTime();
        int answer = ask.applyAsInt(Tour.question(data), Tour.keep(data));
        long seconds = (System.nanoTime() - from) / 1_000_000_000L;
        data.usage().record(() -> TourEvents.endAnswered(TourEvents.Answer.of(answer), seconds));
        if (answer == 0) {
            startOver();
        } else if (answer == 1) {
            clearSamples.run();
        }
    }
}
