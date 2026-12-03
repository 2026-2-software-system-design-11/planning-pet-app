package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;

/** 덮은 칸의 되돌리기(06 4번, D-148). 한 파일을 읽은 두 실행 A와 B다. B가 A의 값을 덮고 되돌린다. 화면은 없다. */
class CoveredUndoTest {
    private static final String NOW = "2026-11-16T10:00";
    private static final String KEPT = " 되돌리지 않았어요";
    private static final String PERIOD = "기간이 바뀌어" + KEPT;
    private static final String LATE = "끝이 다음 날 04:00을 넘어" + KEPT;
    private static final String OTHER = "다른 일 기타 18 09:00 30";
    @TempDir
    Path folder;
    private final List<String> errors = new ArrayList<>();
    private final List<String> asked = new ArrayList<>();
    private boolean answer = true;
    private Run a;
    private Run b;
    private Covered c;

    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData data = store.load().data();
        final TaskController tasks = tasks(store);

        TaskController tasks(DataStore to) {
            return new TaskController(data, new AppController(data, to, errors::add));
        }

        Task task(String id) {
            return data.getBook().find(id);
        }

        /** "가"를 연 창에서 opened를 wrote로 바꿔 저장한다. */
        boolean save(Tasks.Spec opened, Tasks.Spec wrote, boolean timeOnly, EditScope scope) {
            return tasks.update(task("가"), draft(opened, timeOnly), draft(wrote, timeOnly), o -> true, () -> scope).done();
        }

        boolean save(Tasks.Spec opened, Tasks.Spec wrote) {
            return save(opened, wrote, false, EditScope.ONLY_THIS);
        }

        void done() {
            new RewardController(data, new AppController(data, store, errors::add)).complete(task("가"));
        }

