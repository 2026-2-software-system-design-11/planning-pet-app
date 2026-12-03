package planningpet.schedule.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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
        w = AutoPlaceDialog.of(b.data, d(16), b.data.now(), b.tasks, calls::add);
        w.close = () -> calls.add("닫음");
        w.nanos = () -> time[0];
        assertEquals(List.of(FIRST, false, true), shown());
    }

    private static Tasks.Spec statistics() {
        return task("통계 과제", d(18)).id("통계").seq(2).minutes(60);
    }

    /** 표의 줄(할 일, 시각), 표 위의 글이 보이는지, 적용을 누를 수 있는지. */
    private List<Object> shown() {
        return List.of(IntStream.range(0, w.table.getRowCount()).mapToObj(r -> w.table.getValueAt(r, 0) + " " + w.table.getValueAt(r, 2)).toList(),
                w.changed.isVisible(), w.apply.isEnabled());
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
}
