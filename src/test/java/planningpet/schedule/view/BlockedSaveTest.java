package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Color;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.TourController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.common.view.Ui;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.usage.MemoryUsageLog;

/** 한 파일을 읽은 두 앱. B의 창이 열린 사이 A가 다른 칸을 바꿔, 합친 값을 저장할 수 없다(06 4번, D-146). */
@ExtendWith(ThemeOn.class)
class BlockedSaveTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> closed = new ArrayList<>();
    private Run b;
    private boolean failing;
    /** 새 기간 밖이라 넣지 않은 시각을 알린 수. */
    private int left;

    /** failing이면 저장이 실패하는 to. */
    private DataStore failing(DataStore to) {
        return (DataStore) Proxy.newProxyInstance(DataStore.class.getClassLoader(), new Class<?>[] {DataStore.class}, (p, method, args) -> {
            if (failing && method.getName().equals("change")) {
                throw new IOException();
            }
            return method.invoke(to, args);
        });
    }

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final AppController app = new AppController(data, failing(store), e -> { });
        final TaskController tasks = new TaskController(data, app);
        final Task task = data.getBook().getTasks().get(0);

        /** 다른 앱이 열 때의 값에서 wrote로 저장한다. */
        void save(Tasks.Spec wrote) {
            tasks.update(task, TaskDraft.of(task, d(16)), TaskDraft.of(wrote.task(), d(16)), o -> true, () -> EditScope.ONLY_THIS);
        }
    }

    private void start(Tasks.Spec first) throws Exception {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(Apps.data(NOW, first.task()));
        b = new Run();
        left = 0;
        b.tasks.setOnTimeLeft(() -> left++);
    }

    private static Tasks.Spec night(String title) {
        return task(title, d(18)).id("과제").at("20:00").minutes(60);
    }

    private TaskDialog dialog() {
        TaskDialog w = new TaskDialog(b.data, Apps.clock(NOW), b.tasks, b.task, d(18));
        w.close = () -> closed.add("닫음");
        w.ask = o -> fail();
        return w;
    }

    private String saved() {
        Task t = new Run().task;
        return t.getTitle() + " " + t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getDurationMinutes()
                + (t.period() ? " " + t.getStartDay().getDayOfMonth() + "~" + t.getDueDate().getDayOfMonth() : "");
    }

    @Test
    void tTwo18Window() throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        new Run().save(night("보고서").memo("초안").minutes(480));
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("보고서", "22:00", 480, "초안", "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.form.title.getText(),
                w.form.start.getValue(), w.form.minutes.getValue(), w.form.memo.getText(), w.form.error("시작 시각"), closed));
        assertEquals("보고서 18 20:00 480", saved());
        w.form.minutes.setValue(60);
        assertEquals("", w.form.error("시작 시각"));
        w.save.doClick();
        assertEquals(List.of("보고서 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    /** 합친 뒤에 뜬 빨간 글의 사용 기록(docs/data/events-c.md). */
    @Test
    void mergedErrors() throws Exception {
        start(night("과제"));
        MemoryUsageLog log = MemoryUsageLog.on(b.data, Apps.clock(NOW));
        TaskDialog w = dialog();
        new Run().save(night("보고서").minutes(480));
        w.form.start.setValue("22:00");
        w.save.doClick();
        w.save.doClick();
        start(night("과제"));
        MemoryUsageLog second = MemoryUsageLog.on(b.data, Apps.clock(NOW));
        TimeEditor e = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks).from(b.data, new By(From.HOME_PILL, ListPlace.HOME));
        new Run().save(night("보고서").minutes(480));
        e.start.setValue("22:00");
        e.save.doClick();
        assertEquals(List.of("task_dialog start start_end 1 true", "task_dialog start start_end 2 false"), errors(log));
        assertEquals(List.of("time_editor start start_end 1 true"), errors(second));
    }

    private static List<String> errors(MemoryUsageLog log) {
        return log.all("form_error_shown").stream().map(e -> e.get("place") + " " + e.get("field") + " " + e.get("message_id") + " "
                + e.get("press_no") + " " + e.get("after_merge")).toList();
    }

    @Test
    void tTwo51Window() throws Exception {
        start(task("과제", d(16)).period(d(16), d(22)));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(20)).period(d(20), d(22)));
        Ui.setDate(w.form.due, d(18));
        w.save.doClick();
        assertEquals(List.of(d(20), d(18), "마감일이 시작일보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date), Ui.dateOf(w.form.due),
                w.form.error("마감"), closed));
        assertEquals("과제 20 null 30 20~22", saved());
        Ui.setDate(w.form.due, d(21));
        w.save.doClick();
        assertEquals(List.of("과제 20 null 30 20~21", List.of("닫음")), List.of(saved(), closed));
    }

    /** A가 a를 차례로 저장해 기간을 켰고 B는 day로 22:00을 저장한다(S468, S474, S475, S476). 시작 칸은 22:00인 채 흐리다. */
    private TaskDialog periodOn(int day, Tasks.Spec... a) throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        for (Tasks.Spec s : a) {
            new Run().save(s.minutes(480));
        }
        String kept = saved();
        Ui.setDate(w.form.date, d(day));
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of(true, d(22), 480, "22:00", false, false, "다음 날 04:00까지 끝나야 해요", List.of()), List.of(
                w.form.period.isSelected(), Ui.dateOf(w.form.due), w.form.minutes.getValue(), w.form.start.getValue(),
                w.form.start.isEnabled(), w.form.timed.isEnabled(), w.form.error("시작 시각"), closed));
        assertEquals(kept, saved());
        return w;
    }

    private TaskDialog periodOn() throws Exception {
        return periodOn(18, task("과제", d(18)).period(d(18), d(22)));
    }

    /** 360분까지 줄여 저장한다. */
    private void shorter(String then, TaskDialog w, LocalDate first) {
        assertEquals(first, Ui.dateOf(w.form.date));
        w.form.minutes.setValue(365);
        assertEquals("다음 날 04:00까지 끝나야 해요", w.form.error("시작 시각"));
        w.form.minutes.setValue(360);
        assertEquals("", w.form.error("시작 시각"));
        w.save.doClick();
        assertEquals(List.of(then, List.of("닫음"), 0), List.of(saved(), closed, left));
    }

    @Test
    void tTwo53Shorter() throws Exception {
        shorter("과제 18 22:00 360 18~22", periodOn(), d(18));
    }

    @Test
    void tTwo55OtherFirstDay() throws Exception {
        shorter("과제 18 22:00 360 17~22", periodOn(18, task("과제", d(17)).period(d(17), d(22))), d(17));
    }

    @Test
    void tTwo55DayToo() throws Exception {
        shorter("과제 19 22:00 360 19~22", periodOn(19, task("과제", d(18)).period(d(18), d(22))), d(19));
    }

    /** A가 시각도 정했다(S476). */
    private TaskDialog placed() throws Exception {
        return periodOn(18, task("과제", d(18)).period(d(18), d(22)), task("과제", d(18)).period(d(18), d(22)).at("10:00"));
    }

    @Test
    void tTwo55PlacedToo() throws Exception {
        shorter("과제 18 22:00 360 18~22", placed(), d(18));
    }

    @Test
    void tTwo55PlacedCancel() throws Exception {
        placed().cancel.doClick();
        assertEquals(List.of("과제 18 10:00 480 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** A가 11-18 16:00에 놓았고 B가 기간을 first부터 due까지로 저장한다(S472, S473). */
    private TaskDialog placedOutside(int first, int due, String problem) throws Exception {
        start(task("과제", d(16)).period(d(16), d(22)));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(16), d(22)).at("16:00"));
        Ui.setDate(w.form.date, d(first));
        Ui.setDate(w.form.due, d(due));
        w.save.doClick();
        assertEquals(List.of(d(first), d(due), problem, false, false, List.of()), List.of(Ui.dateOf(w.form.date), Ui.dateOf(w.form.due),
                w.form.error("마감"), w.form.start.isEnabled(), w.form.timed.isEnabled(), closed));
        assertEquals("과제 18 16:00 30 16~22", saved());
        return w;
    }

    @Test
    void tTwo54DueBeforePlaced() throws Exception {
        TaskDialog w = placedOutside(16, 17, "마감일이 시각을 정해 둔 11/18(수)보다 전이에요");
        new Run().save(task("과제", d(18)).period(d(16), d(22)).at("17:00")); // 이 창은 시각을 바꾸지 않았다.
        Ui.setDate(w.form.due, d(19));
        w.save.doClick();
        assertEquals(List.of("과제 18 17:00 30 16~19", List.of("닫음")), List.of(saved(), closed));
    }

    @Test
    void tTwo54StartAfterPlaced() throws Exception {
        placedOutside(20, 22, "시작일이 시각을 정해 둔 11/18(수)보다 후예요").cancel.doClick();
        assertEquals(List.of("과제 18 16:00 30 16~22", List.of("닫음")), List.of(saved(), closed));
    }

    @Test
    void tTwo53PeriodOff() throws Exception {
        TaskDialog w = periodOn();
        w.form.period.doClick(0);
        assertEquals(List.of("22:00", true), List.of(w.form.start.getValue(), w.form.start.isEnabled()));
        w.form.timed.doClick(0);
        assertEquals(null, w.form.draft().startTime());
        w.form.timed.doClick(0);
        w.form.minutes.setValue(60);
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    /** 기간을 껐다 켜면 22:00이 다시 값이다(S489). */
    @Test
    void tTwo56PeriodOffOn() throws Exception {
        TaskDialog w = periodOn();
        w.form.period.doClick(0);
        assertEquals(true, w.form.start.isEnabled());
        w.form.period.doClick(0);
        w.save.doClick();
        assertEquals(List.of(true, "22:00", false, false, "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.form.period.isSelected(),
                w.form.start.getValue(), w.form.start.isEnabled(), w.form.timed.isEnabled(), w.form.error("시작 시각"), closed));
        assertEquals("과제 18 null 480 18~22", saved());
        shorter("과제 18 22:00 360 18~22", w, d(18));
    }

    /** 겹침을 취소해도 시작일 칸은 기간의 첫날이다. */
    @Test
    void tTwo58CancelKeepsFirstDay() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        new Run().tasks.add(task("스터디", d(18)).kind(Kind.FIXED).at("22:00").minutes(60).draft(), o -> true);
        w.form.minutes.setValue(360);
        w.ask = o -> false;
        w.save.doClick();
        assertEquals(List.of(d(17), "22:00", "과제 17 null 480 17~22", List.of()), List.of(Ui.dateOf(w.form.date),
                w.form.start.getValue(), saved(), closed));
        w.ask = o -> true;
        shorter("과제 18 22:00 360 17~22", w, d(17));
    }

    /** 다른 앱이 완료를 풀면 앱의 오늘을 다시 본다. */
    @Test
    void tTwo59Undone() throws Exception {
        start(task("과제", d(16)).period(d(16), d(22)).done(d(16)));
        TaskDialog w = dialog();
        Run a = new Run();
        new RewardController(a.data, a.app).uncomplete(a.task);
        Ui.setDate(w.form.date, d(10));
        Ui.setDate(w.form.due, d(14));
        w.save.doClick();
        assertEquals(List.of(d(10), d(14), "마감일이 오늘보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date),
                Ui.dateOf(w.form.due), w.form.errorText(), closed));
        Ui.setDate(w.form.due, d(18));
        w.save.doClick();
        assertEquals(List.of("과제 10 null 30 10~18", List.of("닫음")), List.of(saved(), closed));
    }

    /** "밤 4시"로 옮긴 날짜와 시각은 막힌 창에도 남는다. */
    @Test
    void tTwo60Night() throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(18), d(18)).minutes(60));
        TypedFieldTest.type(w.form.start, "밤 4시");
        w.save.doClick();
        assertEquals(List.of(d(19), d(18), "04:00", false, "마감일이 시작일보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date),
                Ui.dateOf(w.form.due), w.form.start.getValue(), w.form.startNotice.isVisible(), w.form.errorText(), closed));
        Ui.setDate(w.form.due, d(22));
        w.save.doClick();
        assertEquals(List.of("과제 19 04:00 60 19~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 다른 앱이 11-18 22:00에 놓고 480분으로 늘렸고 B는 day로 22:00을 저장한다. */
    private TaskDialog longPlaced(int day) throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(60));
        new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(60).at("22:00"));
        Run a = new Run();
        TaskDialog longer = new TaskDialog(a.data, Apps.clock(NOW), a.tasks, a.task, d(18));
        longer.form.minutes.setValue(480);
        longer.save.doClick();
        Ui.setDate(w.form.date, d(day));
        w.form.start.setValue("22:00");
        w.save.doClick();
        return w;
    }

    /** 다른 앱이 놓은 자리와 같은 자리면 시작 시각의 오류를 세지 않는다. 다른 날이면 막는다. */
    @Test
    void tTwo61SamePlace() throws Exception {
        assertEquals("다음 날 04:00까지 끝나야 해요", longPlaced(19).form.errorText());
        assertEquals(List.of("과제 18 22:00 480 18~22", List.of()), List.of(saved(), closed));
        longPlaced(18);
        assertEquals(List.of("과제 18 22:00 480 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 막힌 창에서 기간을 끄고 change를 한 뒤 다시 켠다(S538, S539, S540). */
    private TaskDialog offOn(Consumer<TaskForm> change) throws Exception {
        TaskDialog w = periodOn();
        w.form.period.doClick(0);
        change.accept(w.form);
        w.form.period.doClick(0);
        assertEquals(List.of(true, false, false), List.of(w.form.period.isSelected(), w.form.start.isEnabled(), w.form.timed.isEnabled()));
        return w;
    }

    @Test
    void tTwo62Start() throws Exception {
        TaskDialog w = offOn(f -> f.start.setValue("21:00"));
        assertEquals(List.of("21:00", 255, "다음 날 04:00까지 끝나야 해요"), List.of(w.form.start.getValue(),
                TypedFieldTest.field(w.form.start).getDisabledTextColor().getAlpha(), w.form.errorText()));
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of("과제 18 21:00 360 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    @Test
    void tTwo62TimedOff() throws Exception {
        TaskDialog w = offOn(f -> f.timed.doClick(0));
        assertEquals(List.of(0, ""), List.of(TypedFieldTest.field(w.form.start).getDisabledTextColor().getAlpha(), w.form.errorText()));
        w.save.doClick();
        assertEquals(List.of("과제 18 null 480 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    @Test
    void tTwo62Date() throws Exception {
        TaskDialog w = offOn(f -> Ui.setDate(f.date, d(19)));
        assertEquals(List.of("22:00", "다음 날 04:00까지 끝나야 해요"), List.of(w.form.start.getValue(), w.form.errorText()));
        w.form.period.doClick(0);
        w.form.period.doClick(0);
        shorter("과제 19 22:00 360 19~22", w, d(19));
    }

    /** 기간을 끄면 날짜 칸은 이 창의 날짜다(S541). */
    @Test
    void tTwo63OffShowsOwnDay() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        w.form.period.doClick(0);
        assertEquals(d(18), Ui.dateOf(w.form.date));
        w.form.minutes.setValue(60);
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    /** A가 기간을 11-18부터 11-20까지로 켰고 B는 11-25 22:00을 저장해 막혔다(S542). */
    private TaskDialog dueBlocks() throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).period(d(18), d(20)).minutes(60));
        Ui.setDate(w.form.date, d(25));
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of(d(25), d(20), "22:00", false, "마감일이 시작일보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date),
                Ui.dateOf(w.form.due), w.form.start.getValue(), w.form.start.isEnabled(), w.form.errorText(), closed));
        assertEquals("과제 18 null 60 18~20", saved());
        return w;
    }

    /** 마감에 막혀도 시작 시각은 남는다(S542). */
    @Test
    void tTwo64DueBlocks() throws Exception {
        TaskDialog w = dueBlocks();
        Ui.setDate(w.form.due, d(27));
        assertEquals("", w.form.errorText());
        w.save.doClick();
        assertEquals(List.of("과제 25 22:00 60 25~27", List.of("닫음")), List.of(saved(), closed));
    }

    /** 새 기간 밖인 시각은 빠지고 저장된다(S561). */
    @Test
    void tTwo65OutsidePeriod() throws Exception {
        start(night("과제"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(16)).period(d(16), d(17)).minutes(60));
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("과제 16 null 60 16~17", List.of("닫음"), 1), List.of(saved(), closed, left));
    }

    /** 비운 시각은 다른 앱이 놓은 시각도 뺀다(S562). 빈 칸의 날은 시작일을 막지 않는다. */
    @Test
    void tTwo66PlacedTimedOff() throws Exception {
        for (int day : new int[] {18, 19}) {
            TaskDialog w = placed();
            w.form.period.doClick(0);
            w.form.timed.doClick(0);
            Ui.setDate(w.form.date, d(day));
            w.form.period.doClick(0);
            assertEquals(List.of(0, ""), List.of(TypedFieldTest.field(w.form.start).getDisabledTextColor().getAlpha(), w.form.errorText()));
            w.save.doClick();
            assertEquals(List.of("과제 " + day + " null 480 " + day + "~22", List.of("닫음")), List.of(saved(), closed));
            closed.clear();
        }
    }

    /** 기간을 켠 채 바꾼 시작일은 껐다 켜며 바꾼 때와 같다(S563). 되돌리면 놓을 날도 돌아온다. */
    @Test
    void tTwo67StartDay() throws Exception {
        TaskDialog w = periodOn();
        Ui.setDate(w.form.date, d(19));
        assertEquals(List.of("22:00", "다음 날 04:00까지 끝나야 해요"), List.of(w.form.start.getValue(), w.form.errorText()));
        Ui.setDate(w.form.date, d(18));
        assertEquals(d(18), w.form.draft().placed());
        Ui.setDate(w.form.date, d(19));
        shorter("과제 19 22:00 360 19~22", w, d(19));
    }

    /** 기간을 껐다 그대로 켜면 시작일은 다른 앱의 첫날로 돌아온다(S564). */
    @Test
    void tTwo68OffOnFirstDay() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        w.form.period.doClick(0);
        assertEquals(d(18), Ui.dateOf(w.form.date));
        w.form.period.doClick(0);
        shorter("과제 18 22:00 360 17~22", w, d(17));
    }

    /** 비운 시작 칸은 다시 막혀도 비어 있다(S539). */
    @Test
    void tTwo69StaysEmpty() throws Exception {
        TaskDialog w = offOn(f -> {
            f.timed.doClick(0);
            Ui.setDate(f.date, d(21));
        });
        new Run().save(task("과제", d(18)).period(d(18), d(20)).minutes(480));
        w.save.doClick();
        assertEquals(List.of(d(21), d(20), 0, "마감일이 시작일보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date),
                Ui.dateOf(w.form.due), TypedFieldTest.field(w.form.start).getDisabledTextColor().getAlpha(), w.form.errorText(), closed));
        new Run().save(task("과제", d(18)).period(d(18), d(20)).minutes(60).at("10:00"));
        Ui.setDate(w.form.due, d(22));
        assertEquals(List.of(0, ""), List.of(TypedFieldTest.field(w.form.start).getDisabledTextColor().getAlpha(), w.form.errorText()));
        w.save.doClick();
        assertEquals(List.of("과제 21 null 60 21~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 겹침을 취소해 시작일이 또 옮겨져도 기간을 끄면 날짜 칸은 놓을 날이다(S541). */
    @Test
    void tTwo70OffAfterCancel() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        Run a = new Run();
        a.tasks.add(task("스터디", d(18)).kind(Kind.FIXED).at("22:00").minutes(60).draft(), o -> true);
        a.save(task("과제", d(16)).period(d(16), d(22)).minutes(480));
        w.form.minutes.setValue(360);
        w.ask = o -> false;
        w.save.doClick();
        assertEquals(List.of(d(16), List.of()), List.of(Ui.dateOf(w.form.date), closed));
        w.form.period.doClick(0);
        assertEquals(d(18), Ui.dateOf(w.form.date));
        w.form.period.doClick(0);
        assertEquals(d(16), Ui.dateOf(w.form.date));
        w.form.period.doClick(0);
        w.ask = o -> true;
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 360", List.of("닫음")), List.of(saved(), closed));
    }

    /** 비웠던 시작 칸은 시각을 다시 정하면 전과 같은 색으로 보인다(S539). */
    @Test
    void tTwo71ColorBack() throws Exception {
        TaskDialog w = periodOn();
        JTextField start = TypedFieldTest.field(w.form.start);
        Color dim = start.getDisabledTextColor();
        w.form.period.doClick(0);
        w.form.timed.doClick(0);
        w.form.period.doClick(0);
        assertEquals(0, start.getDisabledTextColor().getAlpha());
        w.form.period.doClick(0);
        assertEquals(List.of(dim, false), List.of(start.getDisabledTextColor(), start.isEnabled()));
        w.form.timed.doClick(0);
        w.form.period.doClick(0);
        assertEquals(List.of(dim, "다음 날 04:00까지 끝나야 해요"), List.of(start.getDisabledTextColor(), w.form.errorText()));
        shorter("과제 18 22:00 360 18~22", w, d(18));
    }

    /** 놓을 날이 다른 앱의 첫날보다 전이면 시각이 빠진다(S572). */
    @Test
    void tTwo72FirstMovedPastDue() throws Exception {
        TaskDialog w = periodOn();
        new Run().save(task("과제", d(20)).period(d(20), d(22)).minutes(60));
        Ui.setDate(w.form.due, d(19));
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of(d(20), d(19), "09:00", "마감일이 시작일보다 전이에요", List.of()), List.of(Ui.dateOf(w.form.date),
                Ui.dateOf(w.form.due), w.form.start.getValue(), w.form.errorText(), closed));
        assertEquals(0, left);
        Ui.setDate(w.form.due, d(22));
        w.save.doClick();
        assertEquals(List.of("과제 20 null 360 20~22", List.of("닫음"), 1), List.of(saved(), closed, left));
    }

    /** 빠진 시각을 다시 정해 저장하면 알리지 않는다. */
    @Test
    void T_TWO_121_timeAgain() throws Exception {
        TaskDialog w = periodOn();
        new Run().save(task("과제", d(20)).period(d(20), d(22)).minutes(60));
        Ui.setDate(w.form.due, d(19));
        w.form.minutes.setValue(360);
        w.save.doClick();
        w.form.period.doClick(0);
        Ui.setDate(w.form.date, d(21));
        w.form.timed.doClick(0);
        w.form.start.setValue("10:00");
        w.save.doClick();
        assertEquals(List.of("과제 21 10:00 360", List.of("닫음"), 0), List.of(saved(), closed, left));
    }

    /** 이 창이 넣지 않은 시각이 빠지면 알리지 않는다. */
    @Test
    void T_TWO_133_otherTime() throws Exception {
        start(task("과제", d(18)).period(d(18), d(22)).minutes(60));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(23)).at("10:00").minutes(60));
        Ui.setDate(w.form.due, d(21));
        w.save.doClick();
        assertEquals(List.of(), closed);
        Ui.setDate(w.form.due, d(25));
        w.save.doClick();
        assertEquals(List.of("과제 23 null 60 23~25", List.of("닫음"), 0), List.of(saved(), closed, left));
    }

    /** 시각이 빠진 창의 저장이 또 막히면 아직 알리지 않고, 저장한 때 한 번 알린다. */
    @Test
    void T_TWO_132_blockedTwice() throws Exception {
        TaskDialog w = periodOn();
        new Run().save(task("과제", d(20)).period(d(20), d(22)).minutes(60));
        Ui.setDate(w.form.due, d(19));
        w.form.minutes.setValue(360);
        w.save.doClick();
        new Run().save(task("과제", d(24)).period(d(24), d(26)).minutes(60));
        Ui.setDate(w.form.due, d(21));
        w.save.doClick();
        assertEquals(List.of(List.of(), 0), List.of(closed, left));
        Ui.setDate(w.form.due, d(26));
        w.save.doClick();
        assertEquals(List.of("과제 24 null 360 24~26", List.of("닫음"), 1), List.of(saved(), closed, left));
    }

    /** 시작일을 놓을 날보다 전으로 바꾸면 놓을 날은 그대로다(S573). */
    @Test
    void tTwo73StartEarlier() throws Exception {
        TaskDialog w = periodOn();
        Ui.setDate(w.form.date, d(17));
        shorter("과제 18 22:00 360 17~22", w, d(17));
    }

    /** 놓을 날이 새 기간 밖이면 시작일로 옮긴다(S574). */
    @Test
    void tTwo74OutsideMoves() throws Exception {
        TaskDialog w = dueBlocks();
        Ui.setDate(w.form.date, d(19));
        assertEquals(List.of("", "22:00"), List.of(w.form.errorText(), w.form.start.getValue()));
        w.save.doClick();
        assertEquals(List.of("과제 19 22:00 60 19~20", List.of("닫음")), List.of(saved(), closed));
    }

    /** 비운 뒤 다른 앱이 놓은 시각도 뺀다(S575). */
    @Test
    void tTwo75PlacedAfterEmpty() throws Exception {
        TaskDialog w = offOn(f -> f.timed.doClick(0));
        new Run().save(task("과제", d(18)).period(d(18), d(22)).minutes(480).at("10:00"));
        assertEquals("과제 18 10:00 480 18~22", saved());
        w.save.doClick();
        assertEquals(List.of("과제 18 null 480 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 기간을 켠 채 바꾼 시작일은 기간을 꺼도 남는다(S576). 그대로 켜면 놓을 날은 그대로다(S584). */
    @Test
    void tTwo76OffKeepsChanged() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        Ui.setDate(w.form.date, d(16));
        for (int i = 0; i < 2; i++) {
            w.form.period.doClick(0);
            assertEquals(d(16), Ui.dateOf(w.form.date));
            w.form.period.doClick(0);
        }
        shorter("과제 18 22:00 360 16~22", w, d(16));
    }

    /** 마감을 놓을 날보다 전으로 바꾸면 막는다(S582). */
    @Test
    void tTwo77DueBeforePlace() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        Ui.setDate(w.form.due, d(17));
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of("마감일이 시각을 정해 둔 11/18(수)보다 전이에요", List.of(), "과제 17 null 480 17~22"),
                List.of(w.form.errorText(), closed, saved()));
        Ui.setDate(w.form.due, d(18));
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 360 17~18", List.of("닫음")), List.of(saved(), closed));
    }

    /** 기간을 끈 사이 고친 날짜는 전날이어도 놓을 날이다(S583). */
    @Test
    void tTwo78OffDateEarlier() throws Exception {
        TaskDialog w = offOn(f -> Ui.setDate(f.date, d(17)));
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of("과제 17 22:00 360 17~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 마감을 놓을 날보다 전으로 바꿨으면 시작일을 함께 바꿔도 막는다. 마감 17 뒤 시작일 16(S591), 거꾸로(S592), 시작일을 되돌림(S593). */
    @Test
    void tTwo79DueAndStart() throws Exception {
        for (int[] dates : new int[][] {{-17, 16}, {16, -17}, {-17, 16, 17}}) {
            TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
            change(w, dates);
            w.form.minutes.setValue(360);
            w.save.doClick();
            assertEquals(List.of("마감일이 시각을 정해 둔 11/18(수)보다 전이에요", List.of(), "과제 17 null 480 17~22"),
                    List.of(w.form.errorText(), closed, saved()));
        }
    }

    /** 마감을 되돌려 칸이 시작일만 바꾼 때(S573)와 같으면 결과도 같다(S593). */
    @Test
    void tTwo80DueBack() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        Ui.setDate(w.form.due, d(17));
        Ui.setDate(w.form.date, d(16));
        Ui.setDate(w.form.due, d(22));
        shorter("과제 18 22:00 360 16~22", w, d(16));
    }

    /** 시작일 25, 마감 20인 창은 시작일 칸의 날에 놓인다. 칸의 값이 같으면 거친 차례와 상관없다(S596). */
    @Test
    void tTwo81AnyOrder() throws Exception {
        anyOrder("과제 21 22:00 60 21~22", new int[][] {{-22, 21}, {21, -22}, {-26, 21, -22}, {19, -27, 21, -22}});
    }

    /** 처음 고른 25일이 기간 안이어도 시작일 칸의 날이다(S600). */
    @Test
    void tTwo82StartDay() throws Exception {
        anyOrder("과제 18 22:00 60 18~27", new int[][] {{18, -27}, {-27, 18}, {19, -27, 18}, {-27, 19, 18}, {18, -19, -27}});
    }

    /** 마감만 늘려도 시작일 칸의 날에 남는다(S601). */
    @Test
    void tTwo83LongerDue() throws Exception {
        anyOrder("과제 19 22:00 60 19~27", new int[][] {{19, -27}, {-27, 19}, {18, -27, 19}, {-26, 19, -27}});
    }

    private void anyOrder(String then, int[][] orders) throws Exception {
        for (int[] dates : orders) {
            TaskDialog w = dueBlocks();
            change(w, dates);
            w.save.doClick();
            assertEquals(List.of("", then, List.of("닫음")), List.of(w.form.errorText(), saved(), closed));
            closed.clear();
        }
    }

    /** 0보다 작으면 마감을, 아니면 시작일을 그날로 바꾼다. */
    private static void change(TaskDialog w, int... dates) {
        for (int day : dates) {
            Ui.setDate(day < 0 ? w.form.due : w.form.date, d(Math.abs(day)));
        }
    }

    /** 끈 사이 바꾼 날은 마감을 그날보다 전으로 바꿨으면 막는다(S598). */
    @Test
    void tTwo84OffDateAndDue() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        change(w, -17);
        w.form.period.doClick(0);
        change(w, 19);
        w.form.period.doClick(0);
        change(w, 16);
        blockedBy(w, "마감일이 시각을 정해 둔 11/19(목)보다 전이에요", "과제 17 null 480 17~22");
    }

    /** 켠 뒤에 마감을 바꿔도 같다(S599). */
    @Test
    void tTwo85OffDateThenDue() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        w.form.period.doClick(0);
        change(w, 20);
        w.form.period.doClick(0);
        change(w, -19, 17);
        blockedBy(w, "마감일이 시각을 정해 둔 11/20(금)보다 전이에요", "과제 17 null 480 17~22");
    }

    /** 막힌 창에서 다른 앱이 기간을 다시 줄인 때. 시작일 칸(17)이 놓을 날(18)과 다르면 시작일을 따르지 않는다(S605). */
    @Test
    void tTwo86BlockedAgain() throws Exception {
        TaskDialog w = periodOn();
        change(w, 17);
        new Run().save(task("과제", d(16)).period(d(16), d(16)).minutes(480));
        blockedBy(w, "마감일이 시작일보다 전이에요", "과제 16 null 480 16~16");
        assertEquals(List.of(d(17), d(16)), List.of(Ui.dateOf(w.form.date), Ui.dateOf(w.form.due)));
        change(w, 16);
        blockedBy(w, "마감일이 시각을 정해 둔 11/18(수)보다 전이에요", "과제 16 null 480 16~16");
    }

    /** 끈 사이 바꾼 날이 마감보다 후면 다시 켠 뒤에는 시작일 칸의 날에 놓인다(S604). */
    @Test
    void tTwo87OffDateAfterDue() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        w.form.period.doClick(0);
        change(w, 25);
        w.form.period.doClick(0);
        assertEquals(List.of(d(25), d(22)), List.of(Ui.dateOf(w.form.date), Ui.dateOf(w.form.due)));
        change(w, -27, 18);
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 360 18~27", List.of("닫음")), List.of(saved(), closed));
    }

    /** 끈 사이 날을 바꾸고 켠 뒤 시작일을 처음 보인 첫날로 바꿔도 기간을 끄면 그날이 남는다(S576). */
    @Test
    void tTwo88OffKeepsFirstDay() throws Exception {
        TaskDialog w = periodOn(18, task("과제", d(17)).period(d(17), d(22)));
        w.form.period.doClick(0);
        change(w, 20);
        w.form.period.doClick(0);
        change(w, 17);
        w.form.period.doClick(0);
        assertEquals(d(17), Ui.dateOf(w.form.date));
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of("과제 17 22:00 360", List.of("닫음")), List.of(saved(), closed));
    }

    /** 시작일 25, 마감 20인 창에서 끈 사이 고른 날도 시작일 칸을 따른다(S608). */
    @Test
    void tTwo89OffDateFromLate() throws Exception {
        TaskDialog w = dueBlocks();
        pick(w, 26);
        change(w, -27, 18);
        w.save.doClick();
        assertEquals(List.of("과제 18 22:00 60 18~27", List.of("닫음")), List.of(saved(), closed));
    }

    /** 기간을 끄고 날짜를 고르고 다시 켠다. */
    private static void pick(TaskDialog w, int day) {
        w.form.period.doClick(0);
        change(w, day);
        w.form.period.doClick(0);
    }

    private void blockedBy(TaskDialog w, String problem, String kept) {
        w.form.minutes.setValue(360);
        w.save.doClick();
        assertEquals(List.of(problem, List.of(), kept), List.of(w.form.errorText(), closed, saved()));
    }

    @Test
    void tTwo53Cancel() throws Exception {
        periodOn().cancel.doClick();
        assertEquals(List.of("과제 18 null 480 18~22", List.of("닫음")), List.of(saved(), closed));
    }

    /** 합친 시작 시각은 날짜를 바꿔도 그대로다. */
    @Test
    void tTwo18StartStays() throws Exception {
        start(task("과제", d(18)));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(18)).at("23:00"));
        w.form.minutes.setValue(600);
        w.save.doClick();
        assertEquals(List.of(true, "23:00", "다음 날 04:00까지 끝나야 해요"), List.of(w.form.timed.isSelected(), w.form.start.getValue(),
                w.form.error("시작 시각")));
        Ui.setDate(w.form.date, d(19));
        assertEquals("23:00", w.form.start.getValue());
    }

    /** 다른 앱이 날짜도 바꿨으면 막힌 시각 고치기 창에 그 날이 보인다(S490). */
    @Test
    void tTwo57TimeEditorDay() throws Exception {
        start(night("과제"));
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.close = () -> closed.add("닫음");
        new Run().save(task("과제", d(19)).at("20:00").minutes(480));
        w.start.setValue("22:00");
        assertEquals(false, w.askedDay.isVisible());
        w.save.doClick();
        assertEquals(List.of(true, "11/19(목)", "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.askedDay.isVisible(),
                w.askedDay.getText(), w.error.getText(), closed));
        assertEquals("과제 19 20:00 480", saved());
    }

    @Test
    void tTwo18TimeEditor() throws Exception {
        start(night("과제"));
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.close = () -> closed.add("닫음");
        w.askOverlap = o -> fail();
        new Run().save(night("보고서").minutes(480));
        w.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("22:00", 480, "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.start.getValue(),
                w.minutes.getValue(), w.error.getText(), closed));
        assertEquals("보고서 18 20:00 480", saved());
        w.minutes.setValue(60);
        assertEquals(" ", w.error.getText());
        w.save.doClick();
        assertEquals(List.of("보고서 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    /** 다른 앱이 처음부터 시작했어도 막힌 창의 다음 저장은 파일의 값과 견준다(06 4번). */
    @Test
    void eTour46NextSaveOfDialog() throws Exception {
        startOver();
        TaskDialog w = dialog();
        overAfter(night("보고서").minutes(480));
        w.form.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("보고서", "22:00", 480, "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.form.title.getText(),
                w.form.start.getValue(), w.form.minutes.getValue(), w.form.error("시작 시각"), closed));
        w.form.minutes.setValue(60);
        w.save.doClick();
        assertEquals(List.of("보고서 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    @Test
    void eTour46NextSaveOfEditor() throws Exception {
        startOver();
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        w.close = () -> closed.add("닫음");
        w.askOverlap = o -> fail();
        overAfter(night("보고서").minutes(480));
        w.start.setValue("22:00");
        w.save.doClick();
        assertEquals(List.of("22:00", 480, "다음 날 04:00까지 끝나야 해요", List.of()), List.of(w.start.getValue(),
                w.minutes.getValue(), w.error.getText(), closed));
        w.minutes.setValue(60);
        w.save.doClick();
        assertEquals(List.of("보고서 18 22:00 60", List.of("닫음")), List.of(saved(), closed));
    }

    private void startOver() throws Exception {
        AppData first = Apps.data(NOW, night("과제").task());
        first.setTourDay(d(16));
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        b = new Run();
        b.app.setEnded(latest -> { });
    }

    /** 다른 앱이 wrote로 저장하고 처음부터 시작한다. */
    private void overAfter(Tasks.Spec wrote) {
        Run a = new Run();
        a.save(wrote);
        new TourController(a.data, a.app).startOver();
    }

    /** 다른 앱이 처음부터 시작했어도 수정 창의 삭제는 지우고 닫는다(S571). 저장에 실패하면 남는다(E-TDLG-8). */
    @Test
    void eTour47DeleteCloses() throws Exception {
        startOver();
        TaskDialog w = dialog();
        w.confirm = pane -> {
            overAfter(night("보고서"));
            failing = true;
            return 0;
        };
        w.delete.doClick();
        assertEquals(List.of("보고서 18 20:00 60", List.of()), List.of(saved(), closed));
        w.confirm = pane -> 0;
        failing = false;
        w.delete.doClick();
        assertEquals(List.of(List.of(), List.of("닫음")), List.of(new SqliteDataStore(folder, Apps.clock(NOW)).load().data().getBook().getTasks(), closed));
    }

    /** other 뒤에 B가 시각 없는 11-18의 일에 시각 고치기 창으로 16:00을 저장한다. 저장된 값과 알린 수. */
    private String timed(Runnable other) throws Exception {
        start(task("과제", d(18)));
        TimeEditor w = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        other.run();
        w.start.setValue("16:00");
        w.save.doClick();
        return saved() + " 알림 " + left;
    }

    /** 이 창이 넣은 시각이 다른 앱의 새 기간 밖이면 저장한 뒤 알린다(S298, S561, S572). */
    @Test
    void T_TWO_120_timeLeft() throws Exception {
        assertEquals("과제 20 null 30 20~22 알림 1", timed(() -> new Run().save(task("과제", d(20)).period(d(20), d(22)))));
        assertEquals("과제 21 10:00 30 20~22 알림 1", timed(() -> new Run().save(task("과제", d(21)).period(d(20), d(22)).at("10:00"))));
        assertEquals("과제 18 16:00 30 16~22 알림 0", timed(() -> new Run().save(task("과제", d(16)).period(d(16), d(22)))));
        assertEquals("과제 20 null 30 20~22 알림 0", timed(() -> {
            Run a = new Run();
            a.save(task("과제", d(20)).period(d(20), d(22)));
            new RewardController(a.data, a.app).complete(a.task);
        }));
        start(task("과제", d(18)).at("14:00"));
        TaskDialog w = dialog();
        new Run().save(task("과제", d(20)).period(d(20), d(22)));
        w.form.title.setText("보고서");
        w.save.doClick();
        assertEquals("보고서 20 null 30 20~22 알림 0", saved() + " 알림 " + left);
        start(task("과제", d(18)));
        TimeEditor e = TimeEditor.of(b.task, d(18), LocalDateTime.parse(NOW), b.tasks);
        new Run().save(task("과제", d(20)).period(d(20), d(22)));
        failing = true;
        e.save.doClick();
        assertEquals("과제 20 null 30 20~22 알림 0", saved() + " 알림 " + left);
    }
}
