package planningpet.schedule.view;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import planningpet.common.view.ShortNotes;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.Overlap;

/** 다른 앱의 저장을 덮은 창이 닫힌 뒤의 짧은 글과 되돌리기(D-148, 06 4번). 앱 창에 하나다. */
public final class CoveredNotes {
    private final TaskController tasks;
    private final ShortNotes notes;
    private final Predicate<Overlap> ask;
    /** 보인 글과 그 글을 없애는 손잡이. */
    private final Map<Covered, Runnable> shown = new IdentityHashMap<>();
    private Covered covered;
    private boolean timeLeft;

    /** ask는 되돌리면 새로 겹치는 일이 있을 때의 겹침 물음이다(S554). 떠 있는 동안 남은 글의 시간을 멈춘다. */
    public CoveredNotes(TaskController tasks, ShortNotes notes, Predicate<Overlap> ask) {
        this.tasks = tasks;
        this.notes = notes;
        this.ask = ask;
        tasks.setOnCovered(c -> covered = c);
        tasks.setOnTimeLeft(() -> timeLeft = true);
    }

    /** 짧은 글의 시간을 멈추고 일정 입력 창이나 시각 고치기 창을 띄우고, 닫힌 뒤 그 저장의 글을 보인다. */
    public void open(Runnable dialog) {
        covered = null;
        timeLeft = false;
        notes.hold(dialog);
        Covered c = covered;
        if (c != null) {
            shown.put(c, notes.show(c.lines(), c.button(), () -> undo(c)));
        }
        if (timeLeft) {
            notes.show("다른 창에서 기간을 바꿔 시각을 넣지 않았어요");
        }
    }

    private void undo(Covered c) {
        String text = tasks.undoCovered(c, o -> {
            boolean[] yes = new boolean[1];
            notes.hold(() -> yes[0] = ask.test(o));
            return yes[0];
        }).text();
        if (text != null) {
            notes.brief(text);
        }
    }

    /** 이 앱이 덮은 칸을 또 바꿔 되돌릴 것이 없어진 글을 없앤다(S417). 데이터가 바뀌면 부른다. */
    public void refresh() {
        for (Covered c : List.copyOf(shown.keySet())) {
            if (!tasks.canUndoCovered(c)) {
                shown.remove(c).run();
            }
        }
    }
}
