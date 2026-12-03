package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Filled;
import planningpet.app.model.Tour;
import planningpet.app.model.TourState;

/** 06 31번 처음부터 시작하기가 저장하는 칸(D-153). 저장하는 칸이 늘면 남길지 정할 때까지 떨어진다. */
class TourStoreTest {
    /** 그대로 남는 app 칸. 나머지는 처음 값이다. */
    private static final Set<String> KEPT = Set.of("tray_notice_shown", "calendar_fixed", "list_click_time",
            "week_start", "next_seq", "reduce_motion");
    @TempDir
    Path folder;

    /** 표의 한 행을 열 이름에서 값으로. */
    private static Map<String, Object> row(AppData data, String table, List<Object> key) {
        List<String> columns = Schema.TABLES.stream().filter(t -> t.name().equals(table)).findFirst().orElseThrow().columns();
        List<Object> values = Rows.of(data).get(table).get(key);
        Map<String, Object> out = new HashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            out.put(columns.get(i), values.get(i));
        }
        return out;
    }

    @Test
    void T_TOUR_3_everyColumn() throws Exception {
        AppData before = Filled.data(Apps.clock("2026-11-18T10:00"));
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock("2026-11-18T10:00"));
        AppData data = before.copy();
        store.save(data);
        store.change(data, () -> assertTrue(Tour.startOver(data)));
        AppData read = new SqliteDataStore(folder, Apps.clock("2026-11-18T10:00")).load().data();

        Map<String, Object> app = row(new AppData(Apps.clock("2026-11-18T10:00")), "app", List.of());
        Map<String, Object> old = row(before, "app", List.of());
        KEPT.forEach(c -> app.put(c, old.get(c)));
        assertEquals(app, row(read, "app", List.of()));

        Map<String, Object> task = row(before, "task", List.of("a"));
        task.putAll(Map.of("reward_points", 0, "reward_exp", 0));
        task.put("reward_day", null);
        task.put("reward_pet", null);
        assertEquals(task, row(read, "task", List.of("a")));
        Map<String, Map<List<Object>, List<Object>>> rows = Rows.of(read);
        Schema.TABLES.stream().map(Schema.Table::name).filter(n -> !n.equals("app"))
                .forEach(n -> assertEquals(n.equals("task") ? 1 : 0, rows.get(n).size(), n));
    }

    /** 파일이 없거나 잠겼거나 다른 형식이면 null이고 기다리지 않는다. 다른 연결이 쓰려고 잡은 것은 읽기를 막지 않는다. */
    @Test
    void E_TOUR_8_tour() throws Exception {
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock("2026-11-18T10:00"));
        assertNull(store.tour());
        AppData data = Filled.data(Apps.clock("2026-11-18T10:00"));
        store.save(data);
        assertEquals(new TourState(true, data.getTourDay()), store.tour());
        store.change(data, () -> Tour.startOver(data));
        assertEquals(new TourState(false, null), store.tour());
        try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            held.createStatement().execute("BEGIN IMMEDIATE");
            assertEquals(new TourState(false, null), store.tour());
            held.createStatement().execute("ROLLBACK");
            held.createStatement().execute("BEGIN EXCLUSIVE");
            assertTimeout(Duration.ofSeconds(1), () -> assertNull(store.tour()));
            held.createStatement().execute("ROLLBACK");
            held.createStatement().execute("PRAGMA user_version = 99");
        }
        assertNull(store.tour());
        Files.writeString(folder.resolve(SqliteDataStore.FILE), "데이터 파일이 아니다");
        assertNull(store.tour());
    }
}
