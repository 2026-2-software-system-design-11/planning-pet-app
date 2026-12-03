package planningpet.schedule.view;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import javax.swing.JDialog;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.schedule.model.DialogEvents.Outcome;
import planningpet.schedule.model.DialogEvents.Place;
import planningpet.schedule.model.DialogEvents;
import planningpet.schedule.model.FieldError;
import planningpet.usage.model.Event;
import planningpet.usage.model.Ref;

/** 떠 있는 동안 다른 앱의 저장을 따라가는 창(S249). 일정 수정 창과 시각 고치기 창이다. */
abstract class LiveWindow {
    /** 떠 있는 동안 따라가는 타이머. 추가 창이거나 띄우기 전이면 null이다. */
    Timer live;
    /** 저장이나 삭제가 묻거나 쓰는 동안이다. 그 사이 칸과 열 때의 값을 바꾸지 않는다. */
    private boolean working;

    /** 사용 기록: 창 하나의 값, 닫힌 길, 저장을 누른 수. */
    final Ref ref = Ref.fresh(Ref.Kind.DIALOG);
    Outcome outcome = Outcome.APP_CLOSE;
    int presses;
    /** 창을 닫는다. 띄우는 쪽이 넣는다. */
    Runnable close = () -> { };

    void close(Outcome by) {
        outcome = by;
        close.run();
    }

    /** 창 틀의 닫기는 다른 길의 표시가 없다. */
    void listen(JDialog d) {
        d.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                outcome = Outcome.WINDOW_CLOSE;
            }
        });
    }

    /** 저장을 눌러 뜬 빨간 글을 기록한다. */
    void errors(AppData data, Place place, List<FieldError> problems, boolean merged) {
        problems.forEach(e -> data.usage().record(() -> DialogEvents.error(ref, place, e, presses, merged)));
    }

    /** show가 창을 띄우기 앞과 닫힌 뒤를 기록한다. closed는 떠 있던 초를 받는다. 컴퓨터 시각을 뒤로 돌렸으면 0이다. */
    void recorded(AppData data, Runnable show, Supplier<Event> opened, LongFunction<Event> closed) {
        LocalDateTime from = data.now();
        data.usage().record(opened);
        show.run();
        data.usage().record(() -> closed.apply(Math.max(0, ChronoUnit.SECONDS.between(from, data.now()))));
    }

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
