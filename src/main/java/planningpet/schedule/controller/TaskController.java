package planningpet.schedule.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Examples;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.schedule.controller.TaskSave.How;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.PlaceEvents;
import planningpet.schedule.model.Placement;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.schedule.model.TaskDiff;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.TaskEvents;
import planningpet.usage.model.Event;

/** 일정 controller(07). 일정 입력 창의 넣기, 고치기, 지우기를 받아 TaskBook을 바꾸고 22번 change로 감싼다(docs/porting/task-dialog.md S4d, S4e). */
public final class TaskController {
    /**
     * 넣기의 저장 실패 창 이름. 02 UC-03 이름이다(docs/porting/pet-controller.md와 같은 꼴). 홈 빠른 추가도 같은 add라 이 이름이다
     * (docs/porting/quick-add.md O1, 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
     */
    static final String ADD = "일정 추가";
    /**
     * 고치기와 지우기의 저장 실패 창 이름. 02 UC-05, UC-06 이름이다. 시각 빼기도 UC-05라 UPDATE를 쓴다(O6, 05, 06이 정하지 않음,
     * 페르소나 투표 전 잠정).
     */
    static final String UPDATE = "일정 수정";
    static final String DELETE = "일정 삭제";
    /** 자동 배치 적용의 저장 실패 창 이름. 02 UC-11 이름이다. */
    static final String AUTO_PLACE = "할 일 자동 배치";
    /** 끌어 놓기와 그 되돌리기의 저장 실패 창 이름. 05 일정관리의 낱말이다(O8, 05, 06이 정하지 않음, 페르소나 투표 전 잠정). */
    static final String PLACE = "끌어 놓기";
    static final String UNDO_PLACE = "되돌리기";
    /** 예시 지우기의 저장 실패 창 이름. 05 메인 10번과 설정 6번의 단추 이름이다(05, 06이 정하지 않음, 페르소나 투표 전 잠정). */
    static final String CLEAR_SAMPLES = "예시 지우기";
    private final AppData data;
    private final AppController app;
    private final PetTalk talk;
    /** 넣는 화면이 홈인지(D-90, D-94). Main이 앱 창의 지금 화면으로 넣고 처음은 홈이다(docs/porting/schedule.md S5g). */
    private BooleanSupplier fromHome = () -> true;
    /** 마지막으로 놓은 일과 그때. 사용 기록에만 쓴다. */
    private String placedId;
    private LocalDateTime placedAt;
    /** 일정 입력 창의 저장이 덮은 칸을 받는 곳(D-148). 처음은 아무것도 하지 않는다. */
    private Consumer<Covered> onCovered = c -> { };
    /** 창이 넣은 시각이 다른 앱이 바꾼 기간 밖이라 넣지 않고 저장했음을 받는 곳(S298). 처음은 아무것도 하지 않는다. */
    private Runnable onTimeLeft = () -> { };

