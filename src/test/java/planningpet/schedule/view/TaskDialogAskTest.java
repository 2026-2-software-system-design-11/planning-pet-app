package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.Component;
import java.awt.HeadlessException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.PromptEvents.Prompt;
import planningpet.common.view.PaneText;
import planningpet.pet.model.PetKind;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/** 일정 입력 창의 물음 창 셋. 번호는 docs/porting/task-dialog.md S4a 2절. 창은 띄우지 않고 내용과 답 바꾸기를 본다. */
class TaskDialogAskTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 20);
    private final AppData data = Apps.data("2026-11-18T10:00");

    /** 반복 사본이면 seriesId가 있는 매주 반복 고정 일정이다. */
    private static Task task(String title, boolean series) {
        return new Task(title, 1, series ? Kind.FIXED : Kind.TASK, title, DAY, LocalTime.of(14, 0), 60, "", false, Category.OTHER,
                series ? "s1" : null, series ? Repeat.weekly(DAY.getDayOfWeek()) : null, null, null, false, null, 0, 0, null, null);
    }

    /** 글, 아이콘 종류, 단추 종류, 단추 글, 처음 골라 둔 단추. */
    private static List<Object> shown(JOptionPane pane) {
        return List.of(pane.getMessage(), pane.getMessageType(), pane.getOptionType(), Arrays.asList(pane.getOptions()),
                pane.getInitialValue());
    }

    private static List<Object> asked(String message, List<String> options, String initial) {
        return List.of(message, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, options, initial);
    }

    @Test
    void tOvl1QuestionAndButtons() {
        Overlap o = new Overlap(task("자소서 초안", false), 30, true);
        assertEquals(asked("14:00~15:00 '자소서 초안'과 30분 겹쳐요. 그래도 넣을까요?", List.of("넣기", "취소"), "넣기"),
                shown(TaskDialog.overlapPane(o)));
    }

    @Test
    void eAsk1OverlapWindow() {
        assertEquals("시간이 겹쳐요", TaskDialog.OVERLAP);
        Overlap other = new Overlap(task("자소서 초안", false), 30, false);
        assertEquals(other.question(), TaskDialog.overlapPane(other).getMessage());
        assertEquals(null, TaskDialog.overlapPane(other).getIcon());
    }

    @Test
    void eAsk2ScopeBatchim() {
        assertEquals("반복 일정 저장", TaskDialog.SCOPE);
        List<String> scopes = List.of("이 일정만", "이후 반복 모두", "취소");
        assertEquals(asked("'대학수학'은 반복 일정이에요. 어디까지 바꿀까요?", scopes, "취소"),
                shown(TaskDialog.scopePane(task("대학수학", true))));
        assertEquals(asked("'과제'는 반복 일정이에요. 어디까지 바꿀까요?", scopes, "취소"), shown(TaskDialog.scopePane(task("과제", true))));
    }

    @Test
    void eAsk3DeleteConfirm() {
        assertEquals("일정 삭제", TaskDialog.DELETE);
        List<String> buttons = List.of("삭제", "취소");
        assertEquals(asked("'대학수학'을 삭제할까요?", buttons, "취소"), shown(TaskDialog.deletePane(task("대학수학", false))));
        assertEquals(asked("'과제'를 삭제할까요?", buttons, "취소"), shown(TaskDialog.deletePane(task("과제", false))));
    }

    @Test
    void eAsk4SeriesDelete() {
        List<String> scopes = List.of("이 일정만", "이후 반복 모두", "취소");
        assertEquals(asked("'대학수학'은 반복 일정이에요.", scopes, "취소"), shown(TaskDialog.deletePane(task("대학수학", true))));
        assertEquals(asked("'과제'는 반복 일정이에요.", scopes, "취소"), shown(TaskDialog.deletePane(task("과제", true))));
    }

    /** opened의 삭제 창이 떠 있을 때 최신 값이 차례로 now이면 그때마다의 글. 단추는 같은 부품이다. */
    private static List<String> texts(Task opened, Task... now) {
        JOptionPane pane = TaskDialog.deletePane(opened);
        Component buttons = pane.getComponent(pane.getComponentCount() - 1);
        Iterator<Task> next = Arrays.asList(now).iterator();
        Runnable tick = TaskDialog.follow(pane, opened, next::next);
        List<String> out = new ArrayList<>();
        for (Task t : now) {
            tick.run();
            out.add(PaneText.text(pane));
            assertSame(buttons, pane.getComponent(pane.getComponentCount() - 1));
        }
        assertEquals("취소", pane.getInitialValue());
        return out;
    }

    private static Tasks.Spec todo(String title) {
        return Tasks.task(title, DAY);
    }

    @Test
    void tDel5DoneElsewhere() {
        Task paid = todo("통계 과제").done(DAY).reward(10, 10, DAY, PetKind.CAT).task();
        Task unpaid = todo("통계 과제").done(DAY).task();
        Task open = todo("통계 과제").task();
        String first = "'통계 과제'를 삭제할까요?";
        String done = "'통계 과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요?";
        assertEquals(List.of(first, done + " 받은 10P는 남아요", first, done), texts(open, open, paid, open, unpaid));
        // 정하지 않아 지금 글을 두는 것: 지워짐, 제목이 바뀜, 열 때 이미 끝냄
        assertEquals(List.of(first, done, done), texts(todo("통계 과제").task(), null, unpaid, null));
        assertEquals(List.of(first), texts(open, todo("과제").task()));
        assertEquals(List.of(first), texts(unpaid, paid));
        Timer watch = TaskDialog.watch(() -> { });
        assertEquals(List.of(500, 500, true), List.of(watch.getInitialDelay(), watch.getDelay(), watch.isRepeats()));
    }

    /** 창이 떠 있는 동안만 타이머가 돈다. 창을 띄우지 못해도 멎는다. */
    @Test
    void eAsk7WatchWhileOpen() {
        Timer watch = TaskDialog.watch(() -> { });
        assertEquals(1, TaskDialog.watched(watch, () -> watch.isRunning() ? 1 : 0));
        assertFalse(watch.isRunning());
        assertThrows(HeadlessException.class, () -> TaskDialog.watched(watch, () -> {
            throw new HeadlessException();
        }));
        assertFalse(watch.isRunning());
    }

    @Test
    void eAsk7RealTimer() {
        Task open = todo("통계 과제").task();
        AtomicReference<Task> now = new AtomicReference<>(todo("통계 과제").done(DAY).task());
        List<String> shown = new ArrayList<>();
        assertEquals(DeleteScope.ONLY_THIS, TaskDialog.confirmDelete(data, null, open, now::get, pane -> {
            shown.add(PaneText.changed(pane));
            now.set(open);
            shown.add(PaneText.changed(pane));
            return 0;
        }));
        assertEquals(List.of("'통계 과제'는 다른 창에서 끝낸 할 일이에요. 삭제할까요?", "'통계 과제'를 삭제할까요?"), shown);
    }

    @Test
    void tDel6SeriesDoneElsewhere() {
        Task done = todo("운동").done(DAY).task();
        Task paid = todo("운동").done(DAY).reward(10, 10, DAY, PetKind.CAT).task();
        String text = "'운동'은 다른 창에서 끝낸 할 일이에요. 반복 일정이에요.";
        assertEquals(List.of("'운동'은 반복 일정이에요.", text, text + " 받은 10P는 남아요"),
                texts(task("운동", true), task("운동", true), done, paid));
    }

    /** 붙여 넣은 제목의 줄바꿈과 빈 줄은 처음 글처럼 나뉜 채다(QA F1). 나뉜 줄은 이어서 본다. */
    @Test
    void eAsk6LineBreakTitle() {
        for (String title : List.of("통계 과제\n3장 연습", "통계 과제\n\n3장 연습")) {
            Task open = todo(title).task();
            Task paid = todo(title).done(DAY).reward(7, 7, DAY, PetKind.CAT).task();
            String name = "'" + title.replace("\n", "") + "'";
            assertEquals(List.of(name + "을 삭제할까요?", name + "은 다른 창에서 끝낸 할 일이에요. 삭제할까요? 받은 7P는 남아요",
                    name + "을 삭제할까요?"), texts(open, open, paid, open));
        }
    }

    @Test
    void eAsk5Answer() {
        JOptionPane pane = TaskDialog.scopePane(task("과제", true));
        List<Integer> got = new ArrayList<>(List.of(TaskDialog.answer(pane))); // 고르기 전
        for (Object picked : new Object[] {"이 일정만", "이후 반복 모두", "취소", null, JOptionPane.UNINITIALIZED_VALUE}) {
            pane.setValue(picked);
            got.add(TaskDialog.answer(pane));
        }
        assertEquals(List.of(-1, 0, 1, 2, -1, -1), got);
        assertEquals(List.of(true, false, false, false), IntStream.of(0, 1, 2, -1).mapToObj(TaskDialog::insert).toList());
        // 창 없이는 띄우려 할 때 창을 만들지 못한다.
        assertThrows(HeadlessException.class, () -> TaskDialog.askOverlap(data, null, null, new Overlap(task("과제", false), 30, true)));
    }

    @Test
    void eAsk5Scope() {
        Task one = task("과제", false);
        Task copy = task("과제", true);
        assertEquals(Arrays.asList(EditScope.ONLY_THIS, EditScope.THIS_AND_AFTER, null, null),
                IntStream.of(0, 1, 2, -1).mapToObj(TaskDialog::editScope).toList());
        assertEquals(Arrays.asList(DeleteScope.ONLY_THIS, null, null),
                IntStream.of(0, 1, -1).mapToObj(a -> TaskDialog.deleteScope(one, a)).toList());
        assertEquals(Arrays.asList(DeleteScope.ONLY_THIS, DeleteScope.THIS_AND_AFTER, null, null),
                IntStream.of(0, 1, 2, -1).mapToObj(a -> TaskDialog.deleteScope(copy, a)).toList());
        assertThrows(HeadlessException.class, () -> TaskDialog.chooseScope(data, null, null, copy));
        assertThrows(HeadlessException.class, () -> TaskDialog.confirmDelete(data, null, one, () -> one, pane -> TaskDialog.chooseDelete(null, pane)));
    }

    @Test
    void tEdit12ClearQuestion() {
        assertEquals("시각 빼기", TaskDialog.CLEAR);
        assertEquals(asked("'운동'은 반복 일정이에요. 어디까지 시각을 뺄까요?", List.of("이 일정만", "이후 반복 모두", "취소"), "이 일정만"),
                shown(TaskDialog.clearPane(task("운동", true))));
        // 답은 범위 창과 같은 번호다(E-ASK-5). 창 없이는 띄우려 할 때 창을 만들지 못한다.
        assertThrows(HeadlessException.class, () -> TaskDialog.chooseClear(data, null, null, task("운동", true)));
    }

    /** 물음과 단추마다 뜻이 다르고 닫으면 closed다. 물은 창의 값이 함께 남는다. */
    @Test
    void answersAreRecorded() {
        MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-18T10:00"));
        Ref ref = Ref.fresh(Ref.Kind.DIALOG);
        for (int n : new int[] {0, 1, -1}) {
            TaskDialog.overlap(data, ref, () -> n);
            TaskDialog.confirmDelete(data, ref, task("과제", false), () -> null, pane -> n);
            TaskDialog.confirmSamples(data, () -> n);
        }
        for (int n : new int[] {0, 1, 2, -1}) {
            TaskDialog.scope(data, ref, Prompt.SCOPE_EDIT, () -> n);
            TaskDialog.confirmDelete(data, ref, task("운동", true), () -> null, pane -> n);
        }
        List<Map<String, Object>> all = log.all("prompt_answered");
        Map<Object, List<Object>> got = all.stream().collect(Collectors.groupingBy(m -> m.get("prompt"),
                Collectors.mapping(m -> m.get("answer"), Collectors.toList())));
        List<Object> yes = List.of("yes", "cancel", "closed");
        List<Object> scope = List.of("only_this", "following", "cancel", "closed");
        assertEquals(Map.of("overlap", yes, "delete", yes, "samples", yes, "scope_edit", scope, "scope_delete", scope), got);
        all.forEach(m -> assertEquals("samples".equals(m.get("prompt")) ? null : ref, m.get("dialog_ref")));
    }

    @Test
    void eClear4SamplesConfirm() {
        assertEquals("예시 지우기", TaskDialog.SAMPLES);
        String q = "예시 일정 20개를 지울까요? 새로 넣은 일정은 그대로 남아요. 고친 예시 1개는 남아요.";
        JOptionPane pane = TaskDialog.samplesPane(q);
        assertEquals(asked(q, List.of("지우기", "취소"), "취소"), shown(pane));
        List<Integer> got = new ArrayList<>();
        for (Object picked : new Object[] {"지우기", "취소", null}) {
            pane.setValue(picked);
            got.add(TaskDialog.answer(pane));
        }
        assertEquals(List.of(0, 1, -1), got);
        // 창 없이는 띄우려 할 때 창을 만들지 못한다.
        assertThrows(HeadlessException.class, () -> TaskDialog.chooseSamples(null, q));
    }
}
