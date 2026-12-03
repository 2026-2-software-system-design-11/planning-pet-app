package planningpet.app.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.PerfEvents.Op;
import planningpet.app.model.RunEvents;
import planningpet.app.model.SaveEvents;
import planningpet.app.model.StateEvents;
import planningpet.app.model.Visits;
import planningpet.app.model.WindowEvents.Opening;
import planningpet.app.model.WindowEvents.Trigger;
import planningpet.app.model.WindowEvents.View;
import planningpet.app.model.WindowEvents;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Situation;
import planningpet.schedule.model.Reminder;
import planningpet.schedule.model.ReminderEvents;
import planningpet.schedule.model.ReminderKey;
import planningpet.schedule.model.Reminders;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.usage.model.Event;

/** 앱 하나의 controller. 도메인 controller의 변경을 저장과 함께 감싼다(06 22번, 07). */
public final class AppController {
    private final AppData data;
    private final DataStore store;
    /** 저장 실패 창을 띄우는 view의 함수. 창 내용을 받는다(07 "controller는 창을 모른다"). */
    private final Consumer<String> errors;
    private final Bubble bubble = new Bubble();
    private final PetTalk talk;
    private final Perf perf;
    /** 메인 달력에서 고른 날(D-106). S3의 달력이 잇는다. */
    private Supplier<LocalDate> homeDay;
    private boolean changing;
    /**
     * 이 change 안에서 sayAtHome이 말했는지(change 하나 동안만 쓰는 표시). change가 처음에 지운다. 다시 쓴 말은 새 말 수가 그대로라
     * 이 표시가 없으면 같은 변경의 다시 세기(D-106)가 넣은 말을 덮는다(docs/porting/schedule.md S5g).
     */
    private boolean saidAtHome;
    /** 창이 보이는 중인지. onWindowShown이 true로, onClose가 false로 둔다. */
    private boolean windowVisible;
    /** 창이 열린 때(nanoTime). 열린 적이 없으면 null이다. */
    private Long shownAt;
    /** 홈의 빠른 추가 칸에 글이 남았는가. 앱 창이 없으면 null이다. */
    private BooleanSupplier quickTyped;
    /** 앱 창의 모습. 앱 창이 없으면 null을 돌려준다. 사용 기록에만 쓴다. */
    private Supplier<View> view = () -> null;
    /** 연속 접속을 세는 저장이 실패한 날. 다음 저장이 함께 센다(06 12번, D-134). */
    private final NavigableSet<LocalDate> missed = new TreeSet<>();
    /** quit가 부르는 끝내기. Main이 넣는다(docs/porting/tray.md). */
    private Supplier<WindowEvents.Seen> seen = () -> new WindowEvents.Seen(windowVisible, false, false, false);
    private Runnable quit = () -> { };
    private boolean quitting;
    /** 앱 창이 있는데 최신 값에 펫이 없을 때 할 일(처음부터 시작함, D-153). 최신 값을 받는다. Main이 넣는다. null이면 앱 창이 없다. */
    private Consumer<AppData> ended;
    /** 처음부터 시작한 것을 보았다. 그 뒤 다른 실행이 또 시작해도 이 앱 창은 앞사람의 것이다(D-153). */
    private boolean gone;
    private boolean joined;
    /** 파일에서 다른 실행의 값을 읽은 때. 이 앱의 edit는 아직이다. Main이 펫 표정을 잇는다(D-157). */
    private Runnable read = () -> { };
    /** 이 앱이 마지막으로 브리핑한 날. 처음은 켤 때(다른 실행이 시작한 펫이면 그때) 파일의 마지막으로 연 날이다(D-157). */
    private LocalDate told;
    /** 마지막으로 연 날이 바뀌기 전의 값. 다른 실행이 오늘 먼저 열었을 때 쓴다(D-157). */
    private LocalDate openedBefore;
    /** 이번 실행에서 보낸 일정 시작 알림. 저장하지 않는다(06 17번). */
    private final Set<ReminderKey> sent = new HashSet<>();
    /** 저장하며 한 말의 기록. 저장된 뒤에 남기고 다음 change가 비운다. */
    private final List<Supplier<Event>> held = new ArrayList<>();

    public AppController(AppData data, DataStore store, Consumer<String> errors) {
        this.data = data;
        this.store = store;
        this.errors = errors;
        this.talk = new PetTalk(data);
        this.perf = new Perf(data);
        this.homeDay = data::today;
        told = data.getLastOpenDay();
    }

