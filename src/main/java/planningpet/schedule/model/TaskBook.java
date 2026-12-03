package planningpet.schedule.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** 일정 다루기(06 3~7번). 앱 데이터의 일정 목록, 넣은 순 번호, 앱의 오늘을 받아 다룬다. */
public final class TaskBook {
    private final List<Task> tasks;
    private final LongSupplier nextSeq;
    private final Supplier<LocalDate> today;
    /** 지운 일정 가운데 보상을 받았던 것(06 데이터 절, D-19). */
    private final List<Task> deletedRewarded = new ArrayList<>();
    /** 끌어 놓기의 되돌리기(D-138). 놓기를 저장한 뒤 placing이 들어온다. 처음은 돌릴 날이 없다. */
    private PlaceUndo undo = new PlaceUndo(List.of());
    /** 지금 변경이 하는 놓기의 되돌리기. 없으면 null. */
    private PlaceUndo placing;
    /** 덮은 칸의 되돌리기(D-148). 저장한 뒤 covering이 들어오고, 이 앱이 그 칸을 또 바꾸면 버린다(S417). */
    private List<CoveredUndo> covers = List.of();
    /** 지금 변경이 덮은 칸의 되돌리기. 없으면 null. */
    private CoveredUndo covering;

    /** nextSeq는 앱 데이터의 다음 넣은 순 번호를 하나 꺼내고 늘린다. today는 앱의 오늘이다(못 끝낸 계획, D-67). */
    public TaskBook(List<Task> tasks, LongSupplier nextSeq, Supplier<LocalDate> today) {
        this(tasks, List.of(), nextSeq, today);
    }

    /** deletedRewarded는 저장에서 읽은 지운 일의 보상 기록이다(07 저장 형식 task 표의 deleted 열). */
    public TaskBook(List<Task> tasks, List<Task> deletedRewarded, LongSupplier nextSeq, Supplier<LocalDate> today) {
        this.tasks = new ArrayList<>(tasks);
        this.deletedRewarded.addAll(deletedRewarded);
        this.nextSeq = nextSeq;
        this.today = today;
    }

    /** 앱의 오늘(D-15). 생성자가 받은 today를 읽는다. */
    public LocalDate today() {
        return today.get();
    }

    /** 넣은 일정 모두. 바꿀 수 없는 목록이다. */
    public List<Task> getTasks() {
        return Collections.unmodifiableList(tasks);
    }

    /** id가 같은 목록의 일정. 다른 실행이 지웠으면 null이다(06 22번, D-130). */
    public Task find(String id) {
        return tasks.stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
    }

    /**
     * 06 22번. 다른 실행이 지운 일을 같은 id로 되살린다(D-130). 끝내고 지운 일은 지운 보상 기록에서 꺼내 끝냄과 보상을 가진다. 기록이
     * 없으면 지우기 전에 보상이 취소된 것이라, 남은 옛 보상을 지운다. 지워지지 않았으면 목록의 일정이다.
     */
    public Task revive(Task task) {
        Task live = find(task.getId());
        if (live != null) {
            return live;
        }
        Task back = deletedRewarded.stream().filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        if (back == null) {
            back = task;
            if (task.getRewardDay() != null) {
                task.unfinish();
            }
        }
        deletedRewarded.remove(back);
        tasks.add(back);
        return back;
    }

    /**
     * 06 3번. 검사(2번)를 통과한 입력으로 일정을 만든다. 반복이면 반복하는 날마다 같은 seriesId의 사본을 날짜 순으로 만든다(D-17,
     * D-64). 통과하지 않았거나 수정 창의 값(반복 칸을 검사하지 않은 값, D-42)이면 IllegalArgumentException.
     */
    public List<Task> add(TaskDraft draft) {
        if (draft.editing() || !draft.validate().isEmpty()) {
            throw new IllegalArgumentException("검사를 통과하지 않은 입력");
        }
        String series = draft.repeat() == null ? null : UUID.randomUUID().toString();
        List<LocalDate> days = draft.repeat() == null ? List.of(draft.date())
                : draft.repeat().dates(draft.date(), draft.repeatEnd(), Integer.MAX_VALUE - 1);
        List<Task> made = new ArrayList<>();
        for (LocalDate day : days) {
            made.add(make(draft, day, series));
        }
        tasks.addAll(made);
        return made;
    }

