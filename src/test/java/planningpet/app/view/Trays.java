package planningpet.app.view;

import java.util.List;

/** 다른 폴더의 검사가 트레이의 타이머를 본다. */
public final class Trays {
    private Trays() {
    }

    /** 30초 타이머와 날 바뀜 타이머가 도는지. */
    public static List<Boolean> running(Tray tray) {
        return List.of(tray.timer().isRunning(), tray.dayTimer().isRunning());
    }
}