    public Bubble getBubble() { return bubble; }
    public Perf perf() { return perf; }
    public boolean isWindowVisible() { return windowVisible; }
    public void setHomeDay(Supplier<LocalDate> homeDay) { this.homeDay = homeDay; }
    public void setView(Supplier<View> view) { this.view = view; }

    public void setQuickTyped(BooleanSupplier quickTyped) { this.quickTyped = quickTyped; }
    /** 홈의 빠른 추가 칸에 글이 남았는가. 앱 창이 없으면 null이다. */
    public Boolean quickTyped() { return quickTyped == null ? null : quickTyped.getAsBoolean(); }
    /** 사용 기록에 적을 지금 창의 모습. Main이 잇는다. */
    public void setSeen(Supplier<WindowEvents.Seen> seen) { this.seen = seen; }
    WindowEvents.Seen seen() { return seen.get(); }
    public void setQuit(Runnable quit) { this.quit = quit; }
    public void setRead(Runnable read) { this.read = read; }
    public void setEnded(Consumer<AppData> ended) { this.ended = ended; }

    /** 첫 화면으로 돌아가며 만든 controller가 보낸 알림을 이어받는다. 보낸 알림은 실행에 하나다(06 17번). */
    public void keepSent(AppController before) { sent.addAll(before.sent); }

    /** 다른 실행이 시작한 펫의 앱 창이다. 처음 만난 말은 그 앱이 한다(S594). */
    public void join() {
        joined = true;
        told = data.getLastOpenDay();
    }

    /** 다른 실행이 처음부터 시작한 것을 파일에서 보았다(app.TourWatch, D-153). 데이터는 읽지 않고 ended를 한 번 부른다. */
    public void startedOver() {
        if (!gone) {
            end(data.copy());
        }
    }

    /**
     * 앱 창의 화면은 펫이 있어야 그려진다. 펫이 없어졌으면 알리지 않고 앞의 값 before로 돌려 두고 ended를 한 번 부른다(D-153). 입력 창이 떠
     * 있으면 앱 창은 그것이 닫힐 때까지 앞의 모습이다.
     */
    private void tell(AppData before) {
        if (!over()) {
            data.changed();
            return;
        }
        AppData latest = data.copy();
        data.restore(before);
        if (!gone) {
            end(latest);
        }
    }

    private void end(AppData latest) {
        gone = true;
        ended.accept(latest);
    }

    /** 처음부터 시작했는가. change의 edit 안에서는 다른 실행이 방금 저장한 값까지 본다. */
    public boolean over() {
        return ended != null && (gone || data.getPets().isEmpty());
    }

    /** 입력 창의 저장이 겹침을 잴 일정(06 3번). 다른 실행이 처음부터 시작했으면 없어진 예시가 없는 파일의 값이다(S567). change 밖에서 부른다. */
    public TaskBook saveBook() {
        if (!over()) {
            return data.getBook();
        }
        AppData latest = data.copy();
        store.refresh(latest);
        return latest.getBook();
    }

    /** 읽거나 저장하기 전의 마지막으로 연 날이 was였다. */
    private void opened(LocalDate was) {
        if (!Objects.equals(was, data.getLastOpenDay())) {
            openedBefore = was;
        }
    }

    private AppData shown() {
        return ended == null ? null : data.copy();
    }

    /** 저장하기 전의 물음을 최신 값으로 한다(06 3번, D-131). 달라졌으면 말풍선의 수를 다시 세고 데이터 변경 알림을 보낸다. */
    public void refresh() {
        refresh(Op.REFRESH, store::refresh);
    }

    /** 다른 실행이 그 일을 지웠는가. 사본에 읽어 데이터와 화면은 바꾸지 않는다. 잠겨 있으면 거짓이다(S248). */
    public boolean deleted(Task task) {
        AppData latest = data.copy();
        return store.refreshNow(latest) && latest.getBook().find(task.getId()) == null;
    }

    /** 떠 있는 창이 되풀이해 부르는 refresh. 다른 실행의 잠금을 기다리지 않아 화면이 굳지 않는다(D-145). */
    public void peek() {
        refresh(Op.PEEK, store::refreshNow);
    }

    private void refresh(Op op, Predicate<AppData> how) {
        LocalDate day = bubble.getRecountDay() != null ? bubble.getRecountDay() : homeDay.get();
        String list = talk.listKey(day);
        saidAtHome = false;
        AppData before = shown();
        LocalDate opened = data.getLastOpenDay();
        if (perf.time(op, () -> how.test(data))) {
            opened(opened);
            if (!over()) {
                read.run();
                recount(bubble.getNewLines(), day, list);
            }
            tell(before);
        }
    }