    /**
     * 06 3번 겹침 묻기(D-87). 입력이 들어갈 날(반복이면 사본마다)과 그 앞날, 다음 날의 시간표 일정(self는 빼고) 가운데 실제 시각으로
     * 겹치는 것(D-94). 날이 가장 이른, 그 안에서 실제 시작이 가장 이르고 넣은 순이 앞인 하나다. 시작 시각이 없거나 기간 할 일이면 null. 수정 창(self가 있음)은 그 날짜만 본다(D-42).
     */
    public Overlap overlap(TaskDraft draft, Task self) {
        Integer start = draft.startMinute();
        boolean period = draft.kind() == Kind.TASK && draft.repeat() == null && draft.dueDate() != null;
        if (start == null || period) {
            return null;
        }
        List<LocalDate> days = draft.repeat() == null || self != null ? List.of(draft.date())
                : draft.repeat().dates(draft.date(), draft.repeatEnd(), Integer.MAX_VALUE - 1);
        for (LocalDate day : days) {
            Overlap o = overlapOn(day, start, draft.durationMinutes(), self);
            if (o != null) {
                return o;
            }
        }
        return null;
    }

    /**
     * 06 3번. 창의 저장이 들어갈 자리(4번 칸마다 고르기)의 겹침이다(D-131, S304, S305). 이 창이 자리를 정하지 않았으면 null이다. 창이 보이는
     * 날과 다른 날의 일이면 날짜를 붙인다.
     */
    public Overlap overlap(Task task, TaskDraft opened, TaskDraft draft) {
        Task live = find(task.getId());
        if (live == null || draft.timeOnly() && live.isDone()) {
            return draft.timeOnly() ? null : overlap(draft, task);
        }
        TaskDraft merged = draft.onto(opened, TaskDraft.of(live, today.get()));
        Integer start = merged.startMinute();
        boolean period = merged.dueDate() != null;
        if (start == null || period && !start.equals(draft.startMinute())) {
            return null;
        }
        LocalDate day = period ? merged.placed() : merged.date();
        boolean shown = day.equals(draft.date()) && start.equals(draft.startMinute()) && merged.durationMinutes() == draft.durationMinutes();
        if (!shown && !draft.moves(opened)) {
            return null; // 다른 앱이 바꾼 자리다(S355, S382).
        }
        Overlap o = overlapOn(day, start, merged.durationMinutes(), live);
        return o == null || day.equals(draft.date()) ? o
                : new Overlap(o.other(), o.minutes(), o.other().getDate().equals(draft.date()));
    }

    /** 저장하지 않고 창에 보일 합친 값(06 4번, D-146). 저장할 수 있으면 null이다. 저장이 고치지 않는 지운 일과 끝낸 일(시각 고치기 창)도 null이다. */
    public TaskDraft blocked(Task task, TaskDraft opened, TaskDraft draft) {
        Task live = find(task.getId());
        return live == null || draft.timeOnly() && live.isDone() ? null : draft.blocked(opened, TaskDraft.of(live, today.get()));
    }

    /** 저장하면 창이 넣은 시각이 새 기간 밖이라 들어가지 않는가(S298, S561, S572). 저장이 고치지 않는 일이면 거짓이다. */
    public boolean leavesTime(Task task, TaskDraft opened, TaskDraft draft) {
        Task live = find(task.getId());
        return live != null && !(draft.timeOnly() && live.isDone()) && draft.leavesTime(opened, TaskDraft.of(live, today.get()));
    }

    /** 창의 저장이 들어갈 날(기간 할 일이면 놓일 날, 기간을 켠 창이면 첫날). 겹침 물음에서 취소한 창이 보일 날이다(06 3번, S304). */
    public LocalDate savedDay(Task task, TaskDraft opened, TaskDraft draft) {
        Task live = find(task.getId());
        if (live == null) {
            return draft.date();
        }
        TaskDraft merged = draft.onto(opened, TaskDraft.of(live, today.get()));
        return merged.placed() != null && draft.dueDate() == null ? merged.placed() : merged.date();
    }

    /** 한 날의 겹침. 두 일정은 서로의 끝이 서로의 시작보다 늦을 때만 겹친다(18번과 같다). */
    private Overlap overlapOn(LocalDate day, int start, int minutes, Task self) {
        return overlapOn(day, start, minutes, self, t -> true);
    }

