package planningpet.app.view;

import java.time.LocalDateTime;
import java.util.List;

/** 다른 폴더의 검사가 트레이의 타이머를 본다. */
public final class Trays {
    private Trays() {
    }

    /** 30초 타이머와 날 바뀜 타이머가 도는지. */
    public static List<Boolean> running(Tray tray) {
        return List.of(tray.timer().isRunning(), tray.dayTimer().isRunning());
    }

    /** 30초 타이머가 한 번 돈 것처럼 부른다. */
    public static void tick(Tray tray, LocalDateTime now) {
        tray.tick(now);
    }
}