    /**
     * 06 22번. 저장소의 change로 최신 값 위에 edit를 적용해 저장한다(D-130). 저장에 실패하면 저장소가 값을 되돌리고, 알림을 보낸 뒤
     * errors에 창 내용을 넘긴다(D-135). edit가 예외를 던지면 저장하지 않고 그 예외를 다시 던진다(docs/porting/store.md). 되돌릴 때는 말풍선도
     * 되돌린다. 어느 길이든 데이터 변경 알림을 한 번 보낸다. 나의 방의 한 번 말은 처음에 비운다(D-56). 저장했으면 참, 되돌렸으면 거짓이다(06 22번 출력).
     */
    public boolean change(String what, Runnable edit) {
        return change(what, edit, () -> { }, () -> { });
    }

    /** onSaved는 커밋하고 잠금을 놓은 뒤, onFailed는 되돌린 뒤에 한 번 부른다. 둘 다 화면에 알리기 앞이고 기록만 한다(D-161). */
    public boolean change(String what, Runnable edit, Runnable onSaved, Runnable onFailed) {
        Bubble said = bubble.copy();
        LocalDate day = said.getRecountDay() != null ? said.getRecountDay() : homeDay.get();
        String list = talk.listKey(day);
        bubble.setRoomLine(null);
        saidAtHome = false;
        held.clear();
        IOException failure = null;
        AppData before = shown();
        LocalDate opened = data.getLastOpenDay();
        Runnable[] kept = new Runnable[1];
        long from = System.nanoTime();
        try {
            store.change(data, () -> data.usage().inEdit(() -> { // 저장의 잠금을 쥔 동안 부른 기록은 버린다(D-161).
                read.run();
                if (!over()) { // 펫의 첫말이 처음 켠 때와 같게 연속 접속을 남기지 않는다(D-153).
                    Visits visits = new Visits(data);
                    missed.forEach(visits::recordMissed);
                }
                kept[0] = data.getBook().watchUndo(() -> apply(edit));
            }));
        } catch (RuntimeException e) {
            bubble.restore(said);
            data.changed();
            throw e;
        } catch (IOException e) {
            bubble.restore(said);
            failure = e;
        } finally {
            opened(opened);
        }
        long nanos = System.nanoTime() - from;
        perf.add(Op.SAVE, nanos);
        long millis = nanos / 1_000_000;
        boolean saved = failure == null;
        if (!saved) {
            IOException cause = failure;
            data.usage().record(() -> SaveEvents.failed(what, cause));
        }
        data.usage().record(() -> SaveEvents.timed(data, what, saved, millis));
        data.usage().safely(saved ? onSaved : onFailed);
        if (saved) {
            held.forEach(data.usage()::record);
        }
        if (saved && missed.contains(data.today())) {
            snapshot(StateEvents.Trigger.MISSED_SAVE);
        }
        if (saved && !missed.isEmpty()) {
            told = missed.last();
            missed.clear();
        }
        if (saved) {
            kept[0].run();
        }
        if (saved && !over()) {
            recount(said.getNewLines(), day, list);
        }
        tell(before);
        if (!saved) { // 창이 떠 있는 동안 뒤 화면이 바꾸기 전 모습이게 알린 뒤에 띄운다(D-135).
            errors.accept(what + " 저장에 실패해서 바꾸기 전으로 돌렸어요.");
        }
        return saved;
    }

    /** change와 같고, edit가 최신 값에서 바꾼 것을 결과로 돌려준다. 바꾸지 않았으면 edit가 null을 돌려준다. */
    public <T> Change<T> make(String what, Supplier<T> edit) {
        return make(what, edit, made -> { });
    }

    /** changed는 바뀐 것이 저장된 때만 그 값으로 부른다(Change.changed()와 같은 조건). */
    public <T> Change<T> make(String what, Supplier<T> edit, Consumer<T> changed) {
        return make(what, edit, changed, () -> { });
    }

    /** changed와 onFailed는 change의 onSaved, onFailed와 같은 때에 부르고 기록만 한다. */
    public <T> Change<T> make(String what, Supplier<T> edit, Consumer<T> changed, Runnable onFailed) {
        AtomicReference<T> made = new AtomicReference<>();
        boolean saved = change(what, () -> made.set(edit.get()), () -> {
            if (made.get() != null) {
                changed.accept(made.get());
            }
        }, onFailed);
        return new Change<>(!saved, saved ? made.get() : null);
    }