    /** counts인 일정만 본다. */
    Overlap overlapOn(LocalDate day, int start, int minutes, Task self, Predicate<Task> counts) {
        int end = start + minutes;
        // D-94: 실제 시각으로 본다. 앞날 일정은 24시간을 빼고, 다음 날 일정은 더해 잰다.
        Overlap best = null;
        int bestStart = Integer.MAX_VALUE;
        for (int shift = -1; shift <= 1; shift++) {
            int off = shift * Task.DAY;
            for (Task t : timedOn(day.plusDays(shift))) {
                int s = t.startMinute() + off;
                int e = t.endMinute() + off;
                boolean earlier = s < bestStart || s == bestStart && t.getSeq() < best.other().getSeq();
                if (t != self && s < end && start < e && earlier && counts.test(t)) {
                    best = new Overlap(t, Math.min(end, e) - Math.max(start, s), shift == 0);
                    bestStart = s;
                }
            }
        }
        return best;
    }

    /**
     * 06 4번 칸마다 고르기(D-131). 두 창의 저장이다. opened는 창을 열 때의 값이고 최신 값에 건드린 칸만 넣는다. 다른 실행이 지운 일이면
     * 수정 창은 창의 값으로 다시 만든다(06 22번). 시각 고치기 창은 지웠거나 끝낸 일은 그대로 두고 뒤 사본에만 넣는다(S288, S290, S299, S300).
     * 덮은 칸, 없으면 null을 돌려준다(D-148).
     */
    public Covered save(Task task, TaskDraft opened, TaskDraft draft, EditScope scope) {
        Task live = find(task.getId());
        if (live == null && !draft.timeOnly()) {
            update(revive(task), draft, scope);
            return null;
        }
        Task now = live == null ? task : live;
        TaskDraft latest = TaskDraft.of(now, today.get());
        TaskDraft merged = draft.onto(opened, latest);
        if (!draft.timeOnly() && merged != draft && merged.startTime() == null) {
            live.setStart(null, false); // 수정 창에서 뺀 시각은 다른 앱이 놓은 기간 할 일에서도 빠진다.
        }
        update(draft.timeOnly() && (live == null || live.isDone()) ? now.copy() : live, merged, scope);
        Covered c = merged != draft ? Covered.of(now.getId(), opened, draft, latest, TaskDraft.of(now, today.get())) : null;
        covering = c == null ? null : new CoveredUndo(c, draft.timeOnly(), now, this);
        return c;
    }

    /**
     * 06 4번의 수정 창 저장. 제목, 유형, 날짜, 마감, 시작 시각, 걸리는 시간, 메모만 바꾸고 id, seq, 반복, 끝냄, 보상은 그대로 둔다(D-18).
     * 기간 할 일이면 입력의 날짜는 기간 첫날이고, 시각을 정해 둔 자리(날짜와 시작 시각)는 그대로 둔다(D-68, D-93). 반복 사본은 기간
     * 할 일이 되지 않는다(D-65). THIS_AND_AFTER면 같은 반복에서 원래 날짜와 같거나 뒤인 끝내지 않은 사본에 제목, 유형, 시작 시각,
     * 걸리는 시간, 메모를 넣는다(D-42, D-54). 종류가 다르면 IllegalArgumentException.
     */
    public void update(Task task, TaskDraft draft, EditScope scope) {
        if (task.getKind() != draft.kind()) {
            throw new IllegalArgumentException("종류는 바꿀 수 없다");
        }
        if (draft.timeOnly()) {
            updateTime(task, draft, scope);
            return;
        }
        LocalDate originalDate = task.getDate();
        task.setTitle(draft.title().strip());
        task.setCategory(draft.category());
        boolean period = task.getKind() == Kind.TASK && task.getSeriesId() == null && draft.dueDate() != null;
        if (period) {
            if (draft.placed() != null && draft.startTime() != null) { // 다른 앱의 기간이나 시각과 합친 값(D-131)
                task.setDate(draft.placed());
                task.setStart(draft.startTime(), draft.nextDay());
            } else if (!(task.period() && task.timed())) {
                task.setDate(draft.date());
                task.setStart(null, false);
            }
            task.setStartDay(draft.date());
            task.setDueDate(draft.dueDate());
        } else {
            task.setDate(draft.date());
            task.setStart(draft.startTime(), draft.nextDay());
            if (task.getSeriesId() == null) {
                task.setStartDay(null);
                task.setDueDate(null);
            }
        }
        task.setDurationMinutes(draft.durationMinutes());
        task.setMemo(draft.memo());
        if (scope == EditScope.THIS_AND_AFTER) {
            for (Task t : laterCopies(task, originalDate)) {
                t.setStart(task.getStartTime(), task.isNextDay());
                t.setDurationMinutes(task.getDurationMinutes());
                t.setTitle(task.getTitle());
                t.setMemo(task.getMemo());
                t.setCategory(task.getCategory());
            }
        }
    }

