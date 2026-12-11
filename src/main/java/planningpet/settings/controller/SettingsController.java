package planningpet.settings.controller;

import java.io.IOException;
import java.time.DayOfWeek;
import java.util.function.Consumer;
import java.util.function.Supplier;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.settings.model.Autostart;

/** 설정 controller(05 설정, 07). 설정 화면의 칸을 받아 설정 값과 운영체제 등록을 바꾼다(docs/porting/settings.md S10a). */
public final class SettingsController {
    private final AppData data;
    private final AppController app;
    private final Autostart autostart;

    public SettingsController(AppData data, AppController app, Autostart autostart) {
        this.data = data;
        this.app = app;
        this.autostart = autostart;
    }

    /** D-86. "달력에 고정 일정 보이기". 홈 달력 칸의 수에 고정 일정도 센다. */
    public Change<Boolean> setCalendarFixed(boolean on) {
        return set("달력에 고정 일정 보이기", data::isCalendarFixed, data::setCalendarFixed, on);
    }

    /** D-102. "목록 누르기". 켜면 홈과 일정관리 목록에서 줄을 한 번 누를 때 시각 고치기 창이 뜬다(docs/porting/list-click.md C3a). */
    public Change<Boolean> setListClickTime(boolean on) {
        return set("목록 누르기", data::isListClickTime, data::setListClickTime, on);
    }

    /** D-122. "움직임 줄이기". 켜면 움직임 없이 끝 모습이 바로 보인다(design-system.md 11절). */
    public Change<Boolean> setReduceMotion(boolean on) {
        return set("움직임 줄이기", data::isReduceMotion, data::setReduceMotion, on);
    }

    /**
     * D-91. "한 주 시작". 홈 달력, 일정관리의 주, 자동 배치 범위, 통계의 주, 마감 기본값이 따른다. 06 데이터 절대로 월요일이나 일요일만
     * 받고 그 밖은 IllegalArgumentException이다(docs/porting/settings.md E-SET-5).
     */
    public Change<DayOfWeek> setWeekStart(DayOfWeek day) {
        if (day != DayOfWeek.MONDAY && day != DayOfWeek.SUNDAY) {
            throw new IllegalArgumentException("한 주 시작은 월요일이나 일요일이에요: " + day);
        }
        return set("한 주 시작", data::getWeekStart, data::setWeekStart, day);
    }

    /** 결과는 바꾸기 전 최신 값이다. 최신 값이 이미 그 값이면 바뀐 것이 없다(06 22번). */
    private <T> Change<T> set(String what, Supplier<T> get, Consumer<T> set, T to) {
        return app.make(what, () -> {
            T from = get.get();
            set.accept(to);
            return from.equals(to) ? null : from;
        });
    }

    /** 06 25번. 운영체제 등록만 바꾸고 저장할 데이터가 아니라 알림을 보내지 않는다. 거절되면 그 IOException을 화면이 받는다. */
    public void setAutostart(boolean on) throws IOException {
        autostart.set(on);
    }
}
