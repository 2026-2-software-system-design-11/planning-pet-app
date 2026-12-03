package planningpet.schedule.view;

import planningpet.common.view.ShortNotes;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Covered;

/** 다른 앱의 저장을 덮은 창이 닫힌 뒤의 짧은 글과 되돌리기(D-148, 06 4번). 앱 창에 하나다. */
public final class CoveredNotes {
    private final TaskController tasks;
    private final ShortNotes notes;
    private Covered covered;

    public CoveredNotes(TaskController tasks, ShortNotes notes) {
        this.tasks = tasks;
        this.notes = notes;
        tasks.setOnCovered(c -> covered = c);
    }

    /** 짧은 글의 시간을 멈추고 일정 입력 창이나 시각 고치기 창을 띄우고, 닫힌 뒤 그 저장의 글을 보인다. */
    public void open(Runnable dialog) {
        covered = null;
        notes.hold(dialog);
        Covered c = covered;
        if (c != null) {
            notes.show(c.lines(), c.button(), () -> undo(c));
        }
    }

    private void undo(Covered c) {
        String text = tasks.undoCovered(c);
        if (text != null) {
            notes.brief(text);
        }
    }
}