    public TaskController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.talk = new PetTalk(data);
    }

    /** 떠 있는 삭제 창이 보는 그 일의 최신 값(06 5번, D-145). 지워졌으면 null이다. */
    public Task latest(Task task) {
        app.peek();
        return data.getBook().find(task.getId());
    }

    /** 떠 있는 자동 배치 결과 창이 보는 안. at에 만든 안 p의 줄이 최신 값과 맞거나 놓을 일이 없으면 null, 어긋나면 다시 계산한 안이다(S263). */
    public Placement latest(Placement p, LocalDateTime at) {
        app.peek();
        if (AutoPlacer.fits(p, data.getBook(), at)) {
            return null;
        }
        Placement next = AutoPlacer.place(data.getBook(), p.weekStart(), data.now());
        return next.count() > 0 ? next : null;
    }

    public void setFromHome(BooleanSupplier fromHome) { this.fromHome = fromHome; }
    public void setOnCovered(Consumer<Covered> onCovered) { this.onCovered = onCovered; }
    public void setOnTimeLeft(Runnable onTimeLeft) { this.onTimeLeft = onTimeLeft; }

    /**
     * UC-03, 06 3번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 겹치면 ask에 묻고(D-87) 넣기가 아니면 바꾸지 않는다. 넣으면
     * 펫이 요일 반복이면 WEEKLY_ADDED, 아니면 첫 사본의 ADDED를 말한다(06 16번). 홈이 아닌 화면에서 넣은 ADDED는 홈 말풍선에만
     * 다시 쓴 말로 남긴다(D-94). 저장하지 않았으면 창을 닫지 않는다(T-SAVE-3). 바뀐 것은 날짜 순의 사본이다.
     */
    public TaskSave add(TaskDraft draft, Predicate<Overlap> ask) {
        return add(draft, ask, new TaskEvents.Way(TaskEvents.Via.QUICK_ADD));
    }

    /** way는 넣은 길이고 기록만 한다. */
    public TaskSave add(TaskDraft draft, Predicate<Overlap> ask, TaskEvents.Way way) {
        if (!draft.validate().isEmpty()) {
            return TaskSave.of(How.INVALID);
        }
        if (data.getTourDay() != null) { // 다른 실행이 방금 처음부터 시작했을 수 있다(S567).
            app.refresh();
        }
        Overlap overlap = app.saveBook().overlap(draft, null);
        if (overlap != null && !ask.test(overlap)) {
            return TaskSave.of(How.CANCELED);
        }
        Change<TaskDiff> made = app.make(ADD, () -> {
            TaskDiff diff = TaskDiff.of(data.getBook(), () -> data.getBook().add(draft));
            Task first = data.getBook().find(diff.added().get(0).getId());
            boolean weekly = draft.repeat() != null && !draft.repeat().daily();
            // 06 16번 다시 세기 1: 오늘 넣은 ADDED만 오늘 목록을 따라 센다. 기간 할 일, 다른 날, 요일 반복의 말은 수가 없다.
            LocalDate day = !weekly && !first.period() && first.getDate().equals(data.today()) ? first.getDate() : null;
            String line = talk.say(weekly ? Situation.WEEKLY_ADDED : Situation.ADDED, first);
            if (weekly || fromHome.getAsBoolean()) {
                app.say(line, day);
            } else {
                app.sayAtHome(line, day);
            }
            app.spoke(weekly ? PetEvents.Spoken.WEEKLY_ADDED : PetEvents.Spoken.ADDED, PetEvents.Balloon.HOME);
            if (day == null) { // 오늘 넣은 말은 오늘 목록을 따라 바뀐다(다시 세기 1).
                app.getBubble().tellsAdded(first);
            }
            return diff;
        }, diff -> data.usage().record(() -> TaskEvents.added(data, way, draft, diff.added())));
        return made.failed() ? TaskSave.of(How.NOT_SAVED) : new TaskSave(How.SAVED, made.value());
    }

    /**
     * UC-05, 06 4번. 검사(2번)를 통과하지 않으면 묻지도 바꾸지도 않는다. 자기 자신은 빼고 겹침을 재어(T-OVL-4) 겹치면 ask에 묻고,
     * 그 다음 반복 사본일 때만 chooseScope에 범위를 묻는다(seq-uc05, D-42). 넣기가 아니거나 범위가 null(취소)이면 바꾸지 않는다.
     * 반복 사본이 아니면 ONLY_THIS다. 저장하지 않은 까닭은 TaskSave다. 펫은 말하지 않는다(프로토타입 save).
     * 겹침은 최신 값에서 저장될 자리로 잰다(S304). opened는 창을 열 때의 값이다(D-131). 다른 실행이 지운 일이면 수정 창의 저장은 되살린다(06 22번).
     * 다른 실행이 처음부터 시작했으면 예시는 되살리지 않고 OVER다(D-153).
     * 다른 실행이 바꾼 칸과 합친 값을 저장할 수 없으면 묻지 않고 BLOCKED다(D-146).
     */
    public TaskSave update(Task task, TaskDraft opened, TaskDraft draft, Predicate<Overlap> ask,
            Supplier<EditScope> chooseScope) {
        return update(task, opened, draft, ask, chooseScope, new TaskEvents.Way(TaskEvents.Via.DIALOG));
    }

    /** way는 고친 길이고 기록만 한다. */
    public TaskSave update(Task task, TaskDraft opened, TaskDraft draft, Predicate<Overlap> ask,
            Supplier<EditScope> chooseScope, TaskEvents.Way way) {
        if (!draft.validate().isEmpty()) {
            return TaskSave.of(How.INVALID);
        }
        boolean sample = data.getSampleIds().contains(task.getId());
        app.refresh();
        if (sample && app.over()) { // 남지 않을 저장이라 묻지 않는다(S578).
            return TaskSave.of(How.OVER);
        }
        if (blocked(task, opened, draft) != null) {
            return TaskSave.of(How.BLOCKED);
        }
        TaskBook book = data.getBook();
        Overlap overlap = app.saveBook().overlap(task, opened, draft);
        if (overlap != null && !ask.test(overlap)) {
            return TaskSave.of(How.CANCELED);
        }
        if (sample && overlap != null) {
            app.refresh();
            if (app.over()) { // 겹침을 묻는 사이에 없어졌다.
                return TaskSave.of(How.OVER);
            }
        }
        EditScope scope = task.getSeriesId() == null ? EditScope.ONLY_THIS : chooseScope.get();
        if (scope == null) {
            return TaskSave.of(How.CANCELED);
        }
        Covered[] covered = new Covered[1];
        TaskSave[] made = new TaskSave[1];
        boolean[] left = new boolean[1];
        How saved = change(UPDATE, overlap, ask, () -> sample && app.over() || book.blocked(task, opened, draft) != null ? null : book.overlap(task, opened, draft),
                () -> {
                    made[0] = sample && app.over() ? TaskSave.of(How.OVER) // 다른 실행이 처음부터 시작해 없어진 예시는 쓰지 않는다.
                            : book.blocked(task, opened, draft) != null ? TaskSave.of(How.BLOCKED) : null; // 묻는 사이 저장할 수 없게 되었다.
                    if (made[0] == null) {
                        left[0] = book.leavesTime(task, opened, draft);
                        made[0] = new TaskSave(How.SAVED, TaskDiff.of(book, () -> covered[0] = book.save(task, opened, draft, scope)));
                    }
                }, () -> updated(way, scope, made[0].diff(), task.getId()));
        if (saved == How.SAVED && covered[0] != null) {
            onCovered.accept(covered[0]);
        }
        if (saved == How.SAVED && left[0]) {
            onTimeLeft.run();
        }
        return saved == How.SAVED ? made[0] : TaskSave.of(saved);
    }

    /** update가 저장하지 않았을 때 창에 보일 합친 값(06 4번, D-146). 다른 까닭이면 null이다. 파일의 값으로 보고 change 밖에서 부른다. */
    public TaskDraft blocked(Task task, TaskDraft opened, TaskDraft draft) {
        return app.saveBook().blocked(task, opened, draft);
    }

    /** 저장하지 않은 창의 시각이 새 기간 밖이라 다음에 보일 값에서 빠지는가(S572). blocked와 같은 값으로 본다. */
    public boolean leavesTime(Task task, TaskDraft opened, TaskDraft draft) {
        return app.saveBook().leavesTime(task, opened, draft);
    }

    /** 앞서 막힌 창에서 빠진 시각을 넣지 않은 채 저장했음을 알린다(S572). */
    public void timeLeft() {
        onTimeLeft.run();
    }

    /** 그 일의 파일의 값. 막힌 창의 다음 저장이 견주고(06 4번) 삭제한 창이 지워졌는지 본다(S571). 지워졌으면 null이다. */
    public Task stored(Task task) {
        return app.saveBook().find(task.getId());
    }

    /** 답한 겹침 overlap이 변경 안의 최신 값 now에서도 같거나 없으면 edit를 저장한다. 달라졌으면 저장하지 않고 ask에 다시 묻는다(S304). */
    private How change(String what, Overlap overlap, Predicate<Overlap> ask, Supplier<Overlap> now, Runnable edit, Runnable onSaved) {
        String asked = question(overlap);
        while (true) {
            Overlap[] other = new Overlap[1];
            String answered = asked;
            boolean saved = app.change(what, () -> {
                Overlap o = now.get();
                if (o == null || o.question().equals(answered)) {
                    edit.run();
                } else {
                    other[0] = o; // 묻는 사이 자리가 또 달라졌다.
                }
            }, () -> {
                if (other[0] == null) {
                    onSaved.run();
                }
            }, () -> { });
            if (other[0] == null || !saved) {
                return saved ? How.SAVED : How.NOT_SAVED;
            }
            if (!ask.test(other[0])) {
                return How.CANCELED;
            }
            asked = question(other[0]);
        }
    }

    /** 겹침 물음에서 취소한 창이 보일 날(06 3번, S304). 물을 때 부른다. */
    public LocalDate savedDay(Task task, TaskDraft opened, TaskDraft draft) {
        return data.getBook().savedDay(task, opened, draft);
    }

    /** 저장한 고침을 기록한다. 바뀐 것이 없으면 남기지 않는다. */
    private void updated(TaskEvents.Way way, EditScope scope, TaskDiff diff, String id) {
        if (!diff.isEmpty()) {
            data.usage().record(() -> TaskEvents.updated(data, way, scope, diff, id));
        }
    }

    private static String question(Overlap o) {
        return o == null ? null : o.question();
    }

    /**
     * UC-05, 06 4번 시각 빼기(D-72). 범위는 시각 고치기 창이 먼저 묻는다(seq-uc05). 고정 일정은 TaskBook이 바꾸지 않는다. 저장에
     * 실패하면 창이 남는다(O1). 펫은 말하지 않는다(프로토타입 clearTime).
     */
    public Change<TaskDiff> clearTime(Task task, EditScope scope) {
        return clearTime(task, scope, new TaskEvents.Way(TaskEvents.Via.CLEAR_TIME));
    }

    /** way는 뺀 길이고 기록만 한다. */
    public Change<TaskDiff> clearTime(Task task, EditScope scope, TaskEvents.Way way) {
        TaskBook book = data.getBook();
        return app.make(UPDATE, () -> TaskDiff.of(book, () -> book.clearTime(task, scope)).orNull(),
                diff -> updated(way, scope, diff, task.getId()));
    }

    /** UC-06, 06 5번. 확인과 범위는 부르는 쪽이 먼저 묻는다(seq-uc06). 저장에 실패하면 change가 되돌리고 알린다. 펫은 말하지 않는다. */
    public Change<TaskDiff> delete(Task task, DeleteScope scope) {
        return delete(task, scope, new TaskEvents.Way(TaskEvents.Via.DIALOG));
    }

    /** way는 지운 길이고 기록만 한다. */
    public Change<TaskDiff> delete(Task task, DeleteScope scope, TaskEvents.Way way) {
        TaskBook book = data.getBook();
        return app.make(DELETE, () -> {
            Task live = book.find(task.getId()); // 다른 실행이 되살린 일은 새 객체다(D-130).
            return TaskDiff.of(book, () -> book.delete(live != null ? live : task, scope)).orNull();
        }, diff -> {
            if (!diff.removed().isEmpty()) {
                data.usage().record(() -> TaskEvents.deleted(data, way, scope, diff.removed(), task.getId()));
            }
        });
    }

    /**
     * UC-05, 06 4번 끌어 놓기(D-99, seq-uc05-drag). minute은 손을 놓은 자리의 앱 하루의 분이고 dropStart로 놓을 시작을 구한다.
     * 마감이 지난 기간 할 일은 글 없이 null, 놓을 수 없는 날이면 바꾸지 않고 까닭 글이다. 끝낸 일이면 null이고, 겹치면 ask, 반복
     * 사본이면 chooseScope에 이 차례로 묻고 취소면 null이다. 놓으면 놓은 자리 옆 글(당겼으면 당긴 까닭)이고, 저장에 실패해
     * 되돌렸으면 글이 null이라 글 상자 없이 저장 실패 창만 보인다(S4 O1). 펫은 말하지 않는다(프로토타입 drop).
     * 묻기 전과 변경 안에서 최신 값으로 본다(D-137). 다른 실행이 지운 일이면 null이다.
     */
    public TaskSave placeAt(Task held, LocalDate day, int minute, Predicate<Overlap> ask, Supplier<EditScope> chooseScope) {
        app.refresh();
        TaskBook book = data.getBook();
        if (book.find(held.getId()) == null) {
            return TaskSave.of(How.INVALID).drop(PlaceEvents.Outcome.GONE);
        }
        Drop[] at = {drop(held, day, minute)};
        Overlap overlap = at[0].overlap();
        if (!at[0].can() || at[0].task().isDone()) {
            return TaskSave.of(How.INVALID).with(at[0].why()).drop(at[0].can() ? PlaceEvents.Outcome.DONE : at[0].no());
        }
        if (overlap != null && !ask.test(overlap)) {
            return TaskSave.of(How.CANCELED).drop(PlaceEvents.Outcome.OVERLAP_CANCEL);
        }
        EditScope scope = at[0].task().getSeriesId() == null ? EditScope.ONLY_THIS : chooseScope.get();
        if (scope == null) {
            return TaskSave.of(How.CANCELED).drop(PlaceEvents.Outcome.SCOPE_CANCEL);
        }
        String[] said = new String[1];
        TaskDiff[] diff = {TaskDiff.NONE};
        boolean[] gone = new boolean[1]; // 변경 뒤의 데이터는 앞의 값일 수 있다(D-153).
        How how = change(PLACE, overlap, ask, () -> (at[0] = drop(held, day, minute)).overlap(), () -> {
            gone[0] = book.find(held.getId()) == null;
            if (at[0].can()) {
                diff[0] = TaskDiff.of(book, () -> {
                    book.keep(at[0].task(), scope);
                    Task placed = book.placeAt(at[0].task(), day, at[0].start(), scope);
                    said[0] = placed == null ? null : md(placed.getDate()) + " " + book.timeText(placed) + "에 놓았어요";
                });
            }
        }, () -> {
            if (at[0].can()) {
                placedId = held.getId();
                placedAt = data.now();
            }
            updated(new TaskEvents.Way(TaskEvents.Via.DRAG), scope, diff[0], held.getId());
        });
        if (how != How.SAVED) {
            return TaskSave.of(how).drop(how == How.CANCELED ? PlaceEvents.Outcome.OVERLAP_CANCEL : PlaceEvents.Outcome.SAVE_FAILED);
        }
        int start = at[0].start();
        boolean pulled = Math.max(0, minute) / 30 * 30 > start;
        PlaceEvents.Outcome drop = !at[0].can() ? at[0].no() : said[0] != null || !diff[0].isEmpty()
                ? pulled ? PlaceEvents.Outcome.PULLED_UP : PlaceEvents.Outcome.PLACED
                : gone[0] ? PlaceEvents.Outcome.GONE : PlaceEvents.Outcome.DONE;
        return new TaskSave(how, diff[0], said[0] == null ? at[0].why() : pulled
                ? "다음 날 04:00까지 끝나야 해서 " + Task.hhmm(start) + (start >= Task.DAY ? "(다음 날)" : "") + "에 놓았어요"
                : said[0], drop);
    }

    /** 최신 값의 일(지워졌으면 잡아 둔 일), 놓을 수 없는 까닭과 그 글(없으면 null), 놓을 시작, 겹침. */
    private record Drop(Task task, PlaceEvents.Outcome no, String why, int start, Overlap overlap) {
        boolean can() {
            return no == null;
        }
    }

    /** 지금 값으로 held를 day의 minute 자리에 놓는 것(06 4번). 끝냈거나 지워진 일은 겹침이 없다. */
    private Drop drop(Task held, LocalDate day, int minute) {
        LocalDate today = data.today();
        TaskBook book = data.getBook();
        Task live = book.find(held.getId());
        Task task = live != null ? live : held;
        if (task.pastDue(today)) {
            return new Drop(task, PlaceEvents.Outcome.PAST_DUE, null, 0, null);
        }
        List<LocalDate> range = book.dropRange(task, today);
        if (day.isBefore(today)) {
            return new Drop(task, PlaceEvents.Outcome.PAST_DAY, "지난 날에는 놓을 수 없어요", 0, null);
        }
        if (day.isBefore(range.get(0)) || range.size() > 1 && day.isAfter(range.get(1))) {
            return new Drop(task, PlaceEvents.Outcome.OUT_OF_PERIOD, md(range.get(0)) + "부터 " + md(range.get(1)) + "까지 놓을 수 있어요", 0, null);
        }
        int start = book.dropStart(minute, task.getDurationMinutes());
        // 한 날만 보는 겹침: 놓을 날과 시작으로 만든 반복 없는 값이다(TimeEditor.draft와 같은 꼴, docs/porting/drag.md C2b).
        TaskDraft at = new TaskDraft(task.getKind(), task.getTitle(), task.getCategory(), day, null,
                LocalTime.of(start % Task.DAY / 60, start % 60), task.getDurationMinutes(), task.getMemo(), null, null,
                start >= Task.DAY, null, null, true, true);
        return new Drop(task, null, null, start, live == null || task.isDone() ? null : book.overlap(at, task));
    }

    /** UC-05, 06 4번 끌어 놓기의 되돌리기(D-99). 묻지 않고 change 하나로 놓은 날을 돌리고 남은 날의 글을 돌려준다(D-138). 없거나 저장에 실패하면 글이 null이다. 펫은 말하지 않는다. */
    public TaskSave undoPlace() {
        TaskBook book = data.getBook();
        String[] text = new String[1];
        if (book.canUndoPlace()) {
            data.usage().record(() -> PlaceEvents.acted(PlaceEvents.Note.PLACE_UNDO));
        }
        Change<TaskDiff> made = app.make(UNDO_PLACE, () -> TaskDiff.of(book, () -> text[0] = book.undoPlace()),
                diff -> {
                    updated(new TaskEvents.Way(TaskEvents.Via.UNDO), null, diff, null);
                    if (!diff.isEmpty() && placedId != null) {
                        data.usage().record(() -> PlaceEvents.undone(placedId, diff.edited().size(),
                                Math.max(0, ChronoUnit.SECONDS.between(placedAt, data.now()))));
                    }
                });
        return made.failed() ? TaskSave.of(How.NOT_SAVED) : new TaskSave(How.SAVED, made.value()).with(text[0]);
    }

    /** 덮은 칸을 되돌릴 수 있는가. 이 앱이 그 칸을 또 바꾸거나 끝내거나 지우면 거짓이다(S417). */
    public boolean canUndoCovered(Covered c) {
        return data.getBook().canUndoCovered(c);
    }

    /**
     * 06 4번 덮은 칸의 되돌리기(D-148). 덮은 칸만 다른 앱의 값으로 한다. 되돌리면 새로 겹치는 일이 있으면 answer에 묻고 취소면 그대로다(S554).
     * 되돌리지 않은 것을 알리는 글, 없거나 저장에 실패하면 글이 null이다.
     */
    public TaskSave undoCovered(Covered c, Predicate<Overlap> answer) {
        if (canUndoCovered(c)) {
            data.usage().record(() -> PlaceEvents.acted(PlaceEvents.Note.COVERED));
        }
        boolean[] again = new boolean[1];
        Predicate<Overlap> ask = o -> {
            again[0] = true;
            return answer.test(o);
        };
        app.refresh();
        TaskBook book = data.getBook();
        Overlap overlap = book.coveredOverlap(c);
        if (!book.canUndoCovered(c)) {
            return TaskSave.of(How.INVALID);
        }
        if (overlap != null && !ask.test(overlap)) {
            return TaskSave.of(How.CANCELED);
        }
        String[] text = new String[1];
        TaskDiff[] diff = new TaskDiff[1];
        How how = change(UNDO_PLACE, overlap, ask, () -> book.coveredOverlap(c),
                () -> diff[0] = TaskDiff.of(book, () -> text[0] = book.undoCovered(c)),
                () -> {
                    updated(new TaskEvents.Way(TaskEvents.Via.COVERED), null, diff[0], null);
                    if (!diff[0].isEmpty()) {
                        data.usage().record(() -> PlaceEvents.coveredUndone(diff[0].edited().get(0), again[0]));
                    }
                });
        return how == How.SAVED ? new TaskSave(how, diff[0]).with(text[0]) : TaskSave.of(how);
    }

    private static String md(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth();
    }

    /**
     * 06 31번 예시 지우기(D-74, D-94). 남은 예시가 없으면 묻지 않고 그대로다. 있으면 confirm에 물음 글(고친 예시가 있으면 그 수의 꼬리)을
     * 묻고 취소면 그대로다. 지우기면 change 하나 안에서 최신 값의 남은 예시를 다시 골라(06 22번) 하나씩 지우고 sampleIds와
     * sampleLooks, 둘러보기를 시작한 날(D-153)을 비운 뒤 펫이 SAMPLES_CLEARED를 말한다. 남은 예시가 없으면 아무것도 바꾸지 않는다. 받은 보상은 그대로다(D-19). 결과는 지운 수와 고쳐서 남은 예시의 수다(06 22번).
     */
    public Change<Cleared> clearSamples(Predicate<String> confirm) {
        return clearSamples(confirm, null);
    }

    /** place는 누른 자리이고 기록만 한다. */
    public Change<Cleared> clearSamples(Predicate<String> confirm, SamplePlace place) {
        List<Task> list = Examples.samples(data);
        if (list.isEmpty()) {
            return Change.none();
        }
        int kept = editedSamples();
        if (!confirm.test("예시 일정 " + list.size() + "개를 지울까요? 새로 넣은 일정은 그대로 남아요."
                + (kept > 0 ? " 고친 예시 " + kept + "개는 남아요." : ""))) {
            return Change.none();
        }
        return app.make(CLEAR_SAMPLES, () -> {
            List<Task> left = List.copyOf(Examples.samples(data));
            if (left.isEmpty()) {
                return null;
            }
            int edited = editedSamples();
            left.forEach(t -> data.getBook().delete(t, DeleteScope.ONLY_THIS));
            data.setSamples(Set.of(), Map.of());
            data.setTourDay(null);
            app.say(talk.say(Situation.SAMPLES_CLEARED), null);
            app.spoke(PetEvents.Spoken.SAMPLES_CLEARED, PetEvents.Balloon.HOME);
            return new Cleared(left.size(), edited);
        }, made -> data.usage().record(() -> Event.of("samples_cleared").with("place", place).with("deleted_count", made.deleted())
                .with("kept_edited", made.kept())));
    }

    private int editedSamples() {
        return (int) data.getBook().getTasks().stream()
                .filter(t -> data.getSampleIds().contains(t.getId()) && Examples.edited(data, t)).count();
    }

    /** 예시를 지운 자리. 둘러보기 끝내기 창의 "예시만 지우고 계속하기"는 null이다. */
    public enum SamplePlace { HOME, SETTINGS }

    /** 예시 지우기의 결과: 지운 수와 고쳐서 남은 예시의 수. */
    public record Cleared(int deleted, int kept) {
    }

    /**
     * UC-11, 06 18번 적용(seq-uc11). 놓은 일마다 날짜를 놓은 날로 옮기고 시작 시각을 넣는다. 걸리는 시간, 기간 첫날, 마감은 그대로다(D-65).
     * 놓지 못한 일은 바꾸지 않는다. change 하나로 저장한다. 최신 값으로 놓을 수 없는 줄이 있으면 아무것도 바꾸지 않고 다시 계산한 안을
     * 돌려준다(D-139). 저장에 실패해 되돌렸으면 안도 없다(O2). 펫은 말하지 않는다.
     */
    public Applied applyPlacement(Placement p) {
        return applyPlacement(p, new TaskEvents.Way(TaskEvents.Via.AUTO_PLACE));
    }

    /** way는 적용한 길이고 기록만 한다. */
    public Applied applyPlacement(Placement p, TaskEvents.Way way) {
        app.refresh();
        TaskBook book = data.getBook();
        boolean[] fits = {AutoPlacer.fits(p, book, data.now())};
        if (fits[0]) {
            Change<TaskDiff> made = app.make(AUTO_PLACE, () -> {
                fits[0] = AutoPlacer.fits(p, book, data.now());
                return !fits[0] ? null : TaskDiff.of(book, () -> p.placed().forEach(x -> book.placeAt(book.find(x.task().getId()), x.day(),
                        x.start().getHour() * 60 + x.start().getMinute(), EditScope.ONLY_THIS)));
            }, diff -> diff.edited().forEach(x -> updated(way, EditScope.ONLY_THIS,
                    new TaskDiff(List.of(), List.of(), List.of(x)), x.after().getId())));
            if (made.failed() || fits[0]) {
                return new Applied(made, null, Set.of());
            }
        }
        LocalDateTime now = data.now();
        Placement next = AutoPlacer.place(book, p.weekStart(), now);
        return next.count() > 0 ? new Applied(Change.none(), next, Set.of())
                : new Applied(Change.none(), null, AutoPlacer.gone(p, book, now));
    }

    /** 적용의 결과: 저장 실패와 놓은 일(06 22번), 같은 창에 다시 보일 안(없으면 null), 놓을 일이 없어 닫는 까닭. */
    public record Applied(Change<TaskDiff> made, Placement next, Set<Placement.Gone> gone) {
        /** 놓아서 저장했는가. */
        public boolean saved() {
            return made.changed();
        }
    }
}
