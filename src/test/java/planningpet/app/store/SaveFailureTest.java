package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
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
}