        void add(Tasks.Spec spec) {
            assertTrue(tasks.add(spec.draft(), o -> true).done());
        }
    }

    private static TaskDraft draft(Tasks.Spec spec, boolean timeOnly) {
        TaskDraft v = TaskDraft.of(spec.task(), d(16));
        return !timeOnly ? v : new TaskDraft(v.kind(), v.title(), v.category(), v.date(), null, v.startTime(), v.durationMinutes(),
                v.memo(), null, null, v.nextDay(), null, null, true, true);
    }

    /** 창을 함께 연 할 일. 11-18, 30분. */
    private static Tasks.Spec plan() {
        return task("가", d(18));
    }

    private static Tasks.Spec at(String hhmm) {
        return plan().at(hhmm);
    }

    private static Tasks.Spec period(int first, int due) {
        return task("가", d(first)).period(d(first), d(due));
    }

    private static Tasks.Spec named(String title, int first, int due) {
        return task(title, d(first)).period(d(first), d(due));
    }

    private void start(Tasks.Spec... specs) throws IOException {
        AppData first = Apps.data(NOW, Arrays.stream(specs).map(Tasks.Spec::task).toArray(Task[]::new));
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
        c = null;
        b.tasks.setOnCovered(v -> c = v);
        asked.clear();
    }

    /** 칸 하나짜리 일과 다른 일에서 A가 one을, B가 two를 저장해 B가 덮는다. */
    private void cover(Tasks.Spec opened, Tasks.Spec one, Tasks.Spec two) throws IOException {
        start(opened, task("다른 일", d(18)).seq(2).at("09:00"));
        assertTrue(a.save(opened, one) && b.save(opened, two));
        assertTrue(b.tasks.canUndoCovered(c));
    }

    private String undo() {
        return b.tasks.undoCovered(c, o -> {
            asked.add(o.question());
            return answer;
        }).text();
    }

    /** 새로 읽은 일의 제목, 유형, 날짜, 시작, 걸리는 시간, 메모, 기간, 끝냄. */
    private List<String> plans() {
        return new Run().data.getBook().getTasks().stream().map(t -> (t.getTitle() + " " + t.getCategory().label() + " "
                + t.getDate().getDayOfMonth() + " " + t.getStartTime() + (t.isNextDay() ? "(다음 날) " : " ") + t.getDurationMinutes()
                + " " + t.getMemo() + (t.period() ? t.getStartDay().getDayOfMonth() + "~" + t.getDueDate().getDayOfMonth() : "")
                + (t.isDone() ? "끝" : "")).strip()).toList();
    }

    /** 되돌린 글이 text이고 저장된 "가"가 saved이며 다른 일은 그대로다. */
    private void undone(String text, String saved) {
        assertEquals(text, undo());
        assertEquals(List.of(saved, OTHER), plans());
    }

    /** 칸 하나는 그 칸만 다른 앱의 값이고 덮지 않은 칸은 저장한 값 그대로다(S250, S420, S421, S433, S544, S545, S423, S424). */
    @Test
    void T_TWO_108_one() throws IOException {
        cover(at("14:00"), at("15:00"), task("나", d(18)).at("16:00").memo("초안"));
        undone(null, "나 기타 18 15:00 30 초안");
        assertFalse(b.tasks.canUndoCovered(c));
        cover(plan(), task("2장", d(18)), task("3장", d(18)).minutes(60));
        undone(null, "2장 기타 18 null 60");
        cover(plan(), plan().category(Category.PROJECT), plan().category(Category.STUDY));
        undone(null, "가 프로젝트 18 null 30");
        cover(plan(), plan().minutes(90), plan().minutes(120));
        undone(null, "가 기타 18 null 90");
        cover(at("14:00"), task("가", d(19)).at("14:00"), task("가", d(20)).at("14:00"));
        undone(null, "가 기타 19 14:00 30");
        cover(period(16, 22), period(16, 24), period(16, 26));
        undone(null, "가 기타 16 null 30 16~24");
        cover(period(16, 22), period(17, 22), period(18, 22));
        undone(null, "가 기타 17 null 30 17~22");
        cover(at("14:00"), plan(), at("16:00"));
        undone(null, "가 기타 18 null 30");
        cover(at("14:00"), at("00:30").nextDay(), plan());
        undone(null, "가 기타 18 00:30(다음 날) 30");
    }

    /** 여러 칸이면 모두 다른 앱의 값이다(S277). */
    @Test
    void T_TWO_109_many() throws IOException {
        cover(at("14:00"), task("2장", d(18)).at("15:00").minutes(90), task("3장", d(18)).at("16:00").minutes(120).memo("초안"));
        undone(null, "2장 기타 18 15:00 90 초안");
    }

    /** 시각 고치기 창, 이후 반복 모두, 놓인 기간 할 일(S426, S428, S553). 시각 고치기 창이 옮긴 날은 시각과 함께 돌아온다. */
    @Test
    void T_TWO_110_windows() throws IOException {
        start(at("14:00"));
        assertTrue(a.save(at("14:00"), task("가", d(20)).at("15:00"))
                && b.save(at("14:00"), task("가", d(19)).at("04:00"), true, EditScope.ONLY_THIS));
        assertEquals(List.of("가 기타 19 04:00 30"), plans());
        assertNull(undo());
        assertEquals(List.of("가 기타 20 15:00 30"), plans());
        Tasks.Spec first = at("19:00").series("S", Repeat.DAILY);
        start(first, task("나", d(19)).seq(2).at("19:00").series("S", Repeat.DAILY));
        assertTrue(a.save(first, at("20:00")) && b.save(first, at("21:00"), false, EditScope.THIS_AND_AFTER));
        assertNull(undo());
        assertEquals(List.of("가 기타 18 20:00 30", "가 기타 19 21:00 30"), plans());
        start(period(16, 22));
        a.tasks.placeAt(a.task("가"), d(18), 600, o -> true, () -> null);
        assertTrue(b.save(period(16, 22), task("가", d(19)).at("22:00"), true, EditScope.ONLY_THIS));
        assertEquals(List.of("가 기타 19 22:00 30 16~22"), plans());
        assertNull(undo());
        assertEquals(List.of("가 기타 18 10:00 30 16~22"), plans());
        start(at("14:00")); // 옮기지 않은 날은 시각과 함께 다니지 않는다.
        assertTrue(a.save(at("14:00"), at("15:00")) && b.save(at("14:00"), at("16:00"), true, EditScope.ONLY_THIS));
        assertTrue(a.save(at("16:00"), task("가", d(20)).at("16:00")));
        assertNull(undo());
        assertEquals(List.of("가 기타 20 15:00 30"), plans());
    }

    /** 다른 앱이 기간 할 일의 놓인 날만 또 옮겨도 시작 시각을 또 바꾼 것이다. 이 앱이 비운 시각은 그 뒤 첫날이 바뀌어도 돌아온다(S562, S575). */
    @Test
    void T_TWO_110_placedDay() throws IOException {
        start(period(16, 22));
        a.tasks.placeAt(a.task("가"), d(18), 600, o -> true, () -> null);
        assertTrue(b.save(period(16, 22), task("가", d(19)).at("22:00"), true, EditScope.ONLY_THIS));
        assertTrue(a.save(task("가", d(19)).at("22:00"), task("가", d(20)).at("22:00"), true, EditScope.ONLY_THIS));
        assertEquals("그 사이 다른 창에서 바꿔서" + KEPT, undo());
        assertEquals(List.of("가 기타 20 22:00 30 16~22"), plans());
        Tasks.Spec ten = task("가", d(18)).period(d(16), d(22)).at("10:00"); // 다른 앱이 시각을 뺐으면 놓인 날도 없다.
        start(ten);
        a.tasks.clearTime(a.task("가"), EditScope.ONLY_THIS);
        TaskDraft late = draft(task("가", d(19)).period(d(16), d(22)).at("22:00"), false); // 막혔던 창의 값
        assertTrue(b.tasks.update(b.task("가"), draft(period(16, 22), false).seen(600), late, o -> true, () -> EditScope.ONLY_THIS).done());
        assertEquals(List.of("가 기타 19 22:00 30 16~22"), plans());
        assertTrue(a.save(period(16, 22), period(18, 22))); // 뺀 시각은 첫날이 바뀌어도 뺀다.
        assertNull(undo());
        assertEquals(List.of("가 기타 18 null 30 18~22"), plans());
        for (int first : new int[] {17, 20}) {
            start(ten);
            a.tasks.placeAt(a.task("가"), d(19), 660, o -> true, () -> null);
            assertTrue(b.save(ten, period(16, 22)));
            assertTrue(a.save(period(16, 22), period(first, 22)));
            assertEquals(first == 17 ? null : PERIOD, undo());
            assertEquals(List.of(first == 17 ? "가 기타 19 11:00 30 17~22" : "가 기타 20 null 30 20~22"), plans());
        }
    }

    /** 다른 앱이 또 바꾸거나 끝내거나 지우면 그대로이고 까닭을 알린다(S416, S418, S419). 다른 앱의 변경으로는 단추가 없어지지 않는다. */
    @Test
    void T_TWO_111_otherAgain() throws IOException {
        String again = "그 사이 다른 창에서 ";
        cover(at("14:00"), at("15:00"), at("16:00"));
        assertTrue(a.save(at("16:00"), at("17:00").memo("A")));
        undone(again + "17:00으로 바꿔서" + KEPT, "가 기타 18 17:00 30 A");
        assertTrue(b.tasks.canUndoCovered(c));
        cover(at("14:00"), at("15:00"), at("16:00"));
        a.done();
        undone(again + "끝내서" + KEPT, "가 기타 18 16:00 30 끝");
        cover(at("14:00"), at("15:00"), at("16:00"));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        b.tasks.delete(b.task("다른 일"), DeleteScope.ONLY_THIS); // 이 앱이 지운 것이 아니다.
        b.add(task("다른 일", d(18)).at("09:00"));
        assertEquals(again + "지워서" + KEPT, undo());
        assertEquals(List.of(OTHER), plans());
        cover(plan(), plan().minutes(90), plan().minutes(120));
        assertTrue(a.save(plan().minutes(120), plan().minutes(150)));
        undone(again + "150분으로 바꿔서" + KEPT, "가 기타 18 null 150");
        cover(at("14:00"), at("15:00"), at("16:00"));
        assertTrue(a.save(at("16:00"), plan()));
        undone(again + "바꿔서" + KEPT, "가 기타 18 null 30");
        cover(period(16, 22), period(16, 24), period(16, 26));
        assertTrue(a.save(period(16, 26), task("가", d(16))));
        undone(again + "바꿔서" + KEPT, "가 기타 16 null 30");
        cover(at("14:00"), at("15:00"), at("16:00")); // 덮지 않은 칸은 남는다.
        assertTrue(a.save(at("16:00"), task("나", d(19)).at("16:00").memo("A")));
        undone(null, "나 기타 19 15:00 30 A");
    }

    /** 여러 칸 가운데 다른 앱이 또 바꾼 칸만 그대로다(S549). */
    @Test
    void T_TWO_112_someAgain() throws IOException {
        cover(at("14:00"), at("15:00").minutes(90), at("16:00").minutes(120));
        assertTrue(a.save(at("16:00").minutes(120), at("17:00").minutes(120)));
        undone("그 사이 다른 창에서 바꾼 시작 시각은" + KEPT, "가 기타 18 17:00 90");
        cover(at("14:00"), task("2장", d(18)).at("15:00").minutes(90), task("3장", d(18)).at("16:00").minutes(120));
        assertTrue(a.save(task("3장", d(18)).at("16:00").minutes(120), task("3장", d(18)).at("17:00").minutes(150)));
        undone("그 사이 다른 창에서 바꾼 시작 시각, 걸리는 시간은" + KEPT, "2장 기타 18 17:00 150");
        cover(at("14:00"), at("15:00").minutes(90), at("16:00").minutes(120));
        assertTrue(a.save(at("16:00").minutes(120), at("17:00").minutes(150)));
        undone("그 사이 다른 창에서 바꿔서" + KEPT, "가 기타 18 17:00 150");
    }

    /** 이 앱이 그 칸을 또 바꾸거나 끝내거나 지우면 되돌리기가 없다(S417). 다른 칸과 다른 일, 다른 앱의 변경으로는 없어지지 않는다. */
    @Test
    void T_TWO_113_ownAgain() throws IOException {
        List<Runnable> own = List.of(() -> b.save(at("16:00"), at("18:00")), () -> b.done(),
                () -> b.tasks.delete(b.task("가"), DeleteScope.ONLY_THIS), () -> b.tasks.clearTime(b.task("가"), EditScope.ONLY_THIS));
        for (Runnable one : own) {
            cover(at("14:00"), at("15:00"), at("16:00"));
            one.run();
            assertFalse(b.tasks.canUndoCovered(c));
            List<String> before = plans();
            assertNull(undo());
            assertEquals(before, plans());
        }
        cover(at("14:00"), at("15:00"), at("16:00"));
        assertTrue(b.save(at("16:00"), task("나", d(18)).at("16:00").minutes(60)));
        b.tasks.delete(b.task("다른 일"), DeleteScope.ONLY_THIS);
        assertTrue(b.tasks.canUndoCovered(c));
        assertNull(undo());
        assertEquals(List.of("나 기타 18 15:00 60"), plans());
        cover(at("14:00"), at("15:00"), at("16:00")); // 다른 칸을 또 덮으면 둘 다 되돌릴 수 있다.
        Covered first = c;
        assertTrue(a.save(at("16:00"), at("16:00").minutes(90)) && b.save(at("16:00"), at("16:00").minutes(120)));
        assertTrue(first != c && b.tasks.canUndoCovered(first) && b.tasks.canUndoCovered(c));
        assertTrue(b.save(at("16:00").minutes(120), at("18:00").minutes(120)));
        assertFalse(b.tasks.canUndoCovered(first));
        assertTrue(b.tasks.canUndoCovered(c));
    }

    /** 저장할 때부터 있던 일과 겹치면 묻지 않고, 그 뒤에 생기거나 옮겨 온 일이면 묻는다. 취소하면 그대로다(S429, S554, S560). */
    @Test
    void T_TWO_114_overlap() throws IOException {
        Tasks.Spec study = task("스터디", d(18)).seq(2).kind(Kind.FIXED).at("15:30");
        start(at("14:00").minutes(60), study);
        assertTrue(a.save(at("14:00").minutes(60), at("15:00").minutes(60)) && b.save(at("14:00").minutes(60), at("16:00").minutes(60)));
        assertNull(undo());
        assertEquals(List.of(), asked);
        assertEquals("가 기타 18 15:00 60", plans().get(0));
        for (boolean moved : new boolean[] {false, true}) {
            start(at("14:00").minutes(60), task("스터디2", d(18)).seq(2).kind(Kind.FIXED).at("12:00"));
            assertTrue(a.save(at("14:00").minutes(60), at("15:00").minutes(60)) && b.save(at("14:00").minutes(60), at("16:00").minutes(60)));
            if (moved) {
                assertTrue(a.tasks.update(a.task("스터디2"), draft(task("스터디2", d(18)).kind(Kind.FIXED).at("12:00"), false),
                        draft(task("스터디2", d(18)).kind(Kind.FIXED).at("15:30"), false), o -> true, () -> EditScope.ONLY_THIS).done());
            } else {
                a.add(study);
            }
            answer = false;
            assertNull(undo());
            assertEquals("가 기타 18 16:00 60", plans().get(0));
            answer = true;
            assertNull(undo());
            String q = "15:30~16:00 '스터디" + (moved ? "2'와" : "'와") + " 30분 겹쳐요. 그래도 넣을까요?";
            assertEquals(List.of(q, q), asked);
            assertEquals("가 기타 18 15:00 60", plans().get(0));
        }
        start(at("14:00").minutes(60)); // 이미 겹쳐 있던 때는 묻지 않는다.
        assertTrue(a.save(at("14:00").minutes(60), at("15:00").minutes(60)) && b.save(at("14:00").minutes(60), at("15:30").minutes(60)));
        a.add(task("스터디", d(18)).kind(Kind.FIXED).at("15:40"));
        assertNull(undo());
        assertEquals(List.of(), asked);
    }

    /** 묻는 사이 다른 앱이 또 바꾸거나 지우거나 끝내면 그대로이고 까닭을 알린다. 다른 일이 또 겹치면 다시 묻는다. */
    @Test
    void T_TWO_114_changedWhileAsking() throws IOException {
        Map<String, Runnable> late = new LinkedHashMap<>();
        late.put("17:00으로 바꿔서", () -> a.save(at("16:00").minutes(60), at("17:00").minutes(60)));
        late.put("지워서", () -> a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS));
        late.put("끝내서", () -> a.done());
        late.put("", () -> a.add(task("회의", d(18)).at("15:00")));
        for (Map.Entry<String, Runnable> e : late.entrySet()) {
            cover(at("14:00").minutes(60), at("15:00").minutes(60), at("16:00").minutes(60));
            a.add(task("스터디", d(18)).at("15:30"));
            assertEquals(e.getKey().isEmpty() ? null : "그 사이 다른 창에서 " + e.getKey() + KEPT, b.tasks.undoCovered(c, o -> {
                asked.add(o.question());
                if (asked.size() == 1) {
                    e.getValue().run();
                }
                return asked.size() == 1;
            }).text());
            assertEquals(e.getKey().isEmpty() ? 2 : 1, asked.size());
            String left = plans().get(0);
            assertTrue(left.startsWith(e.getKey().startsWith("17") ? "가 기타 18 17:00 60" : e.getKey().equals("지워서") ? "스터디 " : "가 기타 18 16:00 60"), left);
        }
    }

    /** 포인트와 경험치, 그 일의 보상은 되돌려도 그대로다. */
    @Test
    void T_TWO_118_reward() throws IOException {
        start(at("14:00"));
        assertTrue(a.save(at("14:00"), at("15:00")));
        a.done();
        assertTrue(b.save(at("14:00"), at("16:00")));
        assertNull(undo());
        AppData saved = new Run().data;
        Task t = saved.getBook().find("가");
        assertEquals("15:00", t.getStartTime().toString());
        assertEquals(List.of(10, 10, 10, 10), List.of(saved.getPoints(), saved.activePet().getExp(), t.getRewardPoints(), t.getRewardExp()));
    }

    /** 덮은 뒤 끌어 놓으면 덮은 쪽의 되돌리기가 없어지고 놓기를 되돌려도 돌아오지 않는다. 놓은 뒤 다른 칸을 덮으면 저마다 자기 값만 돌린다. */
    @Test
    void T_TWO_119_place() throws IOException {
        cover(at("14:00"), at("15:00"), at("16:00"));
        assertNotNull(b.tasks.placeAt(b.task("가"), d(18), 18 * 60, o -> true, () -> null).text());
        assertFalse(b.tasks.canUndoCovered(c));
        b.tasks.undoPlace();
        assertFalse(b.tasks.canUndoCovered(c));
        assertNull(undo());
        assertEquals(List.of("가 기타 18 16:00 30", OTHER), plans());
        for (boolean place : new boolean[] {true, false}) {
            start(plan());
            b.tasks.placeAt(b.task("가"), d(18), 600, o -> true, () -> null);
            assertTrue(a.save(at("10:00"), at("10:00").minutes(90)) && b.save(at("10:00"), at("10:00").minutes(120)));
            if (place) {
                b.tasks.undoPlace();
            } else {
                assertNull(undo());
            }
            assertEquals(List.of(place ? "가 기타 18 null 120" : "가 기타 18 10:00 90"), plans());
            if (place) {
                assertNull(undo());
            } else {
                b.tasks.undoPlace();
            }
            assertEquals(List.of("가 기타 18 null 90"), plans());
        }
    }

    /** 되돌리면 끝이 04:00을 넘으면 하나도 되돌리지 않는다. 또 바뀐 것이 먼저다(S430, S555, S550). */
    @Test
    void T_TWO_115_late() throws IOException {
        Tasks.Spec two = plan().at("02:00").nextDay().minutes(60);
        cover(at("14:00").minutes(60), two, at("22:00").minutes(180));
        undone(LATE, "가 기타 18 22:00 180");
        cover(at("14:00").minutes(60), plan().at("02:00").nextDay().minutes(90), at("22:00").minutes(180));
        assertTrue(a.save(at("22:00").minutes(180), at("22:00").minutes(150)));
        undone(LATE, "가 기타 18 22:00 150");
        cover(at("14:00").minutes(60), two, at("22:00").minutes(180));
        assertTrue(a.save(at("22:00").minutes(180), at("21:00").minutes(180)));
        undone("그 사이 다른 창에서 21:00으로 바꿔서" + KEPT, "가 기타 18 21:00 180");
    }

    /** 다른 앱이 지운 일을 이 앱이 되살리며 덮은 칸을 바꾸면 되돌리기가 없다(S417). 바꾸지 않았으면 되돌린다. */
    @Test
    void T_TWO_117_revived() throws IOException {
        for (String to : List.of("18:00", "16:00")) {
            start(at("14:00"));
            assertTrue(a.save(at("14:00"), at("15:00")) && b.save(at("14:00"), at("16:00")));
            Task held = b.task("가");
            a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
            assertTrue(b.tasks.update(held, draft(at("16:00"), false), draft(at(to).memo("초안"), false), o -> true, () -> EditScope.ONLY_THIS).done());
            assertEquals(to.equals("16:00"), b.tasks.canUndoCovered(c));
            assertNull(undo());
            assertEquals(List.of("가 기타 18 " + (to.equals("16:00") ? "15:00" : to) + " 30 초안"), plans());
        }
    }

    /** 저장하기 전에 이미 끝낸 일은 끝낸 채 되돌린다(S547). */
    @Test
    void T_TWO_116_doneBefore() throws IOException {
        start(at("14:00"));
        assertTrue(a.save(at("14:00"), at("15:00")));
        a.done();
        assertTrue(b.save(at("14:00"), at("16:00")));
        assertTrue(b.save(at("16:00"), at("16:00").memo("초안")));
        assertNull(undo());
        assertEquals(List.of("가 기타 18 15:00 30 초안끝"), plans());
    }

    /** 저장에 실패하면 그대로이고 저장 실패를 알린다. 되돌리기는 남는다. */
    @Test
    void E_TWO_25_saveFails() throws IOException {
        cover(at("14:00"), at("15:00"), at("16:00"));
        TaskController failing = b.tasks(new DataStore() {
            @Override
            public LoadResult load() {
                return b.store.load();
            }

            @Override
            public void save(AppData data) throws IOException {
                throw new IOException("저장 실패");
            }
        });
        assertNull(failing.undoCovered(c, o -> true).text());
        assertEquals(List.of("되돌리기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        assertEquals("16:00", b.task("가").getStartTime().toString());
        undone(null, "가 기타 18 15:00 30");
        assertNull(failing.undoCovered(c, o -> true).text()); // 되돌릴 것이 없으면 저장하지 않는다.
        assertEquals(1, errors.size());
    }

    /** 되돌리면 기간이 어긋나는 칸은 그대로이고 나머지만 되돌린다. 글은 하나다. 다른 날로 옮기지 않는다(S298). */
    @Test
    void E_TWO_26_period() throws IOException {
        cover(period(16, 22), period(16, 24), period(16, 26));
        assertTrue(a.save(period(16, 26), period(25, 26)));
        undone(PERIOD, "가 기타 25 null 30 25~26");
        cover(period(16, 22), period(20, 22), period(18, 22)); // 마감이 되돌릴 첫날보다 전이다.
        assertTrue(a.save(period(18, 22), period(18, 19)));
        undone(PERIOD, "가 기타 18 null 30 18~19");
        cover(period(16, 22), period(16, 24), period(16, 26)); // 되돌릴 마감보다 후에 놓였다.
        a.tasks.placeAt(a.task("가"), d(25), 600, o -> true, () -> null);
        undone(PERIOD, "가 기타 25 10:00 30 16~26");
        for (String again : List.of("3장", "4장")) {
            cover(period(16, 22), named("2장", 16, 24), named("3장", 16, 26));
            assertTrue(a.save(named("3장", 16, 26), named(again, 25, 26)));
            undone(PERIOD, (again.equals("3장") ? "2장" : again) + " 기타 25 null 30 25~26");
        }
        start(period(16, 22));
        a.tasks.placeAt(a.task("가"), d(17), 600, o -> true, () -> null);
        assertTrue(b.save(period(16, 22), task("가", d(19)).at("22:00"), true, EditScope.ONLY_THIS));
        assertTrue(a.save(period(16, 22), period(18, 22)));
        assertEquals(PERIOD, undo());
        assertEquals(List.of("가 기타 19 22:00 30 18~22"), plans());
        start(period(16, 22)); // 되돌릴 날이 새 마감보다 후다.
        a.tasks.placeAt(a.task("가"), d(20), 600, o -> true, () -> null);
        assertTrue(b.save(period(16, 22), task("가", d(18)).at("22:00"), true, EditScope.ONLY_THIS));
        assertTrue(a.save(period(16, 22), period(16, 19)));
        assertEquals(PERIOD, undo());
        assertEquals(List.of("가 기타 18 22:00 30 16~19"), plans());
        start(period(16, 22)); // 걸리는 시간은 돌아온다.
        a.tasks.placeAt(a.task("가"), d(17), 600, o -> true, () -> null);
        assertTrue(a.save(period(16, 22), period(16, 22).minutes(90)));
        assertTrue(b.save(period(16, 22), task("가", d(19)).at("22:00").minutes(120), true, EditScope.ONLY_THIS));
        assertTrue(a.save(period(16, 22), period(18, 22)));
        assertEquals(PERIOD, undo());
        assertEquals(List.of("가 기타 19 22:00 90 18~22"), plans());
    }
}
