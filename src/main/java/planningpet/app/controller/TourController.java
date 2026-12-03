package planningpet.app.controller;

import planningpet.app.model.AppData;
import planningpet.app.model.Tour;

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
        boolean saved = app.change("처음부터 시작하기", () -> done[0] = Tour.startOver(data));
        return saved && done[0];
    }
}
