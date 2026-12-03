package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import com.sun.management.UnixOperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.app.model.Filled;
import planningpet.app.model.LoadResult;
import planningpet.app.model.Tour;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDraft;

/** 06 21번과 docs/porting/store.md 2절의 E-STORE 경계. 데이터 폴더는 @TempDir, 지금은 11-18(수) 10:00이다. */
class SqliteDataStoreTest {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final Clock CLOCK = Clock.fixed(LocalDateTime.parse("2026-11-18T10:00").atZone(ZONE).toInstant(), ZONE);
    @TempDir
    Path folder;

    private SqliteDataStore store() {
        return new SqliteDataStore(folder, CLOCK);
    }

    /** 새 저장소로 읽은 데이터. */
    private AppData reload() {
        LoadResult r = store().load();
        assertEquals(LoadResult.Status.LOADED, r.status());
        return r.data();
    }

    @Test
    void T_STORE_1_allValuesComeBack() throws IOException {
        AppData data = Filled.data(CLOCK);
        store().save(data);
        assertEquals(Filled.values(data), Filled.values(reload()));
    }

    @Test
    void T_STORE_2_emptyFolderIsFirstRun() {
        assertEquals(LoadResult.Status.FIRST_RUN, store().load().status());
        assertFalse(Files.exists(folder.resolve(SqliteDataStore.FILE)));
    }

    @Test
    void E_STORE_1_startValuesComeBack() throws IOException {
        AppData data = new AppData(CLOCK);
        store().save(data);
        AppData back = reload();
        assertEquals(Filled.values(data), Filled.values(back));
        assertTrue(back.getPets().isEmpty());
    }

    @Test
    void E_STORE_2_onlyChangedRows() throws IOException {
        SqliteDataStore store = store();
        AppData data = Filled.data(CLOCK);
        store.save(data);
        data.getBook().getTasks().get(0).unfinish();
        store.save(data);
        assertEquals(1, store.written());
        assertEquals(Filled.values(data), Filled.values(reload()));
    }

    @Test
    void E_STORE_3_nothingChanged() throws IOException {
        store().save(Filled.data(CLOCK));
        SqliteDataStore store = store();
        store.save(store.load().data());
        assertEquals(0, store.written());
    }

    @Test
    void E_STORE_4_deletedTasks() throws IOException {
        SqliteDataStore store = store();
        AppData data = Filled.data(CLOCK);
        store.save(data);
        List.copyOf(data.getBook().getTasks()).forEach(t -> data.getBook().delete(t, DeleteScope.ONLY_THIS));
        store.save(data);
        assertEquals(2, store.written());
        AppData back = reload();
        assertTrue(back.getBook().getTasks().isEmpty());
        assertEquals(List.of(1L, 3L), back.getBook().getDeletedRewarded().stream().map(Task::getSeq).toList());
    }

    @Test
    void E_STORE_5_makesFolder() throws IOException {
        Path inner = folder.resolve("a").resolve("PlanningPet");
        new SqliteDataStore(inner, CLOCK).save(new AppData(CLOCK));
        assertTrue(Files.isRegularFile(inner.resolve(SqliteDataStore.FILE)));
    }

    @Test
    void E_STORE_6_order() throws IOException {
        AppData data = new AppData(CLOCK);
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        data.addPet(new PetState(PetKind.CAT, "나비"));
        for (String title : List.of("셋", "하나", "둘")) {
            add(data, title, "");
        }
        store().save(data);
        AppData back = reload();
        assertEquals(List.of(PetKind.DOG, PetKind.CAT), back.getPets().stream().map(PetState::getKind).toList());
        assertEquals(List.of("셋", "하나", "둘"), back.getBook().getTasks().stream().map(Task::getTitle).toList());
    }

