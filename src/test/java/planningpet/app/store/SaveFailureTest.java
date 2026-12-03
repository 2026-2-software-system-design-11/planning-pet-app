package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.SaveFailure;
import planningpet.app.model.SaveFailure.Kind;

/** 저장하지 못한 까닭의 종류(06 21번, docs/porting/store.md). 어느 실패든 데이터는 변경 전 값이다. */
class SaveFailureTest {
    private static final int WAIT = 200;
    @TempDir
    Path folder;

    private SqliteDataStore store(Path in) {
        SqliteDataStore s = new SqliteDataStore(in, Apps.clock("2026-11-16T10:00"));
        s.waitMillis = WAIT;
        return s;
    }

    private AppData saved() throws IOException {
        AppData data = Apps.data("2026-11-16T10:00");
        data.setPoints(5);
        store(folder).save(data);
        return data;
    }

    private SaveFailure fails(Path in, AppData data) {
        Throwable e = assertThrows(IOException.class, () -> store(in).change(data, () -> data.setPoints(9)));
        assertEquals(5, data.getPoints());
        return assertInstanceOf(SaveFailure.class, e);
    }

    private void sql(String line) throws SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
            db.createStatement().execute(line);
        }
    }

    /** 다른 연결이 쓰기 잠금을 쥐면 LOCKED이고 기다린 시간이 있다. 읽는 중이라 커밋하지 못해도 LOCKED다. 그 시간은 잠금을 잡기까지다. */
    @Test
    void E_STORE_27_locked() throws Exception {
        AppData data = saved();
        for (String begin : List.of("BEGIN IMMEDIATE", "BEGIN")) {
            try (Connection held = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(SqliteDataStore.FILE))) {
                held.createStatement().execute(begin);
                held.createStatement().executeQuery("SELECT points FROM app").next();
                SaveFailure f = fails(folder, data);
                assertEquals(Kind.LOCKED, f.kind());
                assertEquals(begin.equals("BEGIN IMMEDIATE"), f.waitMillis() >= WAIT / 2, f.waitMillis() + "ms");
            }
        }
    }

    /** 켠 동안 파일의 형식 번호가 달라지면 VERSION_CHANGED다. 글은 전과 같다. */
    @Test
    void E_STORE_28_versionChanged() throws Exception {
        AppData data = saved();
        sql("PRAGMA user_version = " + (Schema.VERSION + 1));
        SaveFailure f = fails(folder, data);
        assertEquals(Kind.VERSION_CHANGED, f.kind());
        assertEquals("켠 동안 파일의 형식 번호가 " + (Schema.VERSION + 1) + "로 바뀌었다", f.getMessage());
    }

    /** sqlite가 디스크 가득(SQLITE_FULL)이라 하면 DISK_FULL이다. 더 줄 번호가 없는 표에 쓰게 해 같은 번호의 오류를 낸다. */
    @Test
    void E_STORE_29_diskFull() throws Exception {
        AppData data = saved();
        sql("CREATE TABLE filled (id INTEGER PRIMARY KEY AUTOINCREMENT)");
        sql("INSERT INTO filled VALUES (9223372036854775807)");
        sql("CREATE TRIGGER fills AFTER UPDATE ON app BEGIN INSERT INTO filled VALUES (NULL); END");
        assertEquals(Kind.DISK_FULL, fails(folder, data).kind());
    }

    /** 쓸 수 없는 파일, 폴더에 저널을 만들 수 없음, 폴더를 만들 수 없음은 READONLY다. 권한을 막지 못하는 운영체제나 계정에서는 보지 않는다. */
    @Test
    void E_STORE_30_readOnly() throws Exception {
        AppData data = saved();
        Path file = folder.resolve(SqliteDataStore.FILE);
        Path inner = folder.resolve("안");
        try {
            file.toFile().setWritable(false);
            assumeFalse(Files.isWritable(file));
            assertEquals(Kind.READONLY, fails(folder, data).kind());
            file.toFile().setWritable(true);
            folder.toFile().setWritable(false);
            assumeFalse(Files.isWritable(folder));
            assertEquals(Kind.READONLY, fails(folder, data).kind());
            SaveFailure f = fails(inner, data);
            assertEquals(List.of(Kind.READONLY, 0L), List.of(f.kind(), f.waitMillis()));
            assertInstanceOf(AccessDeniedException.class, f.getCause());
        } finally {
            file.toFile().setWritable(true);
            folder.toFile().setWritable(true);
        }
    }

    /** 그 밖은 OTHER다. 폴더 자리에 파일이 있음, 표가 망가짐, 깨진 값. 원인은 그대로 든다. */
    @Test
    void E_STORE_31_other() throws Exception {
        AppData data = saved();
        Path blocked = folder.resolve("막힘");
        Files.writeString(blocked, "폴더 자리에 파일");
        assertEquals(Kind.OTHER, fails(blocked, data).kind());
        sql("UPDATE app SET week_start = '없는 값'");
        assertInstanceOf(RuntimeException.class, fails(folder, data).getCause());
        sql("DROP TABLE app");
        SaveFailure f = fails(folder, data);
        assertEquals(Kind.OTHER, f.kind());
        assertTrue(f.getCause() instanceof SQLException);
    }
}