    /**
     * 06 4번을 시각 고치기 창(D-32)에서 부를 때. 시작 시각과 걸리는 시간만 넣고 날짜를 값의 날짜로 옮긴다. 기간 할 일은 창을 연 목록의
     * 날로 옮기고 기간은 둔다(D-65, D-68). THIS_AND_AFTER면 끝내지 않은 뒤 사본에 시작 시각과 걸리는 시간을 넣고, 고친 사본이
     * 옮긴 날 수("밤 4시", D-98)만큼 옮긴다(D-42). 기간 할 일에 정할 날이 오늘보다 앞이면(지난 날 목록, 마감이 지난 기간 할 일)
     * 아무것도 바꾸지 않는다(06 4번, D-99).
     */
    private void updateTime(Task task, TaskDraft draft, EditScope scope) {
        if (task.period() && draft.startTime() != null && draft.date().isBefore(today.get())) {
            return;
        }
        LocalDate originalDate = task.getDate();
        if (!task.period() || draft.startTime() != null) {
            task.setDate(draft.date());
        }
        task.setStart(draft.startTime(), draft.nextDay());
        task.setDurationMinutes(draft.durationMinutes());
        if (scope == EditScope.THIS_AND_AFTER) {
            long days = ChronoUnit.DAYS.between(originalDate, task.getDate());
            for (Task t : laterCopies(task, originalDate)) {
                t.setStart(task.getStartTime(), task.isNextDay());
                t.setDurationMinutes(task.getDurationMinutes());
                t.setDate(t.getDate().plusDays(days));
            }
        }
    }

    /**
     * 06 4번의 시각 빼기(D-72). 시작 시각을 뺀다. THIS_AND_AFTER면 같은 반복에서 날짜가 같거나 뒤인 끝내지 않은 사본의 시작 시각도
     * 뺀다(D-42). 기간 할 일은 계획한 날에서 빠져 오늘(첫날이 뒤면 첫날, 마감이 지났으면 마감)로 날짜를 옮기고 첫날과 마감은 둔다.
     * 고정 일정은 시작 시각이 있어야 하므로 아무것도 바꾸지 않는다(06 T-EDIT-6). 지웠거나 끝낸 일은 그대로 두고 뒤 사본만 뺀다(06 22번, S301).
     */
    public void clearTime(Task task, EditScope scope) {
        if (task.getKind() == Kind.FIXED) {
            return;
        }
        if (scope == EditScope.THIS_AND_AFTER) {
            laterCopies(task, task.getDate()).forEach(t -> t.setStart(null, false));
        }
        if (task.isDone() || find(task.getId()) == null) {
            return;
        }
        task.setStart(null, false);
        if (task.period()) {
            task.setDate(untimedDay(task));
        }
    }

    /** 시각 없는 기간 할 일의 날짜. 오늘이고, 첫날이 뒤면 첫날, 마감이 지났으면 마감이다. */
    LocalDate untimedDay(Task task) {
        LocalDate now = today.get();
        LocalDate from = now.isBefore(task.getStartDay()) ? task.getStartDay() : now;
        return from.isAfter(task.getDueDate()) ? task.getDueDate() : from;
    }

    /**
     * 06 4번 끌어 놓기의 놓을 시작(D-99). 놓은 자리의 앱 하루 분을 30분 단위로 내리고(음수는 0), 끝이 28:00을 넘으면 끝이 28:00인
     * 가장 늦은 자리로 당긴다.
     */
    public int dropStart(int minute, int durationMinutes) {
        return Math.min(Math.max(0, minute) / 30 * 30, Task.DAY_END - durationMinutes);
    }