    @Test
    void E_STORE_7_text() throws IOException {
        AppData data = new AppData(CLOCK);
        add(data, "it's \"따옴표\" 🐱", "첫 줄\n둘째 줄");
        store().save(data);
        Task back = reload().getBook().getTasks().get(0);
        assertEquals("it's \"따옴표\" 🐱", back.getTitle());
        assertEquals("첫 줄\n둘째 줄", back.getMemo());
    }

    @Test
    void E_STORE_8_failedSaveKeepsLastSave() throws IOException {
        Path blocked = folder.resolve("data");
        Files.writeString(blocked, "폴더 자리에 파일");
        SqliteDataStore store = new SqliteDataStore(blocked, CLOCK);
        AppData data = Filled.data(CLOCK);
        assertThrows(IOException.class, () -> store.save(data));
        Files.delete(blocked);
        store.save(data);
        assertEquals(Rows.of(data).values().stream().mapToInt(t -> t.size()).sum(), store.written());
    }

    @Test
    void T_STORE_3_notSqliteFileUntouched() throws IOException {
        Files.writeString(file(), "플래닝펫 파일이 아닌 글");
        assertUnreadable(LoadResult.Reason.NOT_DATA_FILE, null);
    }

    @Test
    void T_STORE_4_newerVersionUntouched() throws Exception {
        store().save(Filled.data(CLOCK));
        sql("PRAGMA user_version = " + (Schema.VERSION + 1));
        assertUnreadable(LoadResult.Reason.NEWER_VERSION, Schema.VERSION + 1);
    }

    @Test
    void E_STORE_9_emptyFileIsFirstRun() throws IOException {
        Files.write(file(), new byte[0]);
        assertEquals(LoadResult.Status.FIRST_RUN, store().load().status());
        assertEquals(0, Files.size(file()));
    }

    @Test
    void E_STORE_10_otherSqliteFileUntouched() throws Exception {
        sql("CREATE TABLE note (body)");
        assertUnreadable(LoadResult.Reason.NOT_DATA_FILE, 0);
    }

    @Test
    void T_STORE_7_olderVersionUpgradesWithCopy() throws Exception {
        byte[] v1 = v1File();
        AppData data = Filled.data(CLOCK);
        data.setReduceMotion(false); // 형식 2와 3에 생긴 값은 06 처음 값으로 채운다(D-122, D-153).
        data.setTourDay(null);
        for (int i = 0; i < 2; i++) {
            assertEquals(Filled.values(data), Filled.values(reload()));
        }
        assertEquals("3 0 NULL",
                value("SELECT (SELECT user_version FROM pragma_user_version) || ' ' || reduce_motion || ' ' || quote(tour_day) FROM app"));
        assertArrayEquals(v1, Files.readAllBytes(copyV1()));
    }

    /** 사용 기록에 적을 형식 번호. 올린 실행만 올렸다고 한다. */
    @Test
    void loadTellsVersionAndUpgrade() throws Exception {
        LoadResult first = store().load();
        assertNull(first.version());
        v1File();
        LoadResult up = store().load();
        LoadResult again = store().load();
        assertEquals(List.of(1, true, Schema.VERSION, false), List.of(up.version(), up.upgraded(), again.version(), again.upgraded()));
    }

    @Test
    void T_TOUR_2_version1HasNoTour() throws Exception {
        v1File();
        noTour(1);
    }

    @Test
    void T_TOUR_2_version2HasNoTour() throws Exception {
        v1File();
        sql("ALTER TABLE app ADD COLUMN reduce_motion DEFAULT 1");
        sql("PRAGMA user_version = 2");
        noTour(2);
    }

    /** 형식 version 파일을 읽으면 시작한 날이 없어 둘러보는 중이 아니고 나머지 값과 예시는 그대로다(D-153). */
    private void noTour(int version) throws IOException {
        byte[] old = Files.readAllBytes(file());
        AppData expected = Filled.data(CLOCK);
        expected.setReduceMotion(version == 2);
        expected.setTourDay(null);
        AppData read = reload();
        assertEquals(Filled.values(expected), Filled.values(read));
        assertFalse(Tour.on(read));
        assertEquals(Examples.samples(expected).stream().map(Task::getId).toList(),
                Examples.samples(read).stream().map(Task::getId).toList());
        assertArrayEquals(old, Files.readAllBytes(copy(version)));
    }

