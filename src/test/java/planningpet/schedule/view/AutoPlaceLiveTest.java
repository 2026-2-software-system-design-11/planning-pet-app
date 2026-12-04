package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.store.SqliteDataStore;
import planningpet.common.view.ThemeOn;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Placement.Gone;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.schedule.model.Tasks;

/** 다른 앱의 저장을 따라가는 자동 배치 결과 창(D-157, #885). 한 파일을 읽은 앱 A와 B이고 B의 창이다. 창은 띄우지 않는다. */
@ExtendWith(ThemeOn.class)
class AutoPlaceLiveTest {
    private static final List<String> FIRST = List.of("자소서 초안 14:00 ~ 16:00", "통계 과제 16:00 ~ 17:00", "영어 단어 17:00 ~ 17:30");
    @TempDir Path folder;
    private final Apps.Moving now = new Apps.Moving("2026-11-18T13:57");
    private final List<Object> calls = new ArrayList<>();
    private final long[] time = {0};
    private Run a;
    private Run b;
    private AutoPlaceDialog w;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, now);
        final AppData data = store.load().data();
        final AppController app = new AppController(data, store, calls::add);
        final TaskController tasks = new TaskController(data, app);

        void edit(Consumer<TaskBook> edit) {
            assertTrue(app.change("바꾸기", () -> edit.accept(data.getBook())));
        }

        void delete(String id) {
            edit(book -> book.delete(book.find(id), DeleteScope.ONLY_THIS));
        }
    }

    /** 13:57에 자소서 초안 120분, 통계 과제 60분, 영어 단어 30분의 창을 연다. */
    private void open() throws IOException {
        now.now = LocalDateTime.parse("2026-11-18T13:57");
        calls.clear();
        AppData first = Apps.data(now, task("자소서 초안", d(18)).id("자소서").minutes(120).task(), statistics().task(),
                task("영어 단어", d(18)).id("영어").seq(3).minutes(30).task());
        new SqliteDataStore(folder, now).save(first);
        a = new Run();
        b = new Run();
        w = AutoPlaceDialog.of(b.data, d(16), b.data.now(), false, b.tasks, calls::add);
        w.close = () -> calls.add("닫음");
        w.nanos = () -> time[0];
        assertEquals(List.of(FIRST, false, true), shown());
    }

    private static Tasks.Spec statistics() {
        return task("통계 과제", d(18)).id("통계").seq(2).minutes(60);
    }

    private static Tasks.Spec meeting(String at, int minutes) {
        return task("팀 회의", d(18)).kind(Kind.FIXED).at(at).minutes(minutes);
    }

    /** 창의 0.5초가 한 번 지남. */
    private void tick() {
        Arrays.stream(w.watch.getActionListeners()).forEach(l -> l.actionPerformed(null));
    }

    private void after(int millis) {
        time[0] += millis * 1_000_000L;
        w.listen();
    }

    /** 표의 줄(할 일, 시각), 표 위의 글이 보이는지, 적용을 누를 수 있는지. */
    private List<Object> shown() {
        return List.of(IntStream.range(0, w.table.getRowCount()).mapToObj(r -> w.table.getValueAt(r, 0) + " " + w.table.getValueAt(r, 2)).toList(),
                w.changed.isVisible(), w.apply.isEnabled());
    }

    /** 표의 할 일과 겹치는 시각이 바뀌면 1초 안에 다시 계산하고 글이 보인다. 적용은 새 표가 보인 1초 뒤부터 누를 수 있다(S263, D-143). */
    @Test
    void T_LIVE_40_again() throws IOException {
        open();
        a.delete("통계");
        a.edit(book -> book.add(meeting("17:00", 60).draft()));
        tick();
        List<String> rows = List.of("자소서 초안 14:00 ~ 16:00", "영어 단어 16:00 ~ 16:30");
        assertEquals(List.of(rows, true, false), shown());
        assertEquals("다른 창에서 바뀌어 다시 계산했어요", w.changed.getText());
        after(900);
        a.edit(book -> book.add(meeting("16:10", 20).draft()));
        tick();
        rows = List.of("자소서 초안 14:00 ~ 16:00", "영어 단어 16:30 ~ 17:00");
        after(900);
        assertEquals(List.of(rows, true, false), shown());
        after(200);
        assertEquals(List.of(rows, true, true), shown());
        w.apply.doClick();
        assertEquals("닫음", calls.get(1));
        Task english = new Run().data.getBook().find("영어");
        assertEquals("16:30", english.getStartTime().toString());
    }

    /** 제목만 바뀜, 새 할 일, 겹치지 않는 일정, 시각만 지남은 그대로다(S335, S336, S318). 시각이 지나 적용에서 다시 계산하면 글이 없다. */
    @Test
    void T_LIVE_41_same() throws IOException {
        open();
        w.table.setRowSelectionInterval(1, 1);
        tick();
        a.edit(book -> book.update(book.find("통계"), task("통계 2장 과제", d(18)).minutes(60).draft(), EditScope.ONLY_THIS));
        a.edit(book -> book.add(task("빨래", d(18)).draft()));
        a.edit(book -> book.add(meeting("17:30", 60).draft()));
        tick();
        assertEquals(List.of(FIRST, false, true), shown());
        now.now = LocalDateTime.parse("2026-11-18T18:31");
        tick();
        assertEquals(List.of(FIRST, false, true), shown());
        assertEquals(1, w.table.getSelectedRow());
        w.apply.doClick();
        assertEquals(List.of("자소서 초안 18:35 ~ 20:35", false, 4), List.of(((List<?>) shown().get(0)).get(0), w.changed.isVisible(), w.table.getRowCount()));
    }

    /** 표의 할 일이 끝남, 시각이 정해짐, 다른 날로 감, 짧아짐, 자리가 겹침마다 다시 계산한다(S263). */
    @Test
    void T_LIVE_42_each() throws IOException {
        String essay = FIRST.get(0);
        each(book -> book.find("통계").finish(d(18), 0, 0, null), essay, "영어 단어 16:00 ~ 16:30");
        each(book -> book.placeAt(book.find("통계"), d(18), 20 * 60, EditScope.ONLY_THIS), essay, "영어 단어 16:00 ~ 16:30");
        each(book -> book.update(book.find("통계"), task("통계 과제", d(19)).minutes(60).draft(), EditScope.ONLY_THIS), essay,
                "영어 단어 16:00 ~ 16:30", "통계 과제 09:00 ~ 10:00");
        each(book -> book.update(book.find("통계"), statistics().minutes(30).draft(), EditScope.ONLY_THIS), essay, "통계 과제 16:00 ~ 16:30",
                "영어 단어 16:30 ~ 17:00");
        each(book -> book.add(meeting("16:30", 30).draft()), essay, "통계 과제 17:00 ~ 18:00", "영어 단어 16:00 ~ 16:30");
    }

    /** 시각이 지난 뒤 다른 앱이 바꾸면 지금 시각으로 다시 계산한다. */
    @Test
    void T_LIVE_48_atNow() throws IOException {
        open();
        now.now = LocalDateTime.parse("2026-11-18T14:21");
        a.delete("통계");
        tick();
        assertEquals(List.of(List.of("자소서 초안 14:25 ~ 16:25", "영어 단어 16:25 ~ 16:55"), true, false), shown());
    }

    private void each(Consumer<TaskBook> edit, String... rows) throws IOException {
        open();
        a.edit(edit);
        tick();
        assertEquals(List.of(List.of(rows), true, false), shown());
    }

    /** 놓을 일이 하나도 없게 되면 창은 그대로이고 적용을 누르면 닫히며 까닭이 남는다(D-150). */
    @Test
    void T_LIVE_43_none() throws IOException {
        open();
        List.of("자소서", "통계", "영어").forEach(a::delete);
        tick();
        assertEquals(List.of(FIRST, false, true), shown());
        w.apply.doClick();
        assertEquals(List.of(List.of("닫음"), Set.of(Gone.DELETED)), List.of(calls, w.gone()));
    }

    /** 놓지 못한 일만 남으면 빈 표이고 적용은 1초가 지나도 흐리다. */
    @Test
    void T_LIVE_44_onlyUnplaced() throws IOException {
        open();
        a.edit(book -> book.add(meeting("14:00", 600).draft()));
        tick();
        after(1500);
        assertEquals(List.of(List.of(), true, false), shown());
        assertEquals(5, w.missed.getComponentCount()); // 제목, 일 셋, 안내
    }

    /** 1초 안에 적용을 누르면 저장하지 않고 다시 계산한 표와 글을 보인다(S289). */
    @Test
    void T_LIVE_45_pressedFirst() throws IOException {
        open();
        a.delete("통계");
        w.apply.doClick();
        assertEquals(List.of(List.of(FIRST.get(0), "영어 단어 16:00 ~ 16:30"), true, false), shown());
        assertEquals(List.of(false, List.of()), List.of(new Run().data.getBook().find("영어").timed(), calls));
    }

    /** 창이 떠 있는 동안만 읽는다. 예외가 나도 멈춘다. */
    @Test
    void T_LIVE_46_whileOpen() throws IOException {
        open();
        List<Boolean> seen = new ArrayList<>(List.of(w.watching()));
        w.during(() -> seen.add(w.watching()));
        seen.add(w.watching());
        assertEquals(List.of(false, true, false), seen);
        assertTrue(w.watch.getDelay() * 2 <= 1000 && w.watch.getInitialDelay() * 2 <= 1000);
        assertFalse(w.changed.isVisible());
    }
}