    /**
     * 06 4번 끌어 놓기의 놓을 날(D-99). 첫날은 today이고 기간 할 일은 기간 첫날이 today보다 뒤면 그 첫날이다. 기간 할 일이면
     * [첫날, 마감] 둘, 아니면 [첫날] 하나다. 마감이 지난 기간 할 일은 첫날이 마감보다 뒤라 놓을 날이 없다.
     */
    public List<LocalDate> dropRange(Task task, LocalDate today) {
        if (!task.period()) {
            return List.of(today);
        }
        LocalDate from = task.getStartDay().isAfter(today) ? task.getStartDay() : today;
        return List.of(from, task.getDueDate());
    }

    /**
     * 06 4번 끌어 놓기(D-99). 날짜를 day로 옮기고 앱 하루의 분 start를 시작 시각으로 넣는다(24:00부터는 다음 날, D-77). 걸리는 시간,
     * 기간 첫날, 마감은 그대로다. THIS_AND_AFTER면 원래 날짜와 같거나 뒤인 끝내지 않은 사본에 시작 시각과 걸리는 시간만 넣고 날짜는
     * 놓은 사본만 옮긴다(D-42). 놓을 수 있는 날인지는 부르는 쪽이 dropRange로 본다(07 seq-uc05-drag 1f). 끝냈거나 지워진 일은 그대로
     * 두고 뒤 사본에만 넣는다(S339, S340). 놓인 일이나, 뒤 사본만 놓였으면 그 첫 사본을 돌려준다. 놓인 것이 없으면 null이다.
     */
    public Task placeAt(Task held, LocalDate day, int start, EditScope scope) {
        boolean stays = held.isDone() || find(held.getId()) == null;
        Task task = stays ? held.copy() : held;
        LocalDate originalDate = task.getDate();
        Task first = stays ? null : held;
        task.setDate(day);
        task.setStart(LocalTime.of(start % Task.DAY / 60, start % 60), start >= Task.DAY);
        if (scope == EditScope.THIS_AND_AFTER) {
            for (Task t : laterCopies(task, originalDate)) {
                t.setStart(task.getStartTime(), task.isNextDay());
                t.setDurationMinutes(task.getDurationMinutes());
                first = stays && (first == null || t.getDate().isBefore(first.getDate())) ? t : first;
            }
        }
        if (placing != null) {
            placing.placed(this);
        }
        return first;
    }

    /**
     * 06 4번 끌어 놓기의 되돌리기에 쓸 놓기 전 값(D-99, 프로토타입 keep). task의 날짜, 시작 시각, 다음 날, 걸리는 시간을 적고,
     * THIS_AND_AFTER면 placeAt이 함께 바꾸는 끝내지 않은 뒤 사본의 값도 적는다. 끝냈거나 지워져 놓이지 않는 task는 적지 않는다(D-138).
     * placeAt 바로 전에 부른다(07 seq-uc05-drag).
     */
    public void keep(Task task, EditScope scope) {
        List<Task> kept = new ArrayList<>(task.isDone() || find(task.getId()) == null ? List.of() : List.of(task));
        if (scope == EditScope.THIS_AND_AFTER) {
            kept.addAll(laterCopies(task, task.getDate()));
        }
        placing = new PlaceUndo(kept);
    }

    /** edit를 하고, 저장한 뒤에 부를 것을 돌려준다(07). 놓기였으면 그 되돌리기로 바꾸고, 돌릴 날이 edit 때문에 없어졌으면 버린다(D-138). 덮은 칸도 같다(D-148). */
    public Runnable watchUndo(Runnable edit) {
        boolean had = undo.any(this);
        PlaceUndo old = undo;
        Map<String, PlaceUndo.Spot> before = old.now(this);
        placing = null;
        List<CoveredUndo> kept = new ArrayList<>(covers);
        Map<CoveredUndo, CoveredUndo.Now> were = new HashMap<>();
        covers.forEach(u -> were.put(u, u.now(this)));
        covering = null;
        edit.run();
        kept.removeIf(u -> u.touched(were.get(u), u.now(this)));
        if (covering != null) {
            kept.add(covering);
        }
        covering = null;
        Map<String, PlaceUndo.Spot> after = old.now(this);
        PlaceUndo next = placing != null ? placing : had && !undo.any(this) ? new PlaceUndo(List.of()) : undo;
        placing = null;
        return () -> {
            undo = next;
            old.own(before, after);
            covers = kept;
        };
    }

    /** 되돌릴 놓기가 있는가. 다른 앱의 변경으로는 없어지지 않는다. */
    public boolean canUndoPlace() {
        return !undo.isEmpty();
    }