    @Test
    void E_STORE_11_failedUpgradeUntouched() throws Exception {
        byte[] v1 = v1File();
        List<Schema.Step> fails = List.of(db -> {
            Schema.STEPS.get(0).apply(db);
            throw new SQLException("검사가 낸 실패");
        });
        assertEquals(LoadResult.unreadable(LoadResult.Reason.UPGRADE_FAILED, 1),
                new SqliteDataStore(folder, CLOCK, fails).load());
        assertArrayEquals(v1, Files.readAllBytes(file()));
        assertArrayEquals(v1, Files.readAllBytes(copyV1()));
    }

    @Test
    void E_STORE_12_copyNotOverwritten() throws Exception {
        v1File();
        Files.writeString(copyV1(), "옛 사본");
        assertEquals(LoadResult.Status.LOADED, store().load().status());
        assertEquals("옛 사본", Files.readString(copyV1()));
    }

    /** 같은 파일을 읽은 두 저장소(두 실행). 뒤에 자세만 저장한 쪽이 먼저 저장한 경험치를 덮지 않는다(#713). */
    @Test
    void E_STORE_13_otherRunsExpStays() throws IOException {
        store().save(Filled.data(CLOCK));
        SqliteDataStore a = store();
        SqliteDataStore b = store();
        AppData first = a.load().data();
        AppData second = b.load().data();
        int exp = first.activePet().getExp() + 10;
        Pose pose = Pose.values()[(second.activePet().getPose().ordinal() + 1) % Pose.values().length];
        a.change(first, () -> {
            first.setPoints(first.getPoints() + 10);
            first.activePet().setExp(exp);
        });
        b.change(second, () -> second.activePet().setPose(pose));
        assertEquals(1, b.written());
        AppData back = reload();
        assertEquals(first.getPoints(), back.getPoints());
        assertEquals(exp, back.activePet().getExp());
        assertEquals(pose, back.activePet().getPose());
    }

    /** 다른 실행이 지운 행은 다음 저장에서 되살아나지 않는다(D-130). */
    @Test
    void E_STORE_14_rowDeletedByOtherRun() throws Exception {
        store().save(Filled.data(CLOCK));
        SqliteDataStore b = store();
        AppData data = b.load().data();
        sql("DELETE FROM task WHERE id = 'a'");
        b.change(data, () -> data.pet(PetKind.CAT).setName("다시"));
        assertEquals(1, b.written());
        assertEquals(List.of("b"), reload().getBook().getTasks().stream().map(Task::getId).toList());
        assertEquals(Filled.values(data), Filled.values(reload()));
    }

    /** 한 행의 여러 칸과, 키가 둘인 장신구 표의 한 칸이 모두 고쳐지고 다른 칸의 장신구는 그대로다. */
    @Test
    void E_STORE_15_allChangedColumnsOfARow() throws IOException {
        SqliteDataStore store = store();
        AppData data = Filled.data(CLOCK);
        store.save(data);
        PetState cat = data.pet(PetKind.CAT);
        cat.setName("까망");
        cat.setExp(200);
        cat.setPose(Pose.SIT);
        cat.setWear(Map.of(Slot.NECK, WearId.STAR_NECKLACE, Slot.HAT, WearId.BERET));
        data.setPoints(70);
        data.setStreak(4);
        store.save(data);
        assertEquals(3, store.written());
        assertEquals(Filled.values(data), Filled.values(reload()));
    }