    /** edit를 하는 동안 say가 알림을 보내지 않게 한다. */
    private void apply(Runnable edit) {
        changing = true;
        try {
            edit.run();
        } finally {
            changing = false;
        }
    }

    /**
     * D-106: 이 변경이 새 말을 하지 않았고 말풍선이 보는 날의 목록이 바뀌었거나 넣었다고 한 일이 없어지거나 바뀌었으면(D-136) 그날 수를
     * 다시 센다. 다시 쓴 말은 새 말이 아니다.
     */
    private void recount(int newLines, LocalDate day, String list) {
        boolean gone = bubble.addedGone(data.getBook());
        if (saidAtHome || bubble.getNewLines() != newLines || !gone && list.equals(talk.listKey(day))) {
            return;
        }
        Supplier<String> how = bubble.getRecount() != null ? bubble.getRecount() : talk.dayLine(day);
        bubble.retell(how.get());
        bubble.follow(day, how);
    }

    /**
     * 펫이 새 말을 한다. day는 그 말이 세는 날이고 수가 없는 말이면 null이다(docs/porting/pet-talk.md). change 밖이면 저장할 데이터가
     * 바뀌지 않으므로 알림만 보낸다(06 읽는 법).
     */
    public void say(String line, LocalDate day) {
        bubble.say(line);
        if (day != null) {
            bubble.follow(day, talk.dayLine(day));
        }
        if (!changing) {
            data.changed();
        }
    }

    /**
     * 홈 말풍선에만 남기는 말(D-94). 다시 쓴 말이라 새 말 수가 늘지 않아 일정관리 말풍선은 SCHEDULE_HINT 그대로다(06 16번 다시 세기 3).
     * day는 say와 같다. change 안에서 부르고, 그 change의 다시 세기는 이 말을 덮지 않는다(saidAtHome).
     */
    public void sayAtHome(String line, LocalDate day) {
        bubble.retell(line);
        bubble.follow(day, day != null ? talk.dayLine(day) : null);
        saidAtHome = true;
    }

    /** 나의 방 말풍선에 한 번 보일 말(BOUGHT, ADOPTED). change 안에서 부르고 다음 change가 비운다(D-56, 07). */
    public void sayInRoom(String line) {
        bubble.setRoomLine(line);
    }

    /** 펫이 한 새 말의 종류를 남긴다. 말한 자리에서 함께 부른다. change 안이면 저장된 뒤에 남긴다(docs/data/events-d.md). */
    public void spoke(PetEvents.Spoken kind, PetEvents.Balloon place) {
        spoke(kind, place, PetEvents.Trigger.USER);
    }

    private void spoke(PetEvents.Spoken kind, PetEvents.Balloon place, PetEvents.Trigger trigger) {
        Supplier<Event> event = () -> PetEvents.spoke(kind, place, trigger);
        if (changing) {
            held.add(event);
        } else {
            data.usage().record(event);
        }
    }

    /** 켜 둔 채 날이 바뀌었다(06 23번). 창이 보이는 때만 부른다. */
    void onDayRolled() {
        onWindowShown(Trigger.DAY_ROLL);
    }

    /** 06 15번. 그날 처음이면 연속 접속을 세고(12번) 말한다. BRIEFING과 WELCOME_BACK은 오늘 목록을 따라 다시 센다(D-106). */
    public void onWindowShown() {
        onWindowShown(Trigger.LAUNCH);
    }