    /** 06 4번 끌어 놓기의 되돌리기(D-138). 남은 날을 알리는 글, 없으면 null을 돌려준다. 저장한 뒤에는 돌릴 날이 없다. */
    public String undoPlace() {
        String text = undo.undo(this);
        placing = new PlaceUndo(List.of());
        return text;
    }

    /** 덮은 칸을 되돌릴 수 있는가. 다른 앱의 변경으로는 없어지지 않는다(D-148). */
    public boolean canUndoCovered(Covered c) {
        return covers.stream().anyMatch(u -> u.covered == c);
    }

    /** 덮은 칸을 되돌리면 새로 겹치는 일, 없으면 null이다(S554). */
    public Overlap coveredOverlap(Covered c) {
        return covers.stream().filter(u -> u.covered == c).findFirst().map(u -> u.overlap(this)).orElse(null);
    }

    /** 06 4번 덮은 칸의 되돌리기(D-148). 되돌리지 않은 것을 알리는 글, 없으면 null을 돌려준다. */
    public String undoCovered(Covered c) {
        CoveredUndo.Plan p = covers.stream().filter(u -> u.covered == c).findFirst().map(u -> u.plan(this)).orElse(null);
        if (p != null && p.next() != null) {
            find(c.id()).setFrom(p.next());
        }
        return p == null ? null : p.text();
    }

    /**
     * 06 5번. ONLY_THIS는 task만, THIS_AND_AFTER는 같은 반복에서 날짜가 같거나 뒤인 끝내지 않은 사본도 지운다(끝낸 사본은 남긴다,
     * D-42). 받은 보상은 그대로 두고, 보상을 받았던 일정은 deletedRewarded에 남긴다(D-19).
     */
    public void delete(Task task, DeleteScope scope) {
        List<Task> gone = new ArrayList<>(List.of(task));
        if (scope == DeleteScope.THIS_AND_AFTER) {
            gone.addAll(laterCopies(task, task.getDate()));
        }
        tasks.stream().filter(gone::contains).filter(t -> t.getRewardDay() != null).forEach(deletedRewarded::add);
        tasks.removeIf(gone::contains);
    }

    /** 지운 일정 가운데 보상을 받았던 것. 바꿀 수 없는 목록이다. */
    public List<Task> getDeletedRewarded() {
        return Collections.unmodifiableList(deletedRewarded);
    }

    /** 받은 보상의 기록을 모두 지운다. 끝낸 일은 끝낸 채다(06 31번 처음부터 시작하기, D-153). */
    public void forgetRewards() {
        deletedRewarded.clear();
        tasks.forEach(Task::forgetReward);
    }

    /**
     * 06 22번의 되돌리기와 사본(07 AppData.copy, restore). 일정과 지운 보상 기록을 from의 값으로 바꾼다. id가 같은 일정이 이 목록이나
     * 지운 보상 기록에 있으면 그 객체에 값만 넣어, 창이 잡아 둔 일정이 되돌린 뒤에도 목록의 일정이다. 없으면 사본을 넣는다.
     */
    public void restore(TaskBook from) {
        Map<String, Task> mine = new HashMap<>();
        tasks.forEach(t -> mine.put(t.getId(), t));
        deletedRewarded.forEach(t -> mine.put(t.getId(), t));
        tasks.clear();
        deletedRewarded.clear();
        from.tasks.forEach(t -> tasks.add(take(mine, t)));
        from.deletedRewarded.forEach(t -> deletedRewarded.add(take(mine, t)));
    }

    private static Task take(Map<String, Task> mine, Task from) {
        Task same = mine.get(from.getId());
        if (same == null) {
            return from.copy();
        }
        same.setFrom(from);
        return same;
    }

    /** 보상 기록: 지운 일정 가운데 보상을 받았던 것, 이어서 남은 일정 가운데 보상을 받은 것(친밀도 27번, 통계 포인트 29번). */
    public List<Task> rewardHistory() {
        List<Task> all = new ArrayList<>(deletedRewarded);
        tasks.stream().filter(t -> t.getRewardDay() != null).forEach(all::add);
        return all;
    }