    /** 두 실행이 한 기간 할 일의 기간을 나눠 고쳐도 첫날과 마감이 섞이지 않는다. 뒤에 저장한 쪽의 값이다. */
    @Test
    void E_STORE_16_periodOfTwoRunsDoesNotMix() throws IOException {
        AppData data = new AppData(CLOCK);
        data.getBook().add(period(data.today(), data.today().plusDays(4)));
        store().save(data);
        SqliteDataStore a = store();
        SqliteDataStore b = store();
        AppData first = a.load().data();
        AppData second = b.load().data();
        a.change(first, () -> first.getBook().update(first.getBook().getTasks().get(0), period(data.today(), null), EditScope.ONLY_THIS));
        b.change(second, () -> second.getBook().update(second.getBook().getTasks().get(0),
                period(data.today(), data.today().plusDays(7)), EditScope.ONLY_THIS));
        assertEquals(Filled.values(second.getBook().getTasks().get(0)), Filled.values(reload().getBook().getTasks().get(0)));
    }

    /** 다른 실행이 저장한 값이 들어온 위에 바꾸고, 잡아 둔 일정과 펫은 그대로 목록의 것이다. */
    @Test
    void T_STORE_8_changeOnTopOfOtherRun() throws IOException {
        store().save(Filled.data(CLOCK));
        SqliteDataStore b = store();
        AppData second = b.load().data();
        Task task = second.getBook().getTasks().get(0);
        PetState cat = second.pet(PetKind.CAT);
        SqliteDataStore a = store();
        AppData first = a.load().data();
        a.change(first, () -> {
            first.setPoints(first.getPoints() + 10);
            first.pet(PetKind.CAT).setExp(130);
            first.getBook().getTasks().get(0).unfinish();
        });
        b.change(second, () -> {
            assertEquals(-10, second.getPoints());
            second.setPoints(second.getPoints() + 10);
            add(second, "B", "");
        });
        assertEquals(0, second.getPoints());
        assertEquals(List.of("E사 지원서", "알바", "B"), second.getBook().getTasks().stream().map(Task::getTitle).toList());
        assertSame(task, second.getBook().getTasks().get(0));
        assertSame(cat, second.pet(PetKind.CAT));
        assertFalse(task.isDone());
        assertEquals(130, cat.getExp());
        assertEquals(Filled.values(second), Filled.values(reload()));
    }

