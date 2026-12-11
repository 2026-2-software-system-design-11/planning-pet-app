package planningpet.schedule.view;

import java.util.function.BooleanSupplier;
import javax.swing.Timer;

/** 떠 있는 동안 다른 앱의 저장을 따라가는 창(S249). 일정 수정 창과 시각 고치기 창이다. */
abstract class LiveWindow {
    /** 떠 있는 동안 따라가는 타이머. 추가 창이거나 띄우기 전이면 null이다. */
    Timer live;
    /** 저장이나 삭제가 묻거나 쓰는 동안이다. 그 사이 칸과 열 때의 값을 바꾸지 않는다. */
    private boolean working;

    /** show가 창을 띄우고 닫힐 때까지 다른 앱의 저장을 따라간다(S249). busy면 다음에 읽는다. */
    public void during(BooleanSupplier busy, Runnable show) {
        live = TaskDialog.watch(() -> {
            if (!working && !busy.getAsBoolean()) {
                follow();
            }
        });
        TaskDialog.watched(live, () -> {
            show.run();
            return 0;
        });
    }

    /** 다른 앱이 저장한 값을 건드리지 않은 칸에 보인다(S249). 지운 일이면 그대로다. */
    abstract void follow();

    /** 저장이나 삭제를 하는 동안 다른 앱을 따라가지 않는다. */
    boolean work(BooleanSupplier act) {
        working = true;
        try {
            return act.getAsBoolean();
        } finally {
            working = false;
        }
    }
}