    /** 반복의 마지막 날짜(D-42). 끝낸 사본도 센다. 반복 사본이 아니면 그 날짜다. 수정 창의 반복 끝 칸이 보인다. */
    public LocalDate seriesEnd(Task task) {
        String series = task.getSeriesId();
        return tasks.stream().filter(t -> series != null && series.equals(t.getSeriesId())).map(Task::getDate)
                .max(LocalDate::compareTo).orElse(task.getDate());
    }

    /** task와 같은 반복에서 날짜가 from과 같거나 뒤인 끝내지 않은 다른 사본(D-42). 반복 사본이 아니면 없다. */
    private List<Task> laterCopies(Task task, LocalDate from) {
        String series = task.getSeriesId();
        return tasks.stream().filter(t -> t != task && !t.isDone() && series != null
                && series.equals(t.getSeriesId()) && !t.getDate().isBefore(from)).toList();
    }

    /**
     * 06 6번. date의 시간표 일정은 앱 하루의 시각 순(같으면 넣은 순)으로 timed에 둔다. 그날 보이는(Task.shownOn) 그 밖의 할 일은 넣은
     * 순으로, 끝내지 않은 기간 할 일 가운데 마감이 그날이면 dueToday, 뒤면 period, 나머지는 untimed다(D-70).
     */
    public DayPlan dayPlan(LocalDate date) {
        LocalDate now = today.get();
        List<Task> timed = tasks.stream()
                .filter(t -> t.onTimetable(now) && t.getDate().equals(date))
                .sorted(Comparator.comparingInt(Task::startMinute).thenComparingLong(Task::getSeq))
                .toList();
        List<Task> rest = tasks.stream()
                .filter(t -> t.getKind() == Kind.TASK && !t.onTimetable(now) && t.shownOn(date, now))
                .sorted(Comparator.comparingLong(Task::getSeq))
                .toList();
        List<Task> due = rest.stream().filter(t -> t.period() && !t.isDone() && t.getDueDate().equals(date)).toList();
        List<Task> period = rest.stream().filter(t -> t.period() && !t.isDone() && t.getDueDate().isAfter(date)).toList();
        List<Task> untimed = rest.stream().filter(t -> !due.contains(t) && !period.contains(t)).toList();
        return new DayPlan(date, due, timed, untimed, period);
    }

    /**
     * 06 6번의 거르기 "마감 임박"(D-140). 마감이 오늘부터 사흘 안인 기간 할 일을 마감, 줄의 날, 그날 목록의 차례로 세운다. 체크해도
     * 머무는 줄이 움직이지 않게 끝낸 일도 같은 차례로 든다(화면이 뺀다).
     */
    public List<Task> dueSoon() {
        LocalDate now = today.get();
        return tasks.stream().filter(t -> t.dueSoon(now))
                .sorted(Comparator.comparing(Task::getDueDate).thenComparing(t -> t.listDay(now))
                        .thenComparingInt(t -> t.listOrder(now)).thenComparingLong(Task::getSeq))
                .toList();
    }

    /**
     * 06 7번. 일정관리 오른쪽 목록: weekStart부터 7일 동안 보이는 시각 없는 할 일을 한 줄씩(줄의 날짜는 rowDay, D-105). 끝내지 않은
     * 기간 할 일은 마감 날이 그 주에 있고 줄의 날짜와 다르면 마감 날에 한 줄을 더한다(D-93). 줄의 날짜 순, 같은 날은 넣은 순.
     */
    public List<WeekRow> untimedOfWeek(LocalDate weekStart) {
        LocalDate now = today.get();
        List<WeekRow> rows = new ArrayList<>();
        tasks.stream().filter(t -> t.getKind() == Kind.TASK && !t.onTimetable(now)).forEach(t -> {
            LocalDate day = rowDay(t, weekStart, now);
            if (day == null) {
                return;
            }
            rows.add(new WeekRow(t, day));
            LocalDate due = t.getDueDate();
            boolean dueInWeek = t.period() && !t.isDone() && !due.isBefore(weekStart) && due.isBefore(weekStart.plusDays(7));
            if (dueInWeek && !due.equals(day) && t.shownOn(due, now)) {
                rows.add(new WeekRow(t, due));
            }
        });
        rows.sort(Comparator.comparing(WeekRow::day).thenComparingLong(r -> r.task().getSeq()));
        return rows;
    }