    /** 쓰기 잠금을 못 잡으면 edit를 부르지 않는다. edit가 예외를 던지면 다른 실행의 값만 남는다. */
    @Test
    void T_STORE_9_lockedFile() throws Exception {
        store().save(Filled.data(CLOCK));
        SqliteDataStore b = store();
        b.waitMillis = 50;
        AppData data = b.load().data();
        List<Object> before = Filled.values(data);
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            held.createStatement().execute("UPDATE app SET points = 7");
            assertThrows(IOException.class, () -> b.change(data, () -> fail("잠금을 못 잡았는데 바꿨다")));
            assertEquals(before, Filled.values(data));
            held.createStatement().execute("COMMIT");
        }
        assertThrows(IllegalStateException.class, () -> b.change(data, () -> {
            data.setPoints(50);
            throw new IllegalStateException("변경 오류");
        }));
        assertEquals(7, data.getPoints());
        b.change(data, () -> data.setPoints(data.getPoints() + 1));
        assertEquals(8, reload().getPoints());
    }

    /** 다른 실행이 쓰다 꺼져 저널이 남은 파일은 되돌린 값으로 읽는다(06 21번). 쓰는 도중의 파일과 저널을 떠 두었다가 덮는다. */
    @Test
    void E_STORE_26_journalLeft() throws Exception {
        for (boolean now : new boolean[] {true, false}) {
            AppData data = Apps.data("2026-11-18T10:00", IntStream.range(0, 300).mapToObj(i -> task("일" + i, d(18)).id("t" + i).task())
                    .toArray(Task[]::new));
            store().save(data);
            Path file = folder.resolve(SqliteDataStore.FILE);
            Path journal = folder.resolve(SqliteDataStore.FILE + "-journal");
            byte[] half;
            byte[] left;
            try (Connection other = DriverManager.getConnection("jdbc:sqlite:" + file)) {
                other.createStatement().execute("PRAGMA cache_size=1");
                other.createStatement().execute("BEGIN");
                other.createStatement().execute("UPDATE task SET title = title || '" + "쓰는 중".repeat(20) + "'");
                half = Files.readAllBytes(file);
                left = Files.readAllBytes(journal);
                other.createStatement().execute("ROLLBACK");
            }
            assertNotEquals(-1, Arrays.mismatch(half, Files.readAllBytes(file)));
            Files.write(file, half);
            Files.write(journal, left);
            AppData read = now ? new AppData(CLOCK) : reload();
            if (now) {
                assertTrue(store().refreshNow(read));
            }
            assertEquals("일17", read.getBook().find("t17").getTitle());
            assertFalse(Files.exists(journal));
        }
    }

    /** 켠 동안 파일이 없어지면 가진 값을 모두 쓰고, 파일의 형식 번호가 달라지면 쓰지 않는다. */
    @Test
    void E_STORE_17_fileGoneOrNewer() throws Exception {
        SqliteDataStore b = store();
        AppData data = Filled.data(CLOCK);
        b.save(data);
        Files.delete(file());
        b.change(data, () -> data.setPoints(1));
        assertEquals(Filled.values(data), Filled.values(reload()));
        sql("PRAGMA user_version = " + (Schema.VERSION + 1));
        assertThrows(IOException.class, () -> b.change(data, () -> fail("새 형식의 파일을 바꿨다")));
        assertEquals("1", value("SELECT points FROM app"));
    }

    /** 다른 실행이 저장하는 동안 읽어도 포인트와 경험치가 저장 하나의 값이다. */
    @Test
    void E_STORE_18_loadDuringOtherRunsSaves() throws Exception {
        store().save(Filled.data(CLOCK));
        SqliteDataStore a = store();
        AppData first = a.load().data();
        a.change(first, () -> equal(first, 1));
        CompletableFuture<Void> saves = CompletableFuture.runAsync(() -> {
            for (int i = 2; i <= 300; i++) {
                int n = i;
                assertDoesNotThrow(() -> a.change(first, () -> equal(first, n)));
            }
        });
        while (!saves.isDone()) {
            AppData read = reload();
            assertEquals(read.getPoints(), read.pet(PetKind.CAT).getExp());
        }
        saves.join();
    }

    private static void equal(AppData data, int n) {
        data.setPoints(n);
        data.pet(PetKind.CAT).setExp(n);
    }

    /** 형식 번호를 본 뒤 잠금을 기다리는 사이 다른 실행이 형식을 올렸으면 다시 올리지 않고 읽는다. */
    @Test
    void E_STORE_19_upgradedByOtherRunWhileWaiting() throws Exception {
        LoadResult got = loadWhileUpgradedTo(Schema.VERSION);
        assertEquals(LoadResult.Status.LOADED, got.status());
        assertEquals(List.of(Schema.VERSION, false), List.of(got.version(), got.upgraded())); // 올린 것은 다른 실행이다
    }

    /** 다른 실행이 이 앱보다 높은 번호로 올렸으면 처음부터 높은 파일을 열 때와 같다. */
    @Test
    void E_STORE_20_upgradedToNewerWhileWaiting() throws Exception {
        assertEquals(LoadResult.unreadable(LoadResult.Reason.NEWER_VERSION, Schema.VERSION + 1), loadWhileUpgradedTo(Schema.VERSION + 1));
    }

    /** 형식 1 파일을 읽는 실행이 잠금을 기다리는 동안 다른 연결이 형식 번호를 version으로 올린다. 그 읽기의 결과다. */
    private LoadResult loadWhileUpgradedTo(int version) throws Exception {
        v1File();
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            CompletableFuture<LoadResult> b = CompletableFuture.supplyAsync(() -> store().load());
            Thread.sleep(500); // b가 번호를 보고 잠금을 기다릴 동안
            assertFalse(b.isDone());
            Schema.upgrade(held, 1, Schema.STEPS);
            held.createStatement().execute("PRAGMA user_version = " + version);
            held.createStatement().execute("COMMIT");
            return b.get();
        }
    }

    /** 저장이 끝나자마자 다른 실행이 잠금을 잡아도, 실패라고 알리면 파일은 옛 값이고 아니면 새 값이다. */
    @Test
    void E_STORE_21_lockTakenRightAfterCommit() throws Exception {
        store().save(Filled.data(CLOCK));
        SqliteDataStore b = store();
        b.waitMillis = 100;
        AppData data = b.load().data();
        for (int i = 0; i < 15; i++) {
            int n = i;
            AtomicBoolean taken = new AtomicBoolean();
            List<CompletableFuture<Void>> others = new ArrayList<>();
            try {
                b.change(data, () -> {
                    data.setPoints(n);
                    for (int k = 0; k < 3; k++) {
                        others.add(CompletableFuture.runAsync(() -> assertDoesNotThrow(() -> takeLock(taken, 150))));
                    }
                });
                assertEquals(n, data.getPoints());
            } catch (IOException e) {
                assertNotEquals(n, data.getPoints());
            }
            assertEquals(data.getPoints(), Integer.parseInt(value("SELECT points FROM app")));
            CompletableFuture.allOf(others.toArray(new CompletableFuture<?>[0])).get();
        }
    }

    /** 하나가 잡을 때까지 쓰기 잠금을 노리고, 잡으면 millis 동안 쥔다. */
    private void takeLock(AtomicBoolean taken, int millis) throws Exception {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            db.createStatement().execute("PRAGMA busy_timeout = 0");
            while (!taken.get()) {
                try {
                    db.createStatement().execute("BEGIN IMMEDIATE");
                } catch (SQLException e) {
                    continue;
                }
                taken.set(true);
                Thread.sleep(millis);
            }
        }
    }

    /** 커밋하지 못하면(다른 연결이 읽는 중) 변경 전 값이고, 다시 저장할 수 있다. */
    @Test
    void E_STORE_22_commitFails() throws Exception {
        store().save(Filled.data(CLOCK));
        SqliteDataStore b = store();
        b.waitMillis = 50;
        AppData data = b.load().data();
        List<Object> before = Filled.values(data);
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            held.createStatement().execute("BEGIN");
            held.createStatement().executeQuery("SELECT points FROM app").next();
            assertThrows(IOException.class, () -> b.change(data, () -> data.setPoints(1)));
        }
        assertEquals(before, Filled.values(data));
        assertEquals(before, Filled.values(reload()));
        b.change(data, () -> data.setPoints(2));
        assertEquals(2, reload().getPoints());
    }

    /** 옮긴 뒤 읽지 못하면 옮기지 않은 것이다. 파일은 옮기기 전 그대로다. */
    @Test
    void E_STORE_23_unreadableAfterUpgrade() throws Exception {
        byte[] v1 = v1File();
        List<Schema.Step> unreadable = List.of(db -> {
            Schema.upgrade(db, 1, Schema.STEPS);
            db.createStatement().execute("DROP TABLE sample");
        });
        assertEquals(LoadResult.unreadable(LoadResult.Reason.UPGRADE_FAILED, 1),
                new SqliteDataStore(folder, CLOCK, unreadable).load());
        assertArrayEquals(v1, Files.readAllBytes(file()));
    }

    /** 사본을 쓰다 실패하면 잘린 사본이 남지 않고, 다음에 켤 때 온전한 사본을 만든다. 파일 크기를 3MB로 묶은 새 JVM이 쓰다 실패한다. */
    @Test
    void E_STORE_24_copyFails() throws Exception {
        assumeTrue(Files.exists(Path.of("/bin/bash")));
        v1File();
        sql("UPDATE task SET memo = hex(zeroblob(4000000)) WHERE id = 'a'");
        byte[] v1 = Files.readAllBytes(file());
        Process p = new ProcessBuilder("/bin/bash", "-c", "ulimit -f 3000 && exec \"$0\" \"$@\"",
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp",
                System.getProperty("java.class.path"), Loader.class.getName(), folder.toString()).start();
        assertEquals("UPGRADE_FAILED", p.inputReader().readLine());
        p.waitFor();
        assertArrayEquals(v1, Files.readAllBytes(file()));
        assertFalse(Files.exists(copyV1()));
        reload();
        assertArrayEquals(v1, Files.readAllBytes(copyV1()));
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(Set.of(file(), copyV1()), files.collect(Collectors.toSet()));
        }
    }

    /** 새 JVM에서 첫 인자 폴더를 읽고 이유를 찍는다. */
    static final class Loader {
        public static void main(String[] args) {
            System.out.println(new SqliteDataStore(Path.of(args[0]), CLOCK).load().reason());
        }
    }

    /** 잠금을 못 잡은 저장이 파일을 열어 둔 채 두지 않는다. 열린 파일 수를 알려 주는 운영체제에서만 본다. */
    @Test
    void E_STORE_25_lockFailureClosesFile() throws Exception {
        store().save(Filled.data(CLOCK));
        assumeTrue(ManagementFactory.getOperatingSystemMXBean() instanceof UnixOperatingSystemMXBean);
        UnixOperatingSystemMXBean os = (UnixOperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        SqliteDataStore b = store();
        b.waitMillis = 1;
        AppData data = b.load().data();
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            long before = os.getOpenFileDescriptorCount();
            for (int i = 0; i < 50; i++) {
                assertThrows(IOException.class, () -> b.change(data, () -> fail("잠금을 못 잡았는데 바꿨다")));
            }
            assertTrue(os.getOpenFileDescriptorCount() < before + 25);
        }
    }

    /** day부터 due까지 하는 할 일. due가 null이면 그날 할 일이다. */
    private static TaskDraft period(LocalDate day, LocalDate due) {
        return new TaskDraft(Kind.TASK, "과제", Category.OTHER, day, due, null, 30, "", null, null, false, null,
                day, false);
    }

    /** 모든 값을 채운 데이터를 형식 1 파일(app 표에 reduce_motion과 tour_day가 없음)로 저장하고 그 바이트를 돌려준다. */
    private byte[] v1File() throws Exception {
        store().save(Filled.data(CLOCK));
        sql("ALTER TABLE app DROP COLUMN tour_day");
        sql("ALTER TABLE app DROP COLUMN reduce_motion");
        sql("PRAGMA user_version = 1");
        return Files.readAllBytes(file());
    }

    private Path copyV1() {
        return copy(1);
    }

    /** 형식 version 파일을 옮기기 전에 남긴 사본. */
    private Path copy(int version) {
        return folder.resolve("planningpet.v" + version + ".db");
    }

    /** 데이터 파일에 물은 값 하나. */
    private String value(String query) throws SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            return db.createStatement().executeQuery(query).getString(1);
        }
    }

    private Path file() {
        return folder.resolve(SqliteDataStore.FILE);
    }

    /** 데이터 파일에 sql 한 줄을 쓴다. */
    private void sql(String line) throws SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + file())) {
            db.createStatement().execute(line);
        }
    }

    /** load가 그 이유로 UNREADABLE이고 폴더의 파일과 바이트가 그대로다. */
    private void assertUnreadable(LoadResult.Reason reason, Integer version) throws IOException {
        byte[] before = Files.readAllBytes(file());
        assertEquals(LoadResult.unreadable(reason, version), store().load());
        assertArrayEquals(before, Files.readAllBytes(file()));
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(file()), files.toList());
        }
    }

    private static void add(AppData data, String title, String memo) {
        LocalDate today = data.today();
        data.getBook().add(new TaskDraft(Kind.TASK, title, Category.OTHER, today, null, null, 30, memo, null, null,
                false, null, today, false));
    }
}