    /** cause는 사용 기록에만 쓴다. */
    public void onWindowShown(Trigger cause) {
        PetEvents.Trigger trigger = cause == Trigger.DAY_ROLL ? PetEvents.Trigger.DAY_ROLL : PetEvents.Trigger.WINDOW;
        if (over()) { // 곧 첫 화면이 된다(D-153).
            return;
        }
        boolean was = windowVisible;
        if (!windowVisible) {
            shownAt = System.nanoTime();
        }
        windowVisible = true;
        LocalDate today = data.today();
        LocalDate last = data.getLastOpenDay();
        if (today.equals(last) && today.equals(told)) {
            recordShown(cause, was, new Opening(false, 0L, Situation.USUAL, null));
            say(talk.say(Situation.USUAL), today);
            spoke(PetEvents.Spoken.USUAL, PetEvents.Balloon.HOME, trigger);
            return;
        }
        LocalDate before = today.equals(last) ? openedBefore : last;
        Situation situation = before == null ? joined ? Situation.USUAL : Situation.FIRST_RUN
                : ChronoUnit.DAYS.between(before, today) >= 8 ? Situation.WELCOME_BACK : Situation.BRIEFING;
        Long days = before == null ? null : ChronoUnit.DAYS.between(before, today);
        boolean[] first = {!today.equals(last)};
        Runnable shown = brief(situation, today, trigger);
        missed.remove(today); // 지금 다시 세고 브리핑한다.
        boolean saved = change("연속 접속", () -> {
            if (over()) {
                return;
            }
            first[0] = !today.equals(data.getLastOpenDay());
            Runnable latest = brief(situation, today, trigger); // 목록과 같은 최신 값의 말이다(D-130).
            new Visits(data).recordOpen(today);
            latest.run();
            bubble.setBriefedDay(today);
        }, () -> {
            recordShown(cause, was, new Opening(first[0], days, situation, true));
            snapshot(cause == Trigger.DAY_ROLL ? StateEvents.Trigger.DAY_ROLL : StateEvents.Trigger.FIRST_OPEN);
        },
                () -> recordShown(cause, was, new Opening(first[0], days, situation, false)));
        if (saved) {
            told = today;
        } else { // 저장에 실패해 되돌렸어도 브리핑은 보인다(02 UC-01 4a).
            missed.add(today);
            shown.run();
            data.changed();
        }
    }

    private void recordShown(Trigger trigger, boolean was, Opening opening) {
        if (!over()) {
            data.usage().record(() -> WindowEvents.shown(trigger, was, opening, data.getStreak(), seen(), view.get()));
        }
    }

    private void snapshot(StateEvents.Trigger trigger) {
        if (!over()) {
            data.usage().record(() -> StateEvents.snapshot(data, trigger, view.get()));
        }
    }

    /** 지금 값으로 브리핑의 말을 만든다. 돌려준 것을 부르면 그 말을 한다. */
    private Runnable brief(Situation situation, LocalDate today, PetEvents.Trigger trigger) {
        Supplier<String> how = situation == Situation.FIRST_RUN ? null
                : situation == Situation.USUAL ? talk.dayLine(today) : talk.recount(situation);
        String line = how != null ? how.get() : talk.say(situation);
        return () -> {
            bubble.say(line);
            if (how != null) {
                bubble.follow(today, how);
            }
            spoke(PetEvents.Spoken.valueOf(situation.name()), PetEvents.Balloon.HOME, trigger);
        };
    }

    /**
     * 06 25번 창 닫기. 트레이가 없으면 끝낸다(D-29). 있으면 창을 숨기고, 처음이면 그 기록을 저장한다. 저장에 실패해도 안내는 띄우고
     * 다음 닫기에서 다시 안내한다(02 UC-19 1c).
     */
    public CloseAction onClose(boolean traySupported) {
        if (!traySupported) {
            return CloseAction.QUIT;
        }
        windowVisible = false;
        if (data.isTrayNoticeShown()) {
            hidden(false);
            return CloseAction.HIDE;
        }
        change("처음 창 닫기 안내", () -> data.setTrayNoticeShown(true));
        hidden(true);
        return CloseAction.HIDE_WITH_NOTICE;
    }

    private void hidden(boolean notice) {
        data.usage().record(() -> WindowEvents.hidden(notice, quickTyped(),
                shownAt == null ? null : (System.nanoTime() - shownAt) / 1_000_000_000L));
    }

    /** 트레이 메뉴의 끝내기와 macOS Cmd+Q(06 25번). 변경마다 이미 저장했으므로 끝내기만 한다. */
    public void quit(RunEvents.Via via) {
        if (!quitting) {
            quitting = true; // 실행에 한 건이다(docs/data/events-g.md).
            perf.all();
            data.usage().record(() -> RunEvents.quit(via));
        }
        quit.run();
    }

    /** 06 17번. 지금 보낼 일정 시작 알림을 고르고 보낸 것으로 적는다. Tray의 30초 타이머가 부른다(07). */
    public List<Reminder> dueReminders(LocalDateTime now) {
        List<Reminder> due = Reminders.due(data.getBook(), now, sent);
        for (Reminder r : due) {
            data.usage().record(() -> ReminderEvents.shown(data, r, seen()));
        }
        return due;
    }
}