    /**
     * 목록 줄의 날짜(D-65, D-105): 그 주에서 보이는 날 가운데 오늘이거나 오늘 뒤인 첫날. 그런 날이 없으면(오늘이 없는 지난 주)
     * 그 주에서 보이는 마지막 날. 그 주에 보이지 않으면 null.
     */
    private static LocalDate rowDay(Task t, LocalDate weekStart, LocalDate today) {
        LocalDate last = null;
        for (int i = 0; i < 7; i++) {
            LocalDate day = weekStart.plusDays(i);
            if (t.shownOn(day, today)) {
                if (!day.isBefore(today)) {
                    return day;
                }
                last = day;
            }
        }
        return last;
    }

    /**
     * 펫 카드 막대 아래 글 "기간 할 일 {수}개 (~{월}/{일})"(06 13번, D-70). today의 기간 안에 할 일 수와 그 가운데 가장 가까운
     * 마감이다. 없으면 null.
     */
    public String periodNote(LocalDate today) {
        List<Task> list = dayPlan(today).period();
        return list.stream().map(Task::getDueDate).min(LocalDate::compareTo)
                .map(d -> "기간 할 일 " + list.size() + "개 (~" + d.getMonthValue() + "/" + d.getDayOfMonth() + ")")
                .orElse(null);
    }

    /**
     * 06 6번의 시각 글 "10:00~11:00". 자정에 끝나면 "24:00", 넘으면 "23:30~01:00(다음 날)", 자정 넘어 시작하면
     * "01:30~02:00(다음 날)"이다(D-77).
     */
    public String timeText(Task task) {
        return span(task.startMinute(), task.endMinute());
    }

    /** 06 6번의 마감 글 "~11/22까지". 마감이 없으면 null. */
    public String dueText(Task task) {
        LocalDate due = task.getDueDate();
        return due == null ? null : "~" + due.getMonthValue() + "/" + due.getDayOfMonth() + "까지";
    }

    /**
     * 06 6번. 오늘 목록에 없는 기간 할 일의 글. 시각을 정했으면 "11/19 14:00", 아니면 기간 "11/19~11/20"이다. 오늘 목록에 있으면
     * null(D-140)이고, 고른 날 picked가 오늘이 아니면 오늘 목록의 시각 있는 일도 "11/18 10:00"이다(D-142).
     */
    public String dayText(Task task, LocalDate picked) {
        LocalDate now = today.get();
        if (!task.getDate().isAfter(now) && (picked.equals(now) || !task.timedOnListDay(now))) {
            return null;
        }
        String from = md(task.getDate());
        if (!task.timed()) {
            return from + "~" + md(task.getDueDate());
        }
        return from + " " + Task.hhmm(task.startMinute()) + (task.startMinute() >= Task.DAY ? "(다음 날)" : "");
    }

    private static String md(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth();
    }

    /** 앱 하루의 분 start부터 end까지의 시각 글(timeText의 꼴). 겹침 물음 글(Overlap)과 끄는 상자 글(C2d)도 쓴다. */
    public static String span(int start, int end) {
        if (start >= Task.DAY) {
            return Task.hhmm(start) + "~" + Task.hhmm(end) + "(다음 날)";
        }
        String last = end == Task.DAY ? "24:00" : Task.hhmm(end) + (end > Task.DAY ? "(다음 날)" : "");
        return Task.hhmm(start) + "~" + last;
    }

    /** 그날 시간표에 놓인 일정. 끝낸 기간 할 일(D-66)과 못 끝낸 계획(D-67)은 빠진다. */
    private List<Task> timedOn(LocalDate date) {
        LocalDate now = today.get();
        return tasks.stream().filter(t -> t.onTimetable(now) && t.getDate().equals(date)).toList();
    }

    /** 06 데이터 절의 처음 값으로 day의 일정 하나를 만든다. 보상과 끝냄은 없다. */
    private Task make(TaskDraft d, LocalDate day, String series) {
        boolean period = d.kind() == Kind.TASK && d.repeat() == null && d.dueDate() != null;
        // D-68: 기간 할 일의 시각은 목록과 자동 배치로만 정하므로 시각 없이 만든다.
        return new Task(UUID.randomUUID().toString(), nextSeq.getAsLong(), d.kind(), d.title().strip(), day,
                period ? null : d.startTime(), d.durationMinutes(), d.memo(),
                !period && d.startTime() != null && d.nextDay(), d.category(), series, d.repeat(),
                period ? d.dueDate() : null, period ? day : null, false, null, 0, 0, null, null);
    }
}
