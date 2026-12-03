package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.controller.TourController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.Examples;
import planningpet.app.model.Filled;
import planningpet.app.model.LoadResult;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Covered;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Overlap;
import planningpet.schedule.model.Placement;
import planningpet.schedule.model.Placement.Gone;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;
import planningpet.schedule.model.Tasks;
import planningpet.settings.controller.SettingsController;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.BuyResult;
import planningpet.shop.model.ItemId;
import planningpet.shop.model.Shop;

/** 06 22번 "다른 실행이 먼저 저장했을 때"(D-130). 한 파일을 읽은 두 실행 A와 B다. 화면은 없다. */
class TwoRunsTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private final List<String> errors = new ArrayList<>();
    private Run a;
    private Run b;

    /** 한 실행. 파일에서 읽은 데이터와 controller. */
    private final class Run {
        final SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        final AppData loaded = store.load().data();
        final AppData data = loaded != null ? loaded : new AppData(Apps.clock(NOW));
        final AppController app = new AppController(data, store, errors::add);
        final RewardController reward = new RewardController(data, app);
        final TaskController tasks = new TaskController(data, app);
        final ShopController shop = new ShopController(data, app);
        final PetController pets = new PetController(data, app);

        Task task(String id) {
            return data.getBook().getTasks().stream().filter(t -> t.getId().equals(id)).findFirst().orElseThrow();
        }
    }

    /** points와 tasks를 저장하고 A와 B가 읽는다. */
    private void start(int points, Task... tasks) throws IOException {
        AppData first = Apps.data(NOW, tasks);
        first.setPoints(points);
        start(first);
    }

    private void start(AppData first) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = new Run();
        b = new Run();
    }

    private static Task todo(String id) {
        return task(id, d(16)).task();
    }

    /** 새로 읽은 포인트, 고양이의 경험치, 오늘 횟수, 끝낸 일의 id. */
    private String saved() {
        AppData data = new Run().data;
        return data.getPoints() + "P " + data.pet(PetKind.CAT).getExp() + " " + data.getRewardCount() + " "
                + data.getBook().getTasks().stream().filter(Task::isDone).map(Task::getId).toList();
    }

    /** 그날 처음 켠 앱의 브리핑은 목록과 같은 최신 수이고, 다른 앱이 먼저 브리핑했어도 브리핑한다(설문 55 S243). */
    @Test
    void E_TWO_3_briefingCountsLatest() throws IOException {
        AppData first = Apps.data(NOW, todo("가"));
        first.setLastOpenDay(d(15));
        first.setStreak(5);
        start(first);
        a.app.onWindowShown();
        a.tasks.add(task("나", d(16)).draft(), o -> true);
        b.app.onWindowShown();
        assertEquals("오늘 할 일 2개 남았어.", b.app.getBubble().getLine());
        assertEquals(6, new Run().data.getStreak());
    }

    /** 브리핑하기 전에 이 앱이 저장하며 다른 앱의 것을 읽었어도 브리핑한다. 그 뒤에 켠 앱은 평소의 말이다(S241, S243). */
    @Test
    void T_LIVE_5_briefAfterOwnSave() throws IOException {
        AppData first = Apps.data(NOW);
        first.setLastOpenDay(d(15));
        first.setStreak(5);
        start(first);
        a.app.onWindowShown();
        b.app.change("설정", () -> { });
        b.app.onWindowShown();
        assertEquals("오늘은 할 일이 없어. 아래 칸에 하나 적어 볼까?", b.app.getBubble().getLine());
        Run c = new Run();
        c.app.onWindowShown();
        assertEquals(List.of("오늘은 할 일이 없어.", 6), List.of(c.app.getBubble().getLine(), new Run().data.getStreak()));
    }

    /** 다른 앱이 오늘 브리핑한 뒤 저장에 실패해도 앞에서 만든 브리핑을 보인다. */
    @Test
    void E_TWO_4_briefingKeptWhenSaveFails() throws Exception {
        AppData first = Apps.data(NOW, todo("가"));
        first.setLastOpenDay(d(15));
        start(first);
        a.app.onWindowShown();
        b.store.waitMillis = 50;
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN");
            held.createStatement().executeQuery("SELECT points FROM app").next();
            b.app.onWindowShown();
        }
        assertEquals("오늘 할 일 1개 남았어.", b.app.getBubble().getLine());
        assertEquals(List.of("연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        errors.clear();
    }

    @AfterEach
    void noSaveFailure() {
        assertEquals(List.of(), errors);
    }

    @Test
    void T_TWO_1_bothRewardsCount() throws IOException {
        start(120, todo("가"), todo("나"));
        a.reward.complete(a.task("가"));
        b.reward.complete(b.task("나"));
        assertEquals("140P 20 2 [가, 나]", saved());
    }

    @Test
    void T_TWO_2_dailyCapOfBoth() throws IOException {
        AppData first = Apps.data(NOW, todo("가"), todo("나"));
        first.setRewardCount(d(16), 19);
        start(first);
        a.reward.complete(a.task("가"));
        b.reward.complete(b.task("나"));
        assertEquals("10P 10 20 [가, 나]", saved());
        assertEquals(0, new Run().task("나").getRewardPoints());
    }

    @Test
    void T_TWO_3_oneRewardForOneTask() throws IOException {
        start(0, todo("가"));
        Task held = b.task("가");
        a.reward.complete(a.task("가"));
        b.reward.complete(held);
        assertEquals("10P 10 1 [가]", saved());
        assertEquals("오늘 할 일은 다 끝냈어!", b.app.getBubble().getLine()); // 완료 말이 아니라 다시 센 말(D-106)
        a.reward.uncomplete(a.task("가"));
        b.reward.uncomplete(held);
        assertEquals("0P 0 0 []", saved());
    }

    @Test
    void T_TWO_4_deletedTaskStaysDeleted() throws IOException {
        start(0, todo("가"));
        Task held = b.task("가");
        a.reward.complete(a.task("가"));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        b.reward.complete(held);
        b.reward.uncomplete(held);
        b.tasks.delete(held, DeleteScope.ONLY_THIS);
        assertEquals("10P 10 1 []", saved());
        assertEquals(List.of(), new Run().data.getBook().getTasks());
        assertEquals(1, new Run().data.getBook().getDeletedRewarded().size());
    }

    @Test
    void T_TWO_5_deletedTaskSavedInDialogComesBack() throws IOException {
        start(0, todo("가"));
        Task held = b.task("가");
        a.reward.complete(a.task("가"));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        assertTrue(b.tasks.update(held, edited("가"), edited("고침"), o -> true, () -> null).done());
        assertSame(held, b.task("가"));
        assertEquals("고침", new Run().task("가").getTitle());
        assertEquals("10P 10 1 [가]", saved());
        assertEquals(List.of(), new Run().data.getBook().getDeletedRewarded());
        b.reward.uncomplete(held);
        assertEquals("0P 0 0 []", saved());
    }

    /** A가 취소하고 지운 보상은 B가 다시 만들어도 남지 않는다. 다시 만든 일을 A가 잡은 옛 객체로 지워도 지워진다. */
    @Test
    void E_TWO_1_canceledRewardIsNotRevived() throws IOException {
        start(0, todo("가"));
        a.reward.complete(a.task("가"));
        b.reward.attend();
        Task held = b.task("가");
        Task old = a.task("가");
        a.reward.uncomplete(old);
        a.tasks.delete(old, DeleteScope.ONLY_THIS);
        assertTrue(b.tasks.update(held, edited("가"), edited("고침"), o -> true, () -> null).done());
        assertEquals("고침", new Run().task("가").getTitle());
        assertEquals("20P 0 0 []", saved());
        a.tasks.delete(old, DeleteScope.ONLY_THIS);
        assertEquals(List.of(), new Run().data.getBook().getTasks());
    }

    private static TaskDraft edited(String title) {
        return new TaskDraft(Kind.TASK, title, Category.OTHER, d(16), null, null, 30, "", null, null, false, null,
                d(16), true);
    }

    @Test
    void T_TWO_6_pointsSpentByOtherRun() throws IOException {
        start(120);
        a.shop.buy(ItemId.RUG);
        assertEquals(new BuyResult(BuyResult.Outcome.NOT_ENOUGH, 60), b.shop.buy(ItemId.PLANT));
        assertEquals("20P 0 0 []", saved());
        assertEquals(Set.of(ItemId.RUG), new Run().data.getOwnedItems());
    }

    /** B의 구매 확인 창이 떠 있는 동안 A가 한 일이 까닭의 글이다(D-149). 파일에서 읽은 산 차례를 지킨다. */
    @Test
    void T_TWO_93_spentByOtherRun() throws IOException {
        assertEquals("다른 창에서 러그를 사서 지금 20P예요", spentText(120, () -> a.shop.buy(ItemId.RUG)));
        assertEquals("다른 창에서 쿠션과 뼈다귀를 사서 지금 60P예요", spentText(150, () -> {
            a.shop.buy(ItemId.CUSHION);
            a.shop.buy(ItemId.BONE);
            a.shop.toggle(ItemId.CUSHION);
        }));
        assertEquals("다른 창에서 체크를 풀어 지금 75P예요", spentText(85, () -> a.reward.uncomplete(a.task("나"))));
        assertEquals("다른 창에서 포인트가 바뀌어 지금 30P예요", spentText(120, () -> {
            a.shop.buy(ItemId.RUG);
            a.reward.complete(a.task("가"));
        }));
        assertEquals(null, spentText(120, () -> { }));
        int[] heard = startedOver();
        AppData opened = b.data.copy();
        assertEquals(BuyResult.Outcome.NOT_ENOUGH, b.shop.buy(ItemId.PLANT).outcome());
        assertEquals(Arrays.asList(null, 1), Arrays.asList(Shop.spentText(opened, b.data), heard[1]));
    }

    /** 할 일 "가"와 끝낸 "나", points 포인트에서 B가 확인 창을 띄운 뒤 A가 other를 하고 B가 화분(80P)을 샀다. 샀으면 null이다. */
    private String spentText(int points, Runnable other) throws IOException {
        start(points - 10, todo("가"), todo("나"));
        a.reward.complete(a.task("나"));
        b = new Run();
        AppData opened = b.data.copy();
        other.run();
        return b.shop.buy(ItemId.PLANT).outcome() == BuyResult.Outcome.NOT_ENOUGH ? Shop.spentText(opened, b.data) : null;
    }

    @Test
    void T_TWO_6_sameItemOnce() throws IOException {
        start(120);
        a.shop.buy(ItemId.BONE);
        b.shop.buy(ItemId.BONE);
        assertEquals("80P 0 0 []", saved());
    }

    /** A가 되판 쿠션을 B가 놓고 되판다. 예외 없이 그대로다. */
    @Test
    void E_TWO_2_itemSoldByOtherRun() throws IOException {
        start(cushion(Set.of()));
        a.shop.sell(ItemId.CUSHION);
        int points = new Run().data.getPoints();
        b.shop.toggle(ItemId.CUSHION);
        assertEquals(Change.none(), b.shop.sell(ItemId.CUSHION));
        assertEquals(points, new Run().data.getPoints());
        assertEquals(Set.of(), new Run().data.getPlacedItems());
    }

    @Test
    void T_TWO_7_bothRemove() throws IOException {
        start(cushion(Set.of(ItemId.CUSHION)));
        a.shop.toggle(ItemId.CUSHION);
        b.shop.toggle(ItemId.CUSHION);
        assertEquals(Set.of(), new Run().data.getPlacedItems());
        assertEquals(Set.of(), b.data.getPlacedItems());
    }

    @Test
    void T_TWO_7_bothPlace() throws IOException {
        start(cushion(Set.of()));
        a.shop.toggle(ItemId.CUSHION);
        b.shop.toggle(ItemId.CUSHION);
        assertEquals(Set.of(ItemId.CUSHION), new Run().data.getPlacedItems());
        assertEquals(Set.of(ItemId.CUSHION), b.data.getPlacedItems());
    }

    /** 쿠션을 가졌고 placed가 놓인 데이터. */
    private static AppData cushion(Set<ItemId> placed) {
        AppData first = Apps.data(NOW);
        first.setOwnedItems(Set.of(ItemId.CUSHION));
        first.setPlacedItems(placed);
        return first;
    }

    @Test
    void T_TWO_9_firstPetStays() {
        a = new Run();
        b = new Run();
        a.pets.choose(PetKind.CAT, "나비", false);
        b.pets.choose(PetKind.DOG, "바둑이", true);
        AppData saved = new Run().data;
        assertEquals(List.of("나비"), saved.getPets().stream().map(PetState::getName).toList());
        assertEquals(PetKind.CAT, b.data.getActiveKind());
        assertEquals(List.of(), saved.getBook().getTasks());
    }

    /** A가 먼저 데려와 키운 강아지의 이름과 경험치, A가 다시 고른 고양이가 그대로다. */
    @Test
    void T_TWO_10_adoptedPetStays() throws IOException {
        start(0, todo("가"));
        a.pets.adopt(PetKind.DOG, "초코");
        a.reward.complete(a.task("가"));
        a.pets.select(PetKind.CAT, PetEvents.Via.CHIP);
        assertEquals(Change.none(), b.pets.adopt(PetKind.DOG, "보리"));
        AppData saved = new Run().data;
        assertEquals(List.of("나비", "초코"), saved.getPets().stream().map(PetState::getName).toList());
        assertEquals(10, saved.pet(PetKind.DOG).getExp());
        assertEquals(PetKind.CAT, saved.getActiveKind());
    }

    /** 새로 읽으면 다른 앱의 일이 보이고 말풍선의 수를 다시 센다. 달라진 것이 없거나 쓰기 잠금이 걸려 있어도 그대로다. */
    @Test
    void E_TWO_7_refresh() throws Exception {
        start(0, todo("가"));
        b.app.onWindowShown();
        int[] heard = {0};
        b.data.onChange(() -> heard[0]++);
        b.app.refresh();
        assertEquals(0, heard[0]);
        a.tasks.add(task("나", d(16)).draft(), o -> true);
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            b.app.refresh();
        }
        assertEquals(List.of(1, 2, "오늘 할 일 2개 남았어."),
                List.of(heard[0], b.data.getBook().getTasks().size(), b.app.getBubble().getLine()));
    }

    /** 삭제 창이 보는 최신 값(D-145). 다른 앱이 저장 도중 멈춰 파일이 잠기면 기다리지 않고 다음에 읽는다. 저장하기 전의 읽기는 기다린다. */
    @Test
    void E_TWO_21_latestDoesNotWait() throws Exception {
        start(0, todo("가"));
        Task shown = b.task("가");
        a.reward.complete(a.task("가"));
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN EXCLUSIVE");
            long from = System.nanoTime();
            assertFalse(b.tasks.latest(shown).isDone());
            assertTrue(System.nanoTime() - from < 1_500_000_000L);
            b.store.waitMillis = 2000;
            from = System.nanoTime();
            b.app.refresh();
            assertTrue(System.nanoTime() - from > 1_500_000_000L);
        }
        assertEquals(List.of(true, 10), List.of(b.tasks.latest(shown).isDone(), shown.getRewardPoints()));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        assertNull(b.tasks.latest(shown));
    }

    /** 시각 없는 60분 "가"(11-18)의 시각 고치기 창을 B가 연 사이 A가 날짜를 11-19로 바꾼다. "스터디"는 day 16:00, 60분이다. */
    private void moved(int day) throws IOException {
        start(0, plan().minutes(60).task(), task("스터디", d(day)).kind(Kind.FIXED).at("16:00").minutes(60).task());
        window(a, plan().minutes(60), task("가", d(19)).minutes(60));
    }

    /** B가 16:00을 저장한다. 물음은 asked에 적고 answer를 하고 나서 그 결과로 답한다. */
    private boolean saveAt16(List<String> asked, BooleanSupplier answer) {
        return b.tasks.update(b.task("가"), draft(plan().minutes(60), true), draft(plan().minutes(60).at("16:00"), true),
                o -> asked.add(o.question()) && answer.getAsBoolean(), () -> EditScope.ONLY_THIS).done();
    }

    @Test
    void T_TWO_25_asksOverlapWhereItGoes() throws IOException {
        List<String> asked = new ArrayList<>();
        moved(19);
        assertFalse(saveAt16(asked, () -> false));
        assertEquals("가 기타 19 null 60 ", plans().get(0));
        assertTrue(saveAt16(asked, () -> true));
        assertEquals("가 기타 19 16:00 60 ", plans().get(0));
        String question = "11/19(목) 16:00~17:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?";
        assertEquals(List.of(question, question), asked);
    }

    @Test
    void T_TWO_26_noAskForOldPlace() throws IOException {
        List<String> asked = new ArrayList<>();
        moved(18);
        assertTrue(saveAt16(asked, () -> false));
        assertEquals(List.of(), asked);
        assertEquals("가 기타 19 16:00 60 ", plans().get(0));
    }

    /** 묻는 사이 다른 앱이 또 옮겨 다른 겹침이 생기면 저장하지 않고 다시 묻는다. */
    @Test
    void E_TWO_8_asksAgainWhenMovedWhileAsking() throws IOException {
        List<String> asked = new ArrayList<>();
        moved(19);
        a.tasks.add(task("면접", d(20)).at("16:00").draft(), o -> true);
        assertFalse(saveAt16(asked, () -> asked.size() == 1 && window(a, task("가", d(19)).minutes(60), task("가", d(20)).minutes(60))));
        assertEquals("가 기타 20 null 60 ", plans().get(0));
        assertEquals(List.of("11/19(목) 16:00~17:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?",
                "11/20(금) 16:00~16:30 '면접'과 30분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** "가"(11-18, 시각 없음, 30분)와 11-18 16:00 "스터디"가 있는 두 앱에서 A가 one을 하고 B의 창이 wrote를 저장할 때의 물음. */
    private List<String> questions(Runnable one, Tasks.Spec wrote, boolean timeOnly) throws IOException {
        List<String> asked = new ArrayList<>();
        start(0, plan().task(), task("스터디", d(18)).kind(Kind.FIXED).at("16:00").minutes(60).task());
        Task held = b.task("가");
        one.run();
        b.tasks.update(held, draft(plan(), timeOnly), draft(wrote, timeOnly), o -> asked.add(o.question()), () -> EditScope.ONLY_THIS);
        return asked;
    }

    /** 창이 자리를 바꾸지 않았으면 다른 앱이 정한 시각, 날짜, 걸리는 시간으로 묻지 않는다(S355). */
    @Test
    void T_TWO_40_noAskForOtherPlace() throws IOException {
        Tasks.Spec title = task("보고서", d(18));
        assertEquals(List.of(), questions(() -> window(a, plan(), plan().at("16:00")), title, false));
        assertEquals("보고서 기타 18 16:00 30 ", plans().get(0));
        assertEquals(List.of(), questions(() -> window(a, plan(), plan().at("16:00")), plan().minutes(15), false));
        assertEquals("가 기타 18 16:00 15 ", plans().get(0));
    }

    /** 다른 앱이 정한 자리에서 걸리는 시간을 늘리면 묻고(S380, S381), 겹치지 않거나 줄였으면(S382, 위) 묻지 않는다. 시각 고치기 창도 같다. */
    @Test
    void T_TWO_43_asksForLonger() throws IOException {
        Runnable on = () -> window(a, plan(), plan().at("16:00"));
        Runnable before = () -> window(a, plan(), plan().at("15:00"));
        assertEquals(List.of("16:00~17:00 '스터디'와 45분 겹쳐요. 그래도 넣을까요?"), questions(on, plan().minutes(45), false));
        assertEquals(List.of(), questions(before, plan().minutes(45), false));
        assertEquals(List.of("16:00~17:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), questions(before, plan().minutes(90), false));
        Runnable moved = () -> window(a, plan(), task("가", d(18)).at("15:00"));
        assertEquals(List.of("16:00~17:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), questions(moved, plan().minutes(90), true));
        assertEquals(List.of(), questions(moved, plan().minutes(45), true));
    }

    /** 물을 자리: 놓인 기간 할 일과 시각 고치기 창의 지운 일, 끝낸 일은 묻지 않고, 나머지는 합친 날과 걸리는 시간으로 묻는다. */
    @Test
    void E_TWO_13_whichPlaceAsks() throws IOException {
        Tasks.Spec period = task("가", d(17)).period(d(17), d(22));
        Tasks.Spec at = plan().at("16:00");
        Runnable toPeriod = () -> window(a, plan(), period);
        Runnable delete = () -> a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        Runnable done = () -> a.reward.complete(a.task("가"));
        List<String> one = List.of("16:00~17:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?");
        assertEquals(List.of(), questions(() -> {
            toPeriod.run();
            a.tasks.placeAt(a.task("가"), d(18), 960, o -> true, () -> null);
        }, task("가", d(17)), false));
        assertEquals(List.of(one, one), List.of(questions(toPeriod, at, false), questions(toPeriod, at, true)));
        assertEquals(List.of(one, List.of()), List.of(questions(delete, at, false), questions(delete, at, true)));
        assertEquals(List.of(one, List.of()), List.of(questions(done, at, false), questions(done, at, true)));
        assertEquals(List.of("16:00~17:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?"),
                questions(() -> window(a, plan(), plan().minutes(120)), plan().at("15:00"), true));
    }

    /** 다른 앱이 기간을 꺼 보통 할 일이 되면 기간 할 일의 수정 창이 걸리는 시간을 늘려도 묻는다(D-141). */
    @Test
    void E_TWO_13_asksWhenPeriodTurnedOff() throws IOException {
        List<String> asked = new ArrayList<>();
        Tasks.Spec period = task("가", d(17)).period(d(17), d(22));
        start(0, period.task(), task("스터디", d(19)).kind(Kind.FIXED).at("16:00").minutes(60).task());
        window(a, period, task("가", d(19)).at("16:00"));
        TaskDraft longer = draft(task("가", d(17)).period(d(17), d(22)).minutes(45), false);
        assertFalse(b.tasks.update(b.task("가"), draft(period, false), longer, o -> !asked.add(o.question()), () -> EditScope.ONLY_THIS).done());
        assertEquals(List.of("11/19(목) 16:00~17:00 '스터디'와 45분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** 앞날 밤의 일이 창이 보이는 날의 일이면 날짜를 붙이지 않는다. */
    @Test
    void E_TWO_14_nightOfShownDay() throws IOException {
        List<String> asked = new ArrayList<>();
        start(0, plan().task(), task("알바", d(18)).kind(Kind.FIXED).at("23:00").minutes(120).task());
        window(a, plan(), task("가", d(19)));
        b.tasks.update(b.task("가"), draft(plan(), true), draft(plan().at("00:30"), true), o -> asked.add(o.question()), () -> EditScope.ONLY_THIS);
        assertEquals(List.of("23:00~01:00(다음 날) '알바'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
    }

    /** 새로 읽지 못하면 알리지도 바꾸지도 않는다. */
    @Test
    void E_TWO_15_refreshUnreadable() throws IOException {
        start(0, todo("가"));
        int[] heard = {0};
        b.data.onChange(() -> heard[0]++);
        Files.write(folder.resolve(SqliteDataStore.FILE), new byte[4096]);
        b.app.refresh();
        assertEquals(List.of(0, 1, List.of()), List.of(heard[0], b.data.getBook().getTasks().size(), errors));
    }

    /** 예시 21개를 저장하고 A와 B가 읽는다. B의 물음에 답하는 사이 A가 one을 한다. 돌려주는 값은 B의 결과다. */
    private Change<TaskController.Cleared> clearWhile(Runnable one) throws IOException {
        AppData first = Apps.data(NOW);
        Examples.fill(first);
        start(first);
        return b.tasks.clearSamples(q -> {
            one.run();
            return true;
        });
    }

    private static Task titled(Run r, String title) {
        return r.data.getBook().getTasks().stream().filter(t -> t.getTitle().equals(title)).findFirst().orElseThrow();
    }

    @Test
    void E_TWO_10_editedSampleStays() throws IOException {
        assertEquals(new Change<>(false, new TaskController.Cleared(19, 1)), clearWhile(() -> {
            Tasks.Spec opened = task("자소서 초안", d(16)).at("14:00").minutes(90);
            assertTrue(save(a, titled(a, "자소서 초안"), opened, task("내 자소서", d(16)).at("14:00").minutes(90), false, EditScope.ONLY_THIS));
            a.tasks.delete(titled(a, "토익 단어"), DeleteScope.ONLY_THIS);
        }));
        AppData saved = new Run().data;
        assertEquals(List.of(List.of("내 자소서"), Set.of(), Map.of()), List.of(
                saved.getBook().getTasks().stream().map(Task::getTitle).toList(), saved.getSampleIds(), saved.getSampleLooks()));
        assertEquals("예시를 지웠어. 수업부터 넣어 볼까?", b.app.getBubble().getLine());
    }

    @Test
    void E_TWO_10_nothingLeft() throws IOException {
        assertEquals(Change.none(), clearWhile(() -> assertEquals(21, a.tasks.clearSamples(q -> true).value().deleted())));
        assertEquals(List.of(), new Run().data.getBook().getTasks());
        assertFalse("예시를 지웠어. 수업부터 넣어 볼까?".equals(b.app.getBubble().getLine()));
        assertEquals(Change.none(), clearWhile(() -> Examples.samples(a.data).forEach(t -> a.tasks.delete(t, DeleteScope.ONLY_THIS))));
        assertEquals(21, new Run().data.getSampleIds().size());
    }

    /** B가 held를 day 일 hour시에 끌어 놓는다. 물음은 asked에 적고 answer를 하고 나서 그 결과로 답한다. */
    private String drop(Task held, int day, int hour, List<String> asked, BooleanSupplier answer, Supplier<EditScope> scope) {
        return b.tasks.placeAt(held, d(day), hour * 60, o -> asked.add(o.question()) && answer.getAsBoolean(), scope).text();
    }

    private String drop(int hour, List<String> asked, BooleanSupplier answer) {
        return drop(b.task("가"), 18, hour, asked, answer, () -> EditScope.ONLY_THIS);
    }

    @Test
    void T_TWO_12_dropPullsByLatest() throws IOException {
        start(0, plan().task());
        window(a, plan(), plan().minutes(480));
        assertEquals("다음 날 04:00까지 끝나야 해서 20:00에 놓았어요", drop(22, new ArrayList<>(), () -> true));
        assertEquals(List.of("가 기타 18 20:00 480 "), plans());
    }

    @Test
    void T_TWO_27_dropKeepsDeletedAndDone() throws IOException {
        start(0, plan().task());
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        assertNull(drop(15, new ArrayList<>(), () -> true));
        assertEquals(List.of(), plans());
        start(0, plan().task());
        a.reward.complete(a.task("가"));
        assertNull(drop(15, new ArrayList<>(), () -> true));
        assertEquals(List.of("가 기타 18 null 30  끝"), plans());
    }

    @Test
    void T_TWO_28_dropOutOfNewPeriod() throws IOException {
        start(0, plan().task());
        window(a, plan(), task("가", d(20)).period(d(20), d(22)));
        assertEquals("11/20부터 11/22까지 놓을 수 있어요", drop(15, new ArrayList<>(), () -> true));
        assertEquals(List.of("가 기타 20 null 30 ~22"), plans());
    }

    /** 60분 "가"를 A가 120분으로 바꾼다. "스터디"는 17:00, 60분이다. */
    private void longer() throws IOException {
        start(0, plan().minutes(60).task(), task("스터디", d(18)).kind(Kind.FIXED).at("17:00").minutes(60).task());
        window(a, plan().minutes(60), plan().minutes(120));
    }

    @Test
    void T_TWO_29_dropAsksByLatest() throws IOException {
        List<String> asked = new ArrayList<>();
        longer();
        assertNull(drop(16, asked, () -> false));
        assertEquals(List.of("17:00~18:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals("가 기타 18 null 120 ", plans().get(0));
    }

    @Test
    void T_TWO_30_dropAsksAgain() throws IOException {
        List<String> asked = new ArrayList<>();
        longer();
        assertNull(drop(16, asked, () -> asked.size() == 1 && window(a, plan().minutes(120), plan().minutes(90))));
        assertEquals(List.of("17:00~18:00 '스터디'와 60분 겹쳐요. 그래도 넣을까요?",
                "17:00~18:00 '스터디'와 30분 겹쳐요. 그래도 넣을까요?"), asked);
        assertEquals("가 기타 18 null 90 ", plans().get(0));
    }

    /** 겹침에 답하는 사이 놓을 수 없는 날이 되면 바꾸지 않고 까닭 글이고, 끝나거나 지워지면 글 없이 그대로다. */
    @Test
    void E_TWO_12_dropStopsWhileAsking() throws IOException {
        longer();
        assertEquals("11/20부터 11/22까지 놓을 수 있어요", drop(16, new ArrayList<>(),
                () -> window(a, plan().minutes(120), task("가", d(20)).period(d(20), d(22)).minutes(120))));
        assertEquals("가 기타 20 null 120 ~22", plans().get(0));
        longer();
        assertNull(drop(16, new ArrayList<>(), () -> {
            a.reward.complete(a.task("가"));
            return true;
        }));
        assertEquals("가 기타 18 null 120  끝", plans().get(0));
        longer();
        assertNull(drop(16, new ArrayList<>(), () -> {
            a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
            return true;
        }));
        assertEquals(List.of("스터디 기타 18 17:00 60 "), plans());
    }

    /** A가 one을 한 뒤 B가 day 일 15시에 놓은 글, 물음, 알림 수. 11-18 15:00에 "스터디"가 있다. */
    private List<Object> dropAfter(Task first, Runnable one, int day) throws IOException {
        List<String> asked = new ArrayList<>();
        int[] heard = {0};
        start(0, first, task("스터디", d(18)).kind(Kind.FIXED).at("15:00").minutes(60).task());
        one.run();
        Task held = b.task("가");
        b.data.onChange(() -> heard[0]++);
        String text = drop(held, day, 15, asked, () -> false, () -> EditScope.ONLY_THIS);
        return Arrays.asList(text, asked, heard[0]);
    }

    /** 놓기 전에 새로 읽는다: 없어진 겹침, 지운 일과 끝낸 일의 겹침은 묻지 않고, 기간을 끈 일은 놓인다. 지운 일은 지난 날에 놓아도 글이 없다. */
    @Test
    void E_TWO_16_dropReadsFirst() throws IOException {
        Runnable delete = () -> a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        Runnable done = () -> a.reward.complete(a.task("가"));
        assertEquals(Arrays.asList("11/18 15:00~15:30에 놓았어요", List.of(), 2),
                dropAfter(plan().task(), () -> a.tasks.delete(a.task("스터디"), DeleteScope.ONLY_THIS), 18));
        assertEquals(Arrays.asList(null, List.of(), 1), dropAfter(plan().task(), delete, 18));
        assertEquals(Arrays.asList(null, List.of(), 1), dropAfter(plan().task(), done, 18));
        assertEquals(Arrays.asList(null, List.of(), 1), dropAfter(plan().task(), delete, 15));
        assertEquals(Arrays.asList("지난 날에는 놓을 수 없어요", List.of(), 1), dropAfter(plan().task(), done, 15));
        Tasks.Spec period = task("가", d(20)).period(d(20), d(22));
        assertEquals(Arrays.asList("11/19 15:00~15:30에 놓았어요", List.of(), 2),
                dropAfter(period.task(), () -> window(a, period, task("가", d(20))), 19));
    }

    /** 시각 없는 매일 사본 셋(11-18부터). B가 둘째를 11-19 20:00에 놓아 범위를 묻는 사이 A가 one을 하고 B가 scope를 고른다. */
    private String dropSecond(Runnable one, EditScope scope) throws IOException {
        start(0, untimed(18).task(), untimed(19).id("가19").task(), untimed(20).id("가20").task());
        return drop(b.task("가19"), 19, 20, new ArrayList<>(), () -> true, () -> {
            one.run();
            return scope;
        });
    }

    private static Tasks.Spec untimed(int day) {
        return task("가", d(day)).seq(day).series("S", Repeat.DAILY);
    }

    @Test
    void T_TWO_35_dropAllAfterLeavesDeleted() throws IOException {
        Runnable delete = () -> a.tasks.delete(a.task("가19"), DeleteScope.ONLY_THIS);
        assertEquals("11/20 20:00~20:30에 놓았어요", dropSecond(delete, EditScope.THIS_AND_AFTER));
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 20 20:00 30 "), plans());
        b.tasks.undoPlace();
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 20 null 30 "), plans());
        assertNull(dropSecond(delete, EditScope.ONLY_THIS));
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 20 null 30 "), plans());
    }

    @Test
    void T_TWO_36_dropAllAfterLeavesDone() throws IOException {
        assertEquals("11/20 20:00~20:30에 놓았어요", dropSecond(() -> a.reward.complete(a.task("가19")), EditScope.THIS_AND_AFTER));
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 19 null 30  끝", "가 기타 20 20:00 30 "), plans());
        b.tasks.undoPlace();
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 19 null 30  끝", "가 기타 20 null 30 "), plans());
    }

    /** 범위를 묻는 사이 끝나 놓이지 않은 날은 되돌리기가 건드리지 않는다. */
    @Test
    void E_TWO_17_undoLeavesUnplaced() throws IOException {
        dropSecond(() -> a.reward.complete(a.task("가19")), EditScope.THIS_AND_AFTER);
        a.reward.uncomplete(a.task("가19"));
        a.tasks.placeAt(a.task("가19"), d(19), 15 * 60, o -> true, () -> EditScope.ONLY_THIS);
        b.tasks.undoPlace();
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 19 15:00 30 ", "가 기타 20 null 30 "), plans());
    }

    /** A가 "가"를 11-18 15:00에 놓고 B가 one을 한 뒤 A가 되돌린 글. */
    private String undoAfter(Runnable one) throws IOException {
        start(0, plan().task());
        a.tasks.placeAt(a.task("가"), d(18), 900, o -> true, () -> null);
        one.run();
        return a.tasks.undoPlace().text();
    }

    @Test
    void T_TWO_31_undoKeepsOtherTime() throws IOException {
        assertEquals("그 사이 다른 창에서 16:00으로 바꿔서 되돌리지 않았어요", undoAfter(() -> window(b, plan().at("15:00"), plan().at("16:00"))));
        assertEquals(List.of("가 기타 18 16:00 30 "), plans());
        assertNull(undoAfter(() -> window(b, plan().at("15:00"), plan().at("15:00").minutes(45))));
        assertEquals(List.of("가 기타 18 null 45 "), plans());
    }

    /** 다른 앱이 끝냈거나 지웠거나 날짜만 옮긴 일은 그대로 두고 그것을 알린다(S369, S370, S371). */
    @Test
    void T_TWO_94_undoTellsDoneDeletedMoved() throws IOException {
        assertEquals("그 사이 다른 창에서 끝내서 되돌리지 않았어요", undoAfter(() -> b.reward.complete(b.task("가"))));
        assertEquals(List.of("가 기타 18 15:00 30  끝"), plans());
        assertEquals("그 사이 다른 창에서 지워서 되돌리지 않았어요", undoAfter(() -> b.tasks.delete(b.task("가"), DeleteScope.ONLY_THIS)));
        assertEquals(List.of(), plans());
        assertEquals("그 사이 다른 창에서 11월 19일로 바꿔서 되돌리지 않았어요",
                undoAfter(() -> window(b, plan().at("15:00"), task("가", d(19)).at("15:00"))));
        assertEquals(List.of("가 기타 19 15:00 30 "), plans());
    }

    /** 다음 날 시각으로 바꾼 것도 시각을 바꾼 것이다. */
    @Test
    void E_TWO_18_undoLeavesNextDayTime() throws IOException {
        assertEquals("그 사이 다른 창에서 00:30(다음 날)로 바꿔서 되돌리지 않았어요",
                undoAfter(() -> window(b, plan().at("15:00"), plan().at("00:30").nextDay())));
        start(0, plan().task());
        a.tasks.placeAt(a.task("가"), d(18), 1470, o -> true, () -> null);
        assertTrue(window(b, plan().at("00:30").nextDay(), plan().at("00:30")));
        assertEquals("그 사이 다른 창에서 00:30으로 바꿔서 되돌리지 않았어요", a.tasks.undoPlace().text());
    }

    /** 다른 앱이 날짜와 시각을 함께 바꿨으면 시각을 알린다. 시각을 뺐으면 글이 없다(S372). */
    @Test
    void E_TWO_18_undoLeavesMovedTime() throws IOException {
        assertEquals("그 사이 다른 창에서 16:00으로 바꿔서 되돌리지 않았어요",
                undoAfter(() -> window(b, plan().at("15:00"), task("가", d(19)).at("16:00"))));
        assertNull(undoAfter(() -> window(b, plan().at("15:00"), task("가", d(19)))));
        assertEquals(List.of("가 기타 19 null 30 "), plans());
    }

    /** 다른 앱이 날을 옮긴 뒤 이 앱이 끝내거나 지우거나 옮겼으면 다른 창이 했다고 하지 않는다. */
    @Test
    void E_TWO_23_undoOwnAfterOther() throws IOException {
        Runnable move = () -> window(b, plan().at("15:00"), task("가", d(19)).at("15:00"));
        assertNull(undoAfter(() -> { move.run(); a.reward.complete(a.task("가")); }));
        assertNull(undoAfter(() -> { move.run(); a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS); }));
        assertNull(undoAfter(() -> { move.run(); window(a, task("가", d(19)).at("15:00"), task("가", d(20)).at("15:00")); }));
    }

    /** 반복 둘을 A가 20:00에 놓고 B가 하나씩 한 뒤 A가 되돌린 글. */
    private String undoBoth(String first, Consumer<Task> second) throws IOException {
        start(0, untimed(18).id("가18").task(), untimed(19).id("가19").task());
        a.tasks.placeAt(a.task("가18"), d(18), 1200, o -> true, () -> EditScope.THIS_AND_AFTER);
        if (first != null) {
            assertTrue(move(b, 18, first));
        }
        second.accept(b.task("가19"));
        return a.tasks.undoPlace().text();
    }

    private static boolean move(Run r, int day, String at) {
        return save(r, r.task("가" + day), task("가", d(day)).at("20:00"), task("가", d(day)).at(at), true, EditScope.ONLY_THIS);
    }

    /** 반복의 놓은 날을 다른 앱이 모두 한 시각으로 바꾸면 그 시각을 알린다(S373). */
    @Test
    void T_TWO_95_undoTellsAll() throws IOException {
        assertEquals("그 사이 다른 창에서 21:00으로 바꿔서 되돌리지 않았어요", undoBoth("21:00", t -> move(b, 19, "21:00")));
        assertEquals(List.of("가 기타 18 21:00 30 ", "가 기타 19 21:00 30 "), plans());
    }

    /** 다른 앱이 저마다 다르게 했거나 이 앱이 바꾼 날이 섞이면 글이 없고(정하지 않음) 남은 것이 지운 날뿐이어도 없다(S374). */
    @Test
    void E_TWO_18_undoLeavesMixed() throws IOException {
        assertNull(undoBoth("21:00", t -> move(b, 19, "22:00")));
        assertNull(undoBoth("21:00", t -> move(a, 19, "21:00")));
        assertNull(undoBoth(null, t -> List.of(18, 19).forEach(i -> save(b, b.task("가" + i), task("가", d(i)).at("20:00"),
                task("가", d(21)).at("20:00"), false, EditScope.ONLY_THIS))));
        assertEquals(List.of("가 기타 21 20:00 30 ", "가 기타 21 20:00 30 "), plans());
        assertNull(undoBoth("21:00", b.reward::complete));
        assertNull(undoBoth("21:00", t -> b.tasks.delete(t, DeleteScope.ONLY_THIS)));
        assertNull(undoBoth(null, t -> b.tasks.delete(t, DeleteScope.ONLY_THIS)));
        assertNull(undoBoth(null, t -> b.tasks.delete(b.task("가18"), DeleteScope.THIS_AND_AFTER)));
        assertNull(undoBoth(null, t -> List.of("가18", "가19").forEach(i -> b.reward.complete(b.task(i)))));
    }

    /** 이 앱이 옮긴 날을 다른 앱이 놓은 자리로 돌리고 늘려 04:00을 넘으면 다른 창이 바꾼 날이 아니라 바꾼 날이라고 알린다. */
    @Test
    void E_TWO_18_undoLateAfterMovedBack() throws IOException {
        start(0, untimed(18).id("가18").task(), untimed(19).id("가19").at("22:00").task());
        a.tasks.placeAt(a.task("가18"), d(18), 840, o -> true, () -> EditScope.THIS_AND_AFTER);
        Tasks.Spec own = task("가", d(19)).at("15:00");
        assertTrue(save(a, a.task("가19"), task("가", d(19)).at("14:00"), own, true, EditScope.ONLY_THIS));
        assertTrue(save(b, b.task("가19"), own, task("가", d(19)).at("14:00").minutes(480), true, EditScope.ONLY_THIS));
        assertEquals("바꾼 날은 그대로 두고 되돌렸어요", a.tasks.undoPlace().text());
        assertEquals(List.of("가 기타 18 null 30 ", "가 기타 19 14:00 480 "), plans());
    }

    @Test
    void T_TWO_32_undoLeavesOtherDay() throws IOException {
        List<String> texts = new ArrayList<>();
        for (boolean mine : new boolean[] {false, true}) {
            start(0, untimed(18).id("가18").task(), untimed(19).id("가19").task(), untimed(20).id("가20").task());
            a.tasks.placeAt(a.task("가18"), d(18), 1200, o -> true, () -> EditScope.THIS_AND_AFTER);
            save(b, b.task("가19"), task("가", d(19)).at("20:00"), task("가", d(19)).at("21:00"), true, EditScope.ONLY_THIS);
            if (mine) {
                save(a, a.task("가20"), task("가", d(20)).at("20:00"), task("가", d(20)).at("22:00"), true, EditScope.ONLY_THIS);
            }
            texts.add(a.tasks.undoPlace().text());
            assertEquals(List.of("가 기타 18 null 30 ", "가 기타 19 21:00 30 ", "가 기타 20 " + (mine ? "22:00" : null) + " 30 "), plans());
        }
        assertEquals(List.of("다른 창에서 바꾼 날은 그대로 두고 되돌렸어요", "바꾼 날은 그대로 두고 되돌렸어요"), texts);
    }

    /** 가 120분, 나 60분, 다 30분이 11-18에 시각 없이 있고 B가 자동 배치 창의 안을 잡는다. */
    private Placement plan3() throws IOException {
        start(0, task("가", d(18)).minutes(120).task(), task("나", d(18)).minutes(60).task(), task("다", d(18)).task());
        return AutoPlacer.place(b.data.getBook(), d(16), b.data.now());
    }

    /** 안을 "가 18 09:00"처럼. 안이 없으면 null. */
    private static List<String> text(Placement p) {
        return p == null ? null : p.placed().stream().map(x -> x.task().getTitle() + " " + x.day().getDayOfMonth() + " " + x.start()).toList();
    }

    /** 새로 읽은 시각 있는 일의 제목과 시작. */
    private List<String> timed() throws IOException {
        return new Run().data.getBook().getTasks().stream().filter(Task::timed).map(t -> t.getTitle() + " " + t.getStartTime()).sorted().toList();
    }

    @Test
    void T_TWO_33_staleTable() throws IOException {
        Placement p = plan3();
        assertEquals(List.of("가 18 09:00", "나 18 11:00", "다 18 12:00"), text(p));
        a.tasks.delete(a.task("나"), DeleteScope.ONLY_THIS);
        assertTrue(a.tasks.add(task("회의", d(18)).kind(Kind.FIXED).at("12:00").minutes(60).draft(), o -> true).done());
        TaskController.Applied first = b.tasks.applyPlacement(p);
        assertEquals(List.of(List.of("가 18 09:00", "다 18 11:00"), List.of("회의 12:00")), List.of(text(first.next()), timed()));
        assertTrue(b.tasks.applyPlacement(first.next()).saved());
        assertEquals(List.of("가 09:00", "다 11:00", "회의 12:00"), timed());
    }

    /** B가 p를 적용하면 첫 확인을 마치고 저장의 잠금을 잡기 바로 앞에 A가 other를 한다. */
    private TaskController.Applied applyWith(Placement p, Runnable other) {
        DataStore late = new DataStore() {
            @Override
            public LoadResult load() {
                return b.store.load();
            }

            @Override
            public boolean refresh(AppData data) {
                return b.store.refresh(data);
            }

            @Override
            public void change(AppData data, Runnable edit) throws IOException {
                other.run();
                b.store.change(data, edit);
            }

            @Override
            public void save(AppData data) throws IOException {
                b.store.save(data);
            }
        };
        return new TaskController(b.data, new AppController(b.data, late, errors::add)).applyPlacement(p);
    }

    /** 첫 확인과 저장 사이에 다른 앱이 바꿔도 저장하지 않고 다시 계산한다(D-139). 겹치는 일을 넣거나 지우거나 모두 지운 때. */
    @Test
    void T_TWO_44_changedBeforeLock() throws IOException {
        TaskController.Applied done = applyWith(plan3(), () -> assertTrue(
                a.tasks.add(task("회의", d(18)).kind(Kind.FIXED).at("12:00").minutes(60).draft(), o -> true).done()));
        assertEquals(Arrays.asList(false, List.of("가 18 09:00", "나 18 11:00", "다 18 13:00"), List.of("회의 12:00")),
                Arrays.asList(done.saved(), text(done.next()), timed()));
        done = applyWith(plan3(), () -> a.tasks.delete(a.task("나"), DeleteScope.ONLY_THIS));
        assertEquals(Arrays.asList(false, List.of("가 18 09:00", "다 18 11:00"), List.of()), Arrays.asList(done.saved(), text(done.next()), timed()));
        done = applyWith(plan3(), () -> List.of("가", "나", "다").forEach(id -> a.tasks.delete(a.task(id), DeleteScope.ONLY_THIS)));
        assertEquals(Arrays.asList(false, null, Set.of(Gone.DELETED)), Arrays.asList(done.saved(), done.next(), done.gone()));
    }

    /** 적용은 먼저 새로 읽는다. 다른 앱이 바꾼 뒤 쓰기 잠금이 잡혀 있어도 저장 실패 없이 새 표다(D-139). */
    @Test
    void T_TWO_45_readsBeforeSaving() throws Exception {
        Placement p = plan3();
        a.tasks.delete(a.task("나"), DeleteScope.ONLY_THIS);
        b.store.waitMillis = 50;
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            assertEquals(List.of("가 18 09:00", "다 18 11:00"), text(b.tasks.applyPlacement(p).next()));
        }
    }

    /** 다음 주를 보던 창은 다음 주로 다시 계산한다. 이번 주의 일은 새 표에 없다. */
    @Test
    void T_TWO_46_nextWeekStays() throws IOException {
        start(0, task("이번", d(18)).task(), task("가", d(25)).task(), task("나", d(25)).seq(2).task());
        Placement p = AutoPlacer.place(b.data.getBook(), d(23), b.data.now());
        assertEquals(List.of("가 25 09:00", "나 25 09:30"), text(p));
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        Placement next = b.tasks.applyPlacement(p).next();
        assertEquals(List.of(List.of("나 25 09:00"), d(23)), List.of(text(next), next.weekStart()));
    }

    /** 논문은 11-17과 11-18에 자리가 없어 11-19에 놓인다. 다른 앱이 마감을 11-18로 줄이면 저장하지 않고 놓지 못한 일이 된다. */
    @Test
    void T_TWO_47_dueBeforePlacedDay() throws IOException {
        start(0, task("논문", d(17)).period(d(17), d(21)).minutes(600).task(), task("막1", d(17)).kind(Kind.FIXED).at("09:00").minutes(720).task(),
                task("막2", d(18)).kind(Kind.FIXED).at("09:00").minutes(720).task());
        Placement p = AutoPlacer.place(b.data.getBook(), d(16), b.data.now());
        assertEquals(List.of("논문 19 09:00"), text(p));
        assertTrue(save(a, a.task("논문"), task("논문", d(17)).period(d(17), d(21)).minutes(600),
                task("논문", d(17)).period(d(17), d(18)).minutes(600), false, EditScope.ONLY_THIS));
        TaskController.Applied done = b.tasks.applyPlacement(p);
        assertEquals(List.of(false, List.of(), 1, List.of("막1 09:00", "막2 09:00")),
                List.of(done.saved(), text(done.next()), done.next().unplaced().size(), timed()));
    }

    /** 기간의 시작 날짜만 바뀌고 놓을 날은 그대로인 때도 표를 다시 보이고, 다시 적용하면 들어간다. */
    @Test
    void T_TWO_48_startDayOnly() throws IOException {
        Tasks.Spec opened = task("논문", d(14)).period(d(14), d(20));
        start(0, opened.task());
        Placement p = AutoPlacer.place(b.data.getBook(), d(16), b.data.now());
        assertEquals(List.of("논문 16 10:00"), text(p));
        assertTrue(save(a, a.task("논문"), opened, task("논문", d(15)).period(d(15), d(20)), false, EditScope.ONLY_THIS));
        TaskController.Applied done = b.tasks.applyPlacement(p);
        assertEquals(List.of(false, List.of("논문 16 10:00"), List.of()), List.of(done.saved(), text(done.next()), timed()));
        assertTrue(b.tasks.applyPlacement(done.next()).saved());
        assertEquals(List.of("논문 10:00"), timed());
    }

    /** 걸리는 시간이 바뀌면 다시 계산하고(T-TWO-34), 제목만 바뀌거나 새 일이 생기면 그대로 넣는다(T-TWO-37, 38). */
    @Test
    void T_TWO_34_37_38_whatCounts() throws IOException {
        Placement p = plan3();
        assertTrue(save(a, a.task("나"), task("나", d(18)).minutes(60), task("나", d(18)).minutes(120), false, EditScope.ONLY_THIS));
        assertEquals(List.of("가 18 09:00", "나 18 11:00", "다 18 13:00"), text(b.tasks.applyPlacement(p).next()));
        assertEquals(List.of(), timed());
        p = plan3();
        assertTrue(save(a, a.task("나"), task("나", d(18)).minutes(60), task("나2", d(18)).minutes(60), false, EditScope.ONLY_THIS));
        assertTrue(a.tasks.add(task("라", d(18)).draft(), o -> true).done());
        assertTrue(b.tasks.applyPlacement(p).saved());
        assertEquals(List.of("가 09:00", "나2 11:00", "다 12:00"), timed());
    }

    /** A가 "가", "나", "다"에 차례로 한 것(지움, 끝냄, 시각, 날짜, 둘이면 시각을 정하고 끝냄) 뒤에 B가 적용해 닫힌 까닭. 저장이 없다. */
    private Set<Gone> gone(String did) throws IOException {
        Placement p = plan3();
        for (int i = 0; i < 3; i++) {
            String id = List.of("가", "나", "다").get(i);
            int minutes = p.placed().get(i).was().minutes();
            switch (did.charAt(i)) {
                case '지' -> a.tasks.delete(a.task(id), DeleteScope.ONLY_THIS);
                case '끝' -> a.reward.complete(a.task(id));
                case '날' -> assertTrue(save(a, a.task(id), task(id, d(18)).minutes(minutes), task(id, d(25)).minutes(minutes), false, EditScope.ONLY_THIS));
                default -> {
                    assertTrue(save(a, a.task(id), task(id, d(18)).minutes(minutes), task(id, d(18)).minutes(minutes).at("2" + i + ":00"), true,
                            EditScope.ONLY_THIS));
                    if (did.charAt(i) == '둘') {
                        a.reward.complete(a.task(id));
                    }
                }
            }
        }
        List<String> before = timed();
        TaskController.Applied done = b.tasks.applyPlacement(p);
        assertEquals(Arrays.asList(false, null, before), Arrays.asList(done.saved(), done.next(), timed()));
        return done.gone();
    }

    @Test
    void T_TWO_39_nothingLeft() throws IOException {
        assertEquals(List.of(Set.of(Gone.DELETED), Set.of(Gone.DONE), Set.of(Gone.TIMED), Set.of(Gone.DELETED, Gone.DONE, Gone.TIMED),
                Set.of(Gone.DELETED, Gone.DONE)), List.of(gone("지지지"), gone("끝끝끝"), gone("시시시"), gone("지끝시"), gone("지끝끝")));
    }

    /** 앱 둘이 실제로 바꾼 까닭의 글(D-150). 일의 차례가 바뀌어도 글의 차례는 같다. */
    @Test
    void T_TWO_92_goneText() throws IOException {
        Map<String, String> want = new LinkedHashMap<>();
        want.put("지지지", "지워서");
        want.put("끝끝끝", "끝내서");
        want.put("둘둘둘", "끝내서");
        want.put("시시시", "시각을 정해서");
        want.put("날날날", "날짜를 바꿔서");
        want.put("끝지끝", "지우거나 끝내서");
        want.put("시지시", "지우거나 시각을 정해서");
        want.put("날지지", "지우거나 날짜를 바꿔서");
        want.put("시시끝", "끝내거나 시각을 정해서");
        want.put("날끝날", "끝내거나 날짜를 바꿔서");
        want.put("날시시", "시각을 정하거나 날짜를 바꿔서");
        List.of("지끝시", "지끝날", "지시날", "끝시날").forEach(did -> want.put(did, "바뀌어"));
        Map<String, String> got = new LinkedHashMap<>();
        for (String did : want.keySet()) {
            got.put(did, AutoPlacer.goneText(gone(did)));
        }
        want.replaceAll((did, why) -> "다른 창에서 " + why + " 놓을 할 일이 없어요");
        assertEquals(want, got);
    }

    /** 기간을 이 주 뒤로 옮긴 까닭(S376). 놓지 못한 일도 센다. */
    @Test
    void T_TWO_42_movedAway() throws IOException {
        start(0, task("논문", d(17)).period(d(17), d(20)).task(), task("큰일", d(18)).minutes(720).task(), task("큰일2", d(18)).minutes(720).task());
        Placement p = AutoPlacer.place(b.data.getBook(), d(16), b.data.now());
        assertEquals(1, p.unplaced().size());
        assertTrue(save(a, a.task("논문"), task("논문", d(17)).period(d(17), d(20)), task("논문", d(25)).period(d(25), d(30)), false, EditScope.ONLY_THIS));
        a.tasks.delete(a.task("큰일"), DeleteScope.ONLY_THIS);
        a.reward.complete(a.task("큰일2"));
        assertEquals(Set.of(Gone.MOVED, Gone.DELETED, Gone.DONE), b.tasks.applyPlacement(p).gone());
    }

    @Test
    void T_TWO_11_wearOfBoth() throws IOException {
        AppData first = Apps.data(NOW);
        first.pet(PetKind.CAT).setExp(1600);
        start(first);
        Map<Slot, WearId> worn = Map.of(Slot.NECK, WearId.BASIC_NECKLACE);
        a.pets.applyWear(PetKind.CAT, worn, Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.HAT, WearId.CROWN), PetEvents.WearVia.APPLY_BUTTON);
        b.pets.applyWear(PetKind.CAT, worn, Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.ACCESSORY, WearId.GLASSES), PetEvents.WearVia.APPLY_BUTTON);
        assertEquals(Map.of(Slot.NECK, WearId.BASIC_NECKLACE, Slot.ACCESSORY, WearId.GLASSES, Slot.HAT, WearId.CROWN),
                new Run().data.pet(PetKind.CAT).getWear());
    }

    /** A가 체크를 취소해 레벨이 3에서 2로 내려가면 B가 입혀 보던 리본 목걸이는 들어가지 않는다(S306). */
    @Test
    void T_TWO_24_lockedWearKeepsSaved() throws IOException {
        AppData first = Apps.data(NOW, todo("가"));
        first.pet(PetKind.CAT).setExp(120);
        start(first);
        a.reward.complete(a.task("가"));
        b = new Run();
        a.reward.uncomplete(a.task("가"));
        Map<Slot, WearId> worn = Map.of(Slot.NECK, WearId.BASIC_NECKLACE);
        b.pets.applyWear(PetKind.CAT, worn, Map.of(Slot.NECK, WearId.RIBBON_NECKLACE), PetEvents.WearVia.APPLY_BUTTON);
        assertEquals(worn, new Run().data.pet(PetKind.CAT).getWear());
    }

    @Test
    void T_TWO_8_attendOnce() throws IOException {
        start(0);
        a.reward.attend();
        b.reward.attend();
        assertEquals("20P 0 0 []", saved());
    }

    /** 창을 함께 연 할 일. 11-18, 시각 없음, 30분. */
    private static Tasks.Spec plan() {
        return task("가", d(18));
    }

    /** opened로 연 창에서 wrote를 써 저장한다. 고른 범위는 scope이고 timeOnly면 시각 고치기 창이다. */
    private static boolean save(Run r, Task held, Tasks.Spec opened, Tasks.Spec wrote, boolean timeOnly, EditScope scope) {
        return r.tasks.update(held, draft(opened, timeOnly), draft(wrote, timeOnly), o -> true, () -> scope).done();
    }

    private static boolean window(Run r, Tasks.Spec opened, Tasks.Spec wrote) {
        return save(r, r.task("가"), opened, wrote, false, EditScope.ONLY_THIS);
    }

    private static boolean editor(Run r, Tasks.Spec opened, Tasks.Spec wrote) {
        return save(r, r.task("가"), opened, wrote, true, EditScope.ONLY_THIS);
    }

    private static TaskDraft draft(Tasks.Spec spec, boolean timeOnly) {
        TaskDraft v = TaskDraft.of(spec.task(), d(16));
        return !timeOnly ? v : new TaskDraft(v.kind(), v.title(), v.category(), v.date(), null, v.startTime(), v.durationMinutes(),
                v.memo(), null, null, v.nextDay(), null, null, true, true);
    }

    /** 새로 읽은 일의 제목, 유형, 날짜, 시작, 걸리는 시간, 메모, 마감, 끝냄. */
    private List<String> plans() {
        return new Run().data.getBook().getTasks().stream().map(t -> t.getTitle() + " " + t.getCategory().label() + " "
                + t.getDate().getDayOfMonth() + " " + t.getStartTime() + " " + t.getDurationMinutes() + " " + t.getMemo()
                + (t.period() ? "~" + t.getDueDate().getDayOfMonth() : "") + (t.isDone() ? " 끝" : "")).toList();
    }

    @Test
    void T_TWO_14_differentFieldsBothStay() throws IOException {
        start(0, plan().task());
        window(a, plan(), task("보고서", d(20)).at("10:00"));
        window(b, plan(), plan().category(Category.STUDY).memo("초안"));
        assertEquals(List.of("보고서 학업 20 10:00 30 초안"), plans());
        window(a, task("보고서", d(20)).at("10:00"), task("A", d(20)).at("10:00"));
        window(b, task("보고서", d(20)).at("10:00"), task("B", d(20)).at("10:00"));
        assertEquals(List.of("B 학업 20 10:00 30 초안"), plans());
    }

    @Test
    void T_TWO_15_dialogAndTimeEditor() throws IOException {
        start(0, plan().task());
        window(a, plan(), task("보고서", d(20)).minutes(60));
        editor(b, plan(), plan().at("10:00"));
        assertEquals(List.of("보고서 기타 20 10:00 60 "), plans());
    }

    @Test
    void T_TWO_16_timeOntoNewPeriod() throws IOException {
        start(0, plan().task());
        window(a, plan(), plan().period(d(18), d(22)));
        editor(b, plan(), plan().at("16:00"));
        assertEquals(List.of("가 기타 18 16:00 30 ~22"), plans());
    }

    @Test
    void T_TWO_22_periodOffFollowsTime() throws IOException {
        Tasks.Spec period = plan().period(d(18), d(22));
        start(0, period.task());
        save(a, a.task("가"), period, plan().at("16:00"), true, EditScope.ONLY_THIS);
        window(b, period, plan());
        assertEquals(List.of("가 기타 18 16:00 30 "), plans());
    }

    @Test
    void T_TWO_17_timeEditorKeepsDeletedAndDone() throws IOException {
        start(0, plan().task(), task("나", d(18)).task());
        Task held = b.task("가");
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        a.reward.complete(a.task("나"));
        assertTrue(save(b, held, plan(), plan().at("16:00"), true, EditScope.ONLY_THIS));
        assertTrue(save(b, b.task("나"), task("나", d(18)), task("나", d(18)).at("16:00"), true, EditScope.ONLY_THIS));
        assertEquals(List.of("나 기타 18 null 30  끝"), plans());
    }

    /** 끝내고 지운 일의 보상 기록은 시각 고치기 창의 저장과 시각 빼기에 그대로다. */
    @Test
    void E_TWO_5_deletedRecordStays() throws IOException {
        Tasks.Spec at = plan().at("10:00");
        start(0, at.task());
        Task held = b.task("가");
        a.reward.complete(a.task("가"));
        b.reward.attend();
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        save(b, held, at, plan().at("16:00"), true, EditScope.ONLY_THIS);
        assertFalse(b.tasks.clearTime(held, EditScope.ONLY_THIS).failed());
        assertEquals(LocalTime.of(10, 0), new Run().data.getBook().getDeletedRewarded().get(0).getStartTime());
        assertEquals(List.of(), plans());
    }

    @Test
    void T_TWO_23_clearTimeKeepsDone() throws IOException {
        daily();
        a.reward.complete(a.task("가"));
        assertFalse(b.tasks.clearTime(b.task("가"), EditScope.THIS_AND_AFTER).failed());
        assertEquals(List.of("가 기타 18 19:00 30  끝", "가 기타 19 null 30 ", "가 기타 20 null 30 "), plans());
    }

    @Test
    void T_TWO_18_unstorableIsNotSaved() throws IOException {
        Tasks.Spec night = plan().at("20:00").minutes(60);
        Tasks.Spec wrote = plan().at("22:00").minutes(60);
        for (boolean timeOnly : new boolean[] {false, true}) {
            start(0, night.task());
            window(a, night, task("보고서", d(18)).at("20:00").minutes(480));
            assertFalse(b.tasks.update(b.task("가"), draft(night, timeOnly), draft(wrote, timeOnly), o -> fail(), () -> fail()).done());
            TaskDraft shown = b.tasks.blocked(b.task("가"), draft(night, timeOnly), draft(wrote, timeOnly));
            assertEquals(List.of(LocalTime.of(22, 0), 480), List.of(shown.startTime(), shown.durationMinutes()));
            assertEquals(List.of("보고서 기타 18 20:00 480 "), plans());
        }
    }

    @Test
    void T_TWO_51_dueBeforeStartIsNotSaved() throws IOException {
        start(0, plan().period(d(16), d(22)).task());
        window(a, plan().period(d(16), d(22)), plan().period(d(20), d(22)));
        assertFalse(window(b, plan().period(d(16), d(22)), plan().period(d(16), d(18))));
        assertEquals(List.of("가 기타 20 null 30 ~22"), plans());
    }

    @Test
    void T_TWO_52_unstorableWhileAsked() throws IOException {
        Tasks.Spec night = plan().at("20:00").minutes(60);
        Tasks.Spec study = task("스터디", d(18)).kind(Kind.FIXED).at("22:00").minutes(60);
        start(0, night.task(), study.task());
        List<String> asked = new ArrayList<>();
        assertFalse(b.tasks.update(b.task("가"), draft(night, false), draft(plan().at("22:00").minutes(60), false), o -> {
            asked.add(o.question());
            Tasks.Spec moved = task("스터디", d(18)).kind(Kind.FIXED).at("22:30").minutes(60); // 겹침도 바뀐다.
            assertTrue(save(a, a.task("스터디"), study, moved, false, EditScope.ONLY_THIS));
            return window(a, night, plan().at("20:00").minutes(480));
        }, () -> EditScope.ONLY_THIS).done());
        assertEquals(1, asked.size());
        assertFalse(b.tasks.update(b.task("가"), draft(night, false), draft(plan().at("22:00").minutes(60), false), o -> fail(), () -> fail()).done());
        assertEquals("가 기타 18 20:00 480 ", plans().get(0));
    }

    /** 끝낸 일에는 시각 고치기 창이 넣지 않으므로 막지 않는다(T-TWO-17). */
    @Test
    void E_TWO_22_doneIsNotBlocked() throws IOException {
        Tasks.Spec night = plan().at("20:00").minutes(60);
        start(0, night.task());
        window(a, night, plan().at("20:00").minutes(480));
        a.reward.complete(a.task("가"));
        assertTrue(editor(b, night, plan().at("22:00").minutes(60)));
        assertEquals(List.of("가 기타 18 20:00 480  끝"), plans());
    }

    /** A와 B가 at으로 연 수정 창에서 A가 one을, B가 two를 저장한다. 차례대로 덮은 칸마다 "칸 다른 앱의 제목 시작(다음 날) 길이 > 저장한 것"이다. */
    private List<String> covered(Tasks.Spec at, Tasks.Spec one, Tasks.Spec two) throws IOException {
        start(0, at.task());
        List<String> out = new ArrayList<>();
        a.tasks.setOnCovered(c -> out.add("A " + text(c)));
        b.tasks.setOnCovered(c -> out.add("B " + text(c)));
        window(a, at, one);
        window(b, at, two);
        return out;
    }

    private static String text(Covered c) {
        return c.id() + " " + c.columns() + " " + text(c.other()) + " > " + text(c.mine());
    }

    private static String text(TaskDraft t) {
        return t.title() + " " + t.startTime() + (t.nextDay() ? "(다음 날) " : " ") + t.durationMinutes();
    }

    @Test
    void T_TWO_49_coveredStart() throws IOException {
        assertEquals(List.of("B 가 [START] 가 15:00 30 > 가 16:00 30"), covered(plan().at("14:00"), plan().at("15:00"), plan().at("16:00")));
        assertEquals(List.of("가 기타 18 16:00 30 "), plans());
        assertEquals(List.of("B 가 [START] 가 00:30(다음 날) 30 > 가 16:00 30"),
                covered(plan().at("14:00"), plan().at("00:30").nextDay(), plan().at("16:00")));
        assertEquals(List.of("B 가 [START] 가 00:30 30 > 가 00:30(다음 날) 30"),
                covered(plan().at("14:00"), plan().at("00:30"), plan().at("00:30").nextDay()));
        // 유형, 날짜, 메모는 한쪽만 바꿨으면 덮지 않았다.
        Tasks.Spec[][] oneSide = {{plan().at("15:00").category(Category.STUDY), plan().at("16:00")}, {task("가", d(19)).at("15:00"), plan().at("16:00")},
                {plan().at("15:00").memo("A"), plan().at("16:00")}, {plan().at("15:00"), plan().at("16:00").category(Category.STUDY)},
                {plan().at("15:00"), task("가", d(19)).at("16:00")}, {plan().at("15:00"), plan().at("16:00").memo("B")}};
        for (Tasks.Spec[] s : oneSide) {
            assertEquals(List.of("B 가 [START] 가 15:00 30 > 가 16:00 30"), covered(plan().at("14:00"), s[0], s[1]), s[0].draft() + " " + s[1].draft());
        }
    }

    @Test
    void T_TWO_50_coveredMany() throws IOException {
        Tasks.Spec at = plan().at("14:00").minutes(60);
        // 저장한 값의 제목은 저장할 때처럼 앞뒤 빈칸을 뺀다.
        assertEquals(List.of("B 가 [TITLE, START] 2장 15:00 60 > 3장 16:00 60"),
                covered(at, task("2장", d(18)).at("15:00").minutes(60), task(" 3장 ", d(18)).at("16:00").minutes(60)));
        assertEquals(List.of("B 가 [START] 2장 15:00 60 > 2장 16:00 60"),
                covered(at, task("2장", d(18)).at("15:00").minutes(60), task("2장 ", d(18)).at("16:00").minutes(60)));
        assertEquals(List.of("B 가 [TITLE, START, MINUTES] 통계 과제 2장 15:00 90 > 통계 과제 3장 16:00 120"),
                covered(at, task("통계 과제 2장", d(18)).at("15:00").minutes(90), task("통계 과제 3장", d(18)).at("16:00").minutes(120)));
        assertEquals(List.of("통계 과제 3장 기타 18 16:00 120 "), plans());
        assertEquals(List.of("B 가 [START, MINUTES] 가 15:00 90 > 가 16:00 120"),
                covered(at, plan().at("15:00").minutes(90), plan().at("16:00").minutes(120)));
        assertEquals(List.of("B 가 [TITLE, MINUTES] 나 14:00 90 > 다 14:00 120"),
                covered(at, task("나", d(18)).at("14:00").minutes(90), task("다", d(18)).at("14:00").minutes(120)));
        assertEquals(List.of("B 가 [START] 나 15:00 60 > 나 16:00 120"),
                covered(at, task("나", d(18)).at("15:00").minutes(60), plan().at("16:00").minutes(120)));
        // 기간을 끄거나 켜며 시각도 정했다.
        assertEquals(List.of("B 가 [START] 가 15:00 30 > 가 16:00 30"),
                covered(plan().period(d(18), d(22)), plan().at("15:00"), plan().at("16:00")));
        assertEquals(List.of("B 가 [START] 가 15:00 30 > 가 16:00 30"),
                covered(plan().at("14:00"), plan().at("15:00").period(d(18), d(22)), plan().at("16:00")));
    }

    /** A나 B가 시각을 뺀 것도 덮는다(S423, S424). */
    @Test
    void T_TWO_100_coveredClear() throws IOException {
        Tasks.Spec at = plan().at("14:00");
        assertEquals(List.of("B 가 [START] 가 null 30 > 가 16:00 30"), covered(at, plan(), plan().at("16:00")));
        assertEquals(List.of("B 가 [START] 가 15:00 30 > 가 null 30"), covered(at, plan().at("15:00"), plan()));
        assertEquals(List.of("가 기타 18 null 30 "), plans());
        assertEquals(List.of(), covered(at, plan(), plan())); // 둘 다 뺐다.
        assertEquals(List.of("B 가 [START, MINUTES] 가 15:00 90 > 가 null 120"),
                covered(at, plan().at("15:00").minutes(90), plan().minutes(120)));
    }

    /** A가 시각을 건드리지 않았으면 B가 뺀 시각은 덮은 칸이 아니다(S548). */
    @Test
    void T_TWO_101_coveredBesideClear() throws IOException {
        assertEquals(List.of("B 가 [TITLE, MINUTES] 2장 14:00 90 > 3장 null 120"), covered(plan().at("14:00").minutes(60),
                task("2장", d(18)).at("14:00").minutes(90), task("3장", d(18)).minutes(120)));
        assertEquals(List.of("3장 기타 18 null 120 "), plans());
    }

    /** 시각이 아닌 한 칸이나 여러 칸(S420, S421, S544, S545, S425). */
    @Test
    void T_TWO_102_coveredColumns() throws IOException {
        Tasks.Spec at = plan().at("14:00");
        Object[][] ones = {{"TITLE", task("나", d(18)).at("14:00"), task("다", d(18)).at("14:00")},
                {"CATEGORY", plan().at("14:00").category(Category.PROJECT), plan().at("14:00").category(Category.STUDY)},
                {"DATE", task("가", d(19)).at("14:00"), task("가", d(20)).at("14:00")},
                {"MINUTES", plan().at("14:00").minutes(90), plan().at("14:00").minutes(120)},
                {"TITLE, CATEGORY, START, MINUTES", task("나", d(18)).category(Category.PROJECT).at("15:00").minutes(90),
                        task("다", d(18)).category(Category.STUDY).at("16:00").minutes(120)}};
        for (Object[] o : ones) {
            List<String> told = covered(at, (Tasks.Spec) o[1], (Tasks.Spec) o[2]);
            assertEquals(List.of("B 가 [" + o[0] + "]"), told.stream().map(s -> s.substring(0, s.indexOf(']') + 1)).toList());
        }
    }

    /** 마감 하나(S433)와 둘 다 켠 기간(S546, S556). 시작일은 다를 때만 덮은 칸이다. */
    @Test
    void T_TWO_103_coveredPeriod() throws IOException {
        Object[][] periods = {{"[DUE]", task("가", d(16)).period(d(16), d(22)), task("가", d(16)).period(d(16), d(24)), task("가", d(16)).period(d(16), d(26))},
                {"[DATE]", task("가", d(16)).period(d(16), d(22)), task("가", d(17)).period(d(17), d(22)), task("가", d(18)).period(d(18), d(22))},
                {"[DUE, MINUTES]", plan().at("14:00"), plan().period(d(18), d(22)).minutes(90), plan().period(d(18), d(25)).minutes(120)},
                {"[DATE, DUE, MINUTES]", plan().at("14:00"), task("가", d(19)).period(d(19), d(22)).minutes(90),
                        task("가", d(20)).period(d(20), d(25)).minutes(120)}};
        for (Object[] p : periods) {
            List<String> told = covered((Tasks.Spec) p[1], (Tasks.Spec) p[2], (Tasks.Spec) p[3]);
            assertEquals(List.of("B 가 " + p[0]), told.stream().map(s -> s.substring(0, s.indexOf(']') + 1)).toList());
        }
        assertEquals(List.of("가 기타 20 null 120 ~25"), plans());
    }

    /** 덮지 않았거나 알리기로 정하지 않은 저장(06 4번). 차례로 다른 칸, 같은 값, 한쪽만, 메모. */
    @Test
    void E_TWO_19_notCovered() throws IOException {
        Tasks.Spec at = plan().at("14:00");
        Tasks.Spec three = plan().at("15:00");
        Tasks.Spec four = plan().at("16:00");
        Tasks.Spec[][] saves = {{three, plan().at("14:00").minutes(90)}, {three, plan().at("15:00")}, {at, four}, {three, at},
                {plan().at("15:00").memo("A"), plan().at("16:00").memo("B")}};
        for (Tasks.Spec[] s : saves) {
            assertEquals(List.of(), covered(at, s[0], s[1]), s[0].draft() + " " + s[1].draft());
        }
        assertEquals(List.of(), covered(at, three, plan().period(d(18), d(22)))); // 기간을 켜 없어진 시각
        assertEquals(List.of(), covered(at, plan().period(d(18), d(22)), four));
        Tasks.Spec due = plan().period(d(18), d(22)); // 기간을 끈 쪽이 있다.
        assertEquals(List.of(), covered(due, task("가", d(17)).period(d(17), d(24)), task("가", d(20))));
        assertEquals(List.of(), covered(due, task("가", d(17)), task("가", d(20)).period(d(20), d(26))));
        Tasks.Spec night = plan().at("20:00").minutes(60); // 합친 값을 저장할 수 없음(#783)
        assertEquals(List.of(), covered(night, plan().at("21:00").minutes(420), plan().at("22:00").minutes(60)));
    }

    /** 이후 반복 모두로 덮으면 창을 연 그 일만 알린다(S428). */
    @Test
    void T_TWO_99_coveredAfter() throws IOException {
        List<String> told = new ArrayList<>();
        daily();
        b.tasks.setOnCovered(c -> told.add(text(c)));
        window(a, copy(18), copy(18).at("20:00"));
        save(b, b.task("가"), copy(18), copy(18).at("21:00"), false, EditScope.THIS_AND_AFTER);
        assertEquals(List.of("가 [START] 가 20:00 30 > 가 21:00 30"), told);
        assertEquals(List.of("21:00", "21:00", "21:00"), b.data.getBook().getTasks().stream().map(t -> t.getStartTime().toString()).toList());
    }

    /** 지운 일과 저장 실패는 알리지 않는다. */
    @Test
    void E_TWO_20_notTold() throws IOException {
        List<Covered> told = new ArrayList<>();
        Tasks.Spec at = plan().at("14:00");
        start(0, at.task());
        b.tasks.setOnCovered(told::add);
        Task held = b.task("가");
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        save(b, held, at, plan().at("16:00"), false, EditScope.ONLY_THIS);
        assertEquals(List.of("가 기타 18 16:00 30 "), plans());
        start(0, at.task());
        window(a, at, plan().at("15:00"));
        b.store.refresh(b.data);
        TaskController failing = new TaskController(b.data, new AppController(b.data, new DataStore() {
            @Override
            public LoadResult load() {
                return b.store.load();
            }

            @Override
            public void save(AppData data) throws IOException {
                throw new IOException("저장 실패");
            }
        }, errors::add));
        failing.setOnCovered(told::add);
        assertFalse(failing.update(b.task("가"), draft(at, false), draft(plan().at("16:00"), false), o -> true, () -> EditScope.ONLY_THIS).done());
        assertEquals(List.of("일정 수정 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        errors.clear();
        assertEquals(List.of(), told);
    }

    /** 매일 19:00인 사본 셋. id는 "가", "가19", "가20"이다. */
    private void daily() throws IOException {
        start(0, copy(18).id("가").task(), copy(19).id("가19").task(), copy(20).id("가20").task());
    }

    private static Tasks.Spec copy(int day) {
        return task("가", d(day)).seq(day).at("19:00").series("S", Repeat.DAILY);
    }

    @Test
    void T_TWO_19_allAfterTakesBoth() throws IOException {
        daily();
        window(a, copy(18), copy(18).memo("초안"));
        save(b, b.task("가"), copy(18), copy(18).at("20:00"), false, EditScope.THIS_AND_AFTER);
        assertEquals(List.of("가 기타 18 20:00 30 초안", "가 기타 19 20:00 30 초안", "가 기타 20 20:00 30 초안"), plans());
    }

    /** 다른 앱이 시각을 같게 둔 채 걸리는 시간을 저장해도 04:00의 "밤 4시"는 다음 날로 옮긴다(D-98). */
    @Test
    void E_TWO_6_nightMovesSameTime() throws IOException {
        start(0, copy(18).at("04:00").id("가").task(), copy(19).at("04:00").id("가19").task());
        window(a, copy(18).at("04:00"), copy(18).at("04:00").minutes(60));
        save(b, b.task("가"), copy(18).at("04:00"), copy(19).at("04:00"), true, EditScope.THIS_AND_AFTER);
        assertEquals(List.of("가 기타 19 04:00 60 ", "가 기타 20 04:00 60 "), plans());
    }

    @Test
    void T_TWO_20_periodAndTimeTogether() throws IOException {
        Tasks.Spec period = plan().period(d(18), d(22));
        Tasks.Spec at = plan().at("16:00");
        start(0, plan().task());
        window(a, plan(), period);
        window(b, plan(), at);
        assertEquals(List.of("가 기타 18 16:00 30 ~22"), plans());
        start(0, plan().task());
        window(a, plan(), at);
        window(b, plan(), period);
        assertEquals(List.of("가 기타 18 16:00 30 ~22"), plans());
        start(0, plan().task());
        window(a, plan(), task("가", d(20)).period(d(20), d(22)));
        window(b, plan(), at);
        assertEquals(List.of("가 기타 20 null 30 ~22"), plans());
    }

    @Test
    void T_TWO_21_allAfterLeavesDeletedAndDone() throws IOException {
        daily();
        Task held = b.task("가");
        a.tasks.delete(a.task("가"), DeleteScope.ONLY_THIS);
        save(b, held, copy(18), copy(18).at("20:00"), true, EditScope.THIS_AND_AFTER);
        assertEquals(List.of("가 기타 19 20:00 30 ", "가 기타 20 20:00 30 "), plans());
        daily();
        a.reward.complete(a.task("가"));
        save(b, b.task("가"), copy(18), copy(18).at("20:00"), true, EditScope.THIS_AND_AFTER);
        assertEquals(List.of("가 기타 18 19:00 30  끝", "가 기타 19 20:00 30 ", "가 기타 20 20:00 30 "), plans());
    }

    /** 고양이 "나비"로 둘러보는 중. 새 할 일 "가"와 끝낸 "나", 강아지도 있다. A가 처음부터 시작하고 B는 아직 앞의 값이다. */
    private int[] startedOver() throws IOException {
        AppData first = Apps.data(NOW, todo("가"), todo("나"));
        first.addPet(new PetState(PetKind.DOG, "보리"));
        first.setPoints(200);
        first.setTourDay(d(16));
        start(first);
        a.reward.complete(a.task("나"));
        b = new Run();
        int[] heard = new int[2];
        b.data.onChange(() -> heard[0]++);
        b.app.setEnded(latest -> heard[1]++);
        assertTrue(new TourController(a.data, a.app).startOver());
        return heard;
    }

    /** 펫이 없는 파일에 무엇을 눌러도 예외가 없고 새 펫, 포인트, 출석이 생기지 않는다. 화면에는 알리지 않고 ended를 한 번 부른다(D-153). */
    @Test
    void T_TOUR_7_nothingForNoPet() throws IOException {
        List<Runnable> presses = List.of(() -> b.pets.select(PetKind.DOG, PetEvents.Via.CHIP), () -> b.pets.rename(PetKind.CAT, "콩"),
                () -> b.pets.pose(PetKind.CAT, Pose.SING), () -> b.reward.attend(), () -> b.shop.buy(ItemId.CUSHION),
                () -> b.pets.applyWear(PetKind.CAT, Map.of(), Map.of(Slot.HAT, WearId.CROWN), PetEvents.WearVia.APPLY_BUTTON));
        for (Runnable press : presses) {
            int[] heard = startedOver();
            List<Object> over = Filled.values(new Run().data);
            press.run();
            b.reward.attend();
            assertEquals(over, Filled.values(new Run().data));
            assertEquals(List.of(0, 1), List.of(heard[0], heard[1]));
        }
    }

    /** 데려오기는 첫 펫을 만들지 않는다. 첫 펫은 고르기 창이 만든다. */
    @Test
    void T_TOUR_7_adoptForNoPet() throws IOException {
        AppData first = Apps.data(NOW);
        first.setTourDay(d(16));
        start(first);
        assertTrue(new TourController(a.data, a.app).startOver());
        assertEquals(Change.none(), b.pets.adopt(PetKind.DOG, "보리"));
        assertEquals(List.of(), new Run().data.getPets());
    }

    /** 끌어 놓기, 시각 빼기, 자동 배치, 되돌리기, 설정도 예외가 없고 ended를 한 번 부른다. before는 A가 처음부터 시작하기 전이다. */
    @Test
    void T_TOUR_7_scheduleForNoPet() throws IOException {
        Placement[] plan = new Placement[1];
        pressOver(() -> { }, () -> assertEquals("11/19 10:00~10:30에 놓았어요", drop("가")));
        pressOver(() -> { }, () -> assertEquals("11/19 10:00~10:30에 놓았어요", drop("다")));
        pressOver(() -> { }, () -> assertFalse(b.tasks.clearTime(b.task("다"), EditScope.ONLY_THIS).failed()));
        pressOver(() -> plan[0] = AutoPlacer.place(b.data.getBook(), d(16), b.data.now()),
                () -> assertTrue(b.tasks.applyPlacement(plan[0]).saved()));
        pressOver(() -> drop("가"), () -> b.tasks.undoPlace());
        for (Consumer<SettingsController> press : List.<Consumer<SettingsController>>of(s -> s.setCalendarFixed(false),
                s -> s.setListClickTime(false), s -> s.setReduceMotion(true), s -> s.setWeekStart(DayOfWeek.SUNDAY))) {
            pressOver(() -> { }, () -> press.accept(new SettingsController(b.data, b.app, null)));
        }
    }

    private String drop(String id) {
        return b.tasks.placeAt(b.task(id), d(19), 600, o -> true, () -> EditScope.ONLY_THIS).text();
    }

    private void pressOver(Runnable before, Runnable press) throws IOException {
        AppData first = Apps.data(NOW, todo("가"), task("다", d(16)).id("다").at("14:00").minutes(30).task());
        first.setTourDay(d(16));
        start(first);
        before.run();
        int[] heard = new int[2];
        b.data.onChange(() -> heard[0]++);
        b.app.setEnded(latest -> heard[1]++);
        a = new Run();
        assertTrue(new TourController(a.data, a.app).startOver());
        press.run();
        AppData file = new Run().data;
        assertEquals(List.of(List.of(), 0, 0, 1), List.of(file.getPets(), file.getPoints(), heard[0], heard[1]));
    }

    /** 내 일정의 체크와 풀기는 남고 포인트는 0P다(S533, S535). */
    @Test
    void T_TOUR_7_checksStay() throws IOException {
        startedOver();
        b.reward.complete(b.task("가"));
        assertEquals(List.of("가", "나"), done());
        startedOver();
        b.reward.uncomplete(b.task("나"));
        assertEquals(List.of(), done());
    }

    /** 새로 읽은 끝낸 일. 포인트와 보상 기록은 없다. */
    private List<String> done() {
        AppData saved = new Run().data;
        assertEquals(List.of(0, 0, List.of()),
                List.of(saved.getPoints(), saved.getRewardCount(), saved.getBook().rewardHistory()));
        return saved.getBook().getTasks().stream().filter(Task::isDone).map(Task::getId).toList();
    }

    /** 예시의 수정 창은 저장해도 남지 않고 내 일정의 수정 창은 남는다(S537, S499). 앱 창의 데이터는 앞의 모습 그대로다. */
    @Test
    void E_TOUR_9_editAfterStartOver() throws IOException {
        for (boolean again : new boolean[] {false, true}) {
            startedOver();
            a = new Run();
            a.pets.choose(PetKind.CAT, "콩", true);
            b = new Run();
            b.app.setEnded(latest -> { });
            Task sample = b.data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow();
            TaskDraft opened = TaskDraft.of(sample, d(16));
            a = new Run();
            assertTrue(new TourController(a.data, a.app).startOver());
            if (again) {
                b.app.startedOver();
                a.pets.choose(PetKind.DOG, "보리", false);
            }
            for (int press = 0; press < 2; press++) {
                assertTrue(b.tasks.update(sample, opened, task("내 자소서", d(16)).at("14:00").minutes(90).draft(), o -> true, () -> null).done());
            }
            assertTrue(b.tasks.update(b.task("가"), edited("가"), edited("고침"), o -> true, () -> null).done());
            assertEquals(List.of("고침", "나"), new Run().data.getBook().getTasks().stream().map(Task::getTitle).toList());
            assertEquals(List.of("콩", 23), List.of(b.data.activePet().getName(), b.data.getBook().getTasks().size()));
        }
    }

    /** 입력 창의 저장은 없어진 예시와의 겹침을 묻지 않고 남은 일정과는 묻는다(S567). 0.5초 전이든 뒤든 같다. */
    @Test
    void E_TOUR_28_overlapWithGoneSample() throws IOException {
        for (boolean seen : new boolean[] {false, true}) {
            startedOver();
            a = new Run();
            a.pets.choose(PetKind.CAT, "콩", true);
            b = new Run();
            b.app.setEnded(latest -> { });
            a = new Run();
            assertTrue(new TourController(a.data, a.app).startOver());
            a.tasks.add(task("남음", d(18)).at("14:00").minutes(30).draft(), o -> true);
            if (seen) {
                b.app.startedOver();
            }
            List<String> asked = new ArrayList<>();
            Predicate<Overlap> ask = o -> asked.add(o.other().getTitle());
            assertTrue(b.tasks.add(task("스터디", d(16)).at("14:00").minutes(60).draft(), ask).done());
            assertTrue(b.tasks.update(b.task("가"), edited("가"), task("가", d(16)).at("15:00").minutes(60).draft(), ask, () -> null).done());
            assertEquals(List.of(), asked);
            assertTrue(b.tasks.add(task("회의", d(18)).at("14:00").minutes(30).draft(), ask).done());
            assertEquals(List.of("남음"), asked);
        }
    }

    /** 수정 창에서 연 삭제 물음에서 삭제를 누르면 내 일정이 지워진다(S571). */
    @Test
    void E_TOUR_30_deleteAfterStartOver() throws IOException {
        startedOver();
        b.app.startedOver();
        b.tasks.delete(b.task("가"), DeleteScope.ONLY_THIS);
        AppData file = new Run().data;
        assertEquals(List.of(List.of(), List.of("나")),
                List.of(file.getPets(), file.getBook().getTasks().stream().map(Task::getTitle).toList()));
        assertEquals(List.of(), errors);
    }

    /** 저장하지 못한 연속 접속도 펫이 없는 파일에는 남기지 않는다(N-3). */
    @Test
    void E_TOUR_32_missedOverNoPet() throws Exception {
        AppData first = Apps.data(NOW, todo("가"));
        first.setTourDay(d(16));
        start(first);
        b.app.setEnded(latest -> { });
        b.store.waitMillis = 50;
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN");
            held.createStatement().executeQuery("SELECT points FROM app").next();
            b.app.onWindowShown();
        }
        assertEquals(List.of("연속 접속 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
        errors.clear();
        a = new Run();
        assertTrue(new TourController(a.data, a.app).startOver());
        assertTrue(b.tasks.add(task("나", d(16)).draft(), o -> true).done());
        AppData file = new Run().data;
        assertEquals(List.of(Optional.empty(), 0, 2),
                List.of(Optional.ofNullable(file.getLastOpenDay()), file.getStreak(), file.getBook().getTasks().size()));
    }

    /** 예시를 고친 저장은 남은 일정과 겹쳐도 묻지 않는다(S578). 예시는 남지 않는다. 0.5초 전이든 뒤든 같다. */
    @Test
    void E_TOUR_35_editedSampleNotAsked() throws IOException {
        for (boolean seen : new boolean[] {false, true}) {
            startedOver();
            a = new Run();
            a.pets.choose(PetKind.CAT, "콩", true);
            b = new Run();
            b.app.setEnded(latest -> { });
            assertTrue(b.tasks.add(task("빵 사기", d(16)).at("15:00").minutes(30).draft(), o -> true).done());
            Task sample = b.data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow();
            Task lecture = b.data.getBook().getTasks().stream().filter(t -> t.getSeriesId() != null).findFirst().orElseThrow();
            a = new Run();
            assertTrue(new TourController(a.data, a.app).startOver());
            if (seen) {
                b.app.startedOver();
            }
            List<String> asked = new ArrayList<>();
            assertTrue(b.tasks.update(sample, TaskDraft.of(sample, d(16)), task("자소서 초안", d(16)).at("15:00").minutes(90).draft(),
                    o -> asked.add(o.other().getTitle()), () -> null).done());
            assertTrue(b.tasks.update(lecture, TaskDraft.of(lecture, d(16)), TaskDraft.of(lecture, d(16)),
                    o -> asked.add(o.other().getTitle()), () -> {
                        asked.add("범위");
                        return null;
                    }).done());
            assertEquals(List.of(), asked);
            assertEquals(List.of("가", "나", "빵 사기"), new Run().data.getBook().getTasks().stream().map(Task::getTitle).toList());
        }
    }

    /** 겹침을 묻는 사이에 없어진 반복 예시는 범위를 묻지 않는다(S578). */
    @Test
    void E_TOUR_40_goneWhileAsked() throws IOException {
        startedOver();
        a = new Run();
        a.pets.choose(PetKind.CAT, "콩", true);
        b = new Run();
        b.app.setEnded(latest -> { });
        assertTrue(b.tasks.add(task("빵 사기", d(17)).at("20:30").minutes(30).draft(), o -> true).done());
        Task lecture = b.data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("운영체제")).findFirst().orElseThrow();
        a = new Run();
        List<String> asked = new ArrayList<>();
        assertTrue(b.tasks.update(lecture, TaskDraft.of(lecture, d(17)), task("운영체제", d(17)).kind(Kind.FIXED).at("20:30").minutes(75).draft(),
                o -> asked.add(o.other().getTitle()) && new TourController(a.data, a.app).startOver(), () -> {
                    asked.add("범위");
                    return null;
                }).done());
        assertEquals(List.of("빵 사기"), asked);
        assertEquals(List.of("가", "나", "빵 사기"), new Run().data.getBook().getTasks().stream().map(Task::getTitle).toList());
    }

    /** 다른 앱이 막히는 값으로 고치고 처음부터 시작한 예시의 저장은 되살리지 않고 참이다(S537). */
    @Test
    void E_TOUR_43_blockedSampleIsGone() throws IOException {
        startedOver();
        a = new Run();
        a.pets.choose(PetKind.CAT, "콩", true);
        b = new Run();
        b.app.setEnded(latest -> { });
        Task sample = b.data.getBook().getTasks().stream().filter(t -> t.getTitle().equals("자소서 초안")).findFirst().orElseThrow();
        TaskDraft opened = TaskDraft.of(sample, d(16));
        a = new Run();
        assertTrue(a.tasks.update(sample, opened, task("자소서 초안", d(16)).at("20:00").minutes(480).draft(), o -> true, () -> null).done());
        b.app.refresh();
        TaskDraft wrote = task("자소서 초안", d(16)).at("22:00").minutes(90).draft();
        assertEquals(480, b.tasks.blocked(sample, opened, wrote).durationMinutes());
        assertTrue(new TourController(a.data, a.app).startOver());
        assertTrue(b.tasks.update(sample, opened, wrote, o -> true, () -> null).done());
        assertEquals(List.of("가", "나"), new Run().data.getBook().getTasks().stream().map(Task::getTitle).toList());
    }

    /** 다른 앱이 처음부터 시작한 뒤의 막힘과 보일 값은 파일의 값이다(06 4번, D-146). */
    @Test
    void E_TOUR_44_blockedByFile() throws IOException {
        Tasks.Spec night = plan().at("20:00").minutes(60);
        touring(night);
        assertTrue(window(a, night, plan().at("20:00").minutes(480)));
        assertTrue(new TourController(a.data, a.app).startOver());
        TaskDraft wrote = draft(plan().at("22:00").minutes(60), false);
        assertFalse(b.tasks.update(b.task("가"), draft(night, false), wrote, o -> fail(), () -> fail()).done());
        TaskDraft shown = b.tasks.blocked(b.task("가"), draft(night, false), wrote);
        assertEquals(List.of(LocalTime.of(22, 0), 480), List.of(shown.startTime(), shown.durationMinutes()));
        assertEquals(List.of("가 기타 18 20:00 480 "), plans());
    }

    @Test
    void E_TOUR_45_notBlockedByFile() throws IOException {
        Tasks.Spec night = plan().at("20:00").minutes(60);
        Tasks.Spec longer = plan().at("20:00").minutes(480);
        touring(night);
        assertTrue(window(a, night, longer));
        b.app.refresh();
        assertTrue(window(a, longer, night));
        assertTrue(new TourController(a.data, a.app).startOver());
        assertTrue(window(b, night, plan().at("22:00").minutes(60)));
        assertEquals(List.of("가 기타 18 22:00 60 "), plans());
    }

    private void touring(Tasks.Spec first) throws IOException {
        AppData data = Apps.data(NOW, first.task());
        data.setTourDay(d(16));
        start(data);
        b.app.setEnded(latest -> { });
    }
}
