package planningpet.app.store;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.app.model.LoadResult.Reason;
import planningpet.app.model.SaveFailure;
import planningpet.app.model.SaveFailure.Kind;
import planningpet.app.model.TourState;

/** 데이터 폴더의 sqlite 파일 planningpet.db 하나에 쓰고 읽는다(06 21번, 07 저장 형식, D-111). */
public final class SqliteDataStore implements DataStore {
    /** 데이터 파일 이름. 못 읽음 창에 파일 자리를 보이려고 Main이 읽는다. */
    public static final String FILE = "planningpet.db";
    private final Path folder;
    /** 읽은 앱 데이터에 넘기는 시계(07 실행 모드). */
    private final Clock clock;
    /** 낮은 번호 파일을 옮기는 단계(Schema.STEPS). 이 앱의 형식 번호는 단계 수 + 1이다. */
    private final List<Schema.Step> steps;
    /** 다른 실행이 잡은 잠금을 기다리는 시간(D-130). 검사가 줄인다. */
    int waitMillis = 3000;
    /** 지난 저장이 쓰거나 지운 행 수. 검사가 본다. */
    private int written;

    public SqliteDataStore(Path folder, Clock clock) {
        this(folder, clock, Schema.STEPS);
    }

    /** 옮기는 단계를 바꿔 끼운다. 검사가 옮기다 실패하는 단계를 넣는다(E-STORE-11). */
    SqliteDataStore(Path folder, Clock clock, List<Schema.Step> steps) {
        this.folder = folder;
        this.clock = clock;
        this.steps = steps;
    }

    /**
     * 파일이 없거나 표 없는 형식 번호 0 파일(첫 저장 도중 꺼진 파일)이면 FIRST_RUN이다. 먼저 읽기 전용으로 열어 형식 번호를 보고,
     * 읽을 수 없으면 파일을 건드리지 않고 UNREADABLE과 이유다(07 저장 형식).
     */
    @Override
    public LoadResult load() {
        Path file = folder.resolve(FILE);
        if (!Files.exists(file)) {
            return LoadResult.firstRun();
        }
        Integer version = null;
        try (Connection db = openToRead(file, waitMillis)) {
            db.setAutoCommit(false); // 읽는 동안 다른 실행이 저장해도 한 때의 값이다(06 21번).
            version = version(db);
            if (version == 0) {
                return hasTables(db) ? LoadResult.unreadable(Reason.NOT_DATA_FILE, version) : LoadResult.firstRun();
            }
            if (version > steps.size() + 1) {
                return LoadResult.unreadable(Reason.NEWER_VERSION, version);
            }
            if (version == steps.size() + 1) {
                return LoadResult.loaded(Rows.read(db, clock), version, false);
            }
        } catch (SQLiteException e) {
            return LoadResult.unreadable(e.getResultCode() == SQLiteErrorCode.SQLITE_NOTADB ? Reason.NOT_DATA_FILE
                    : Reason.READ_ERROR, version);
        } catch (SQLException | RuntimeException e) {
            return LoadResult.unreadable(Reason.READ_ERROR, version);
        }
        // 읽던 연결을 닫은 뒤에 옮긴다. 열려 있으면 그 읽기 잠금이 커밋을 막는다.
        return upgrade(version);
    }

    /**
     * 낮은 번호 파일을 같은 폴더의 planningpet.v{번호}.db로 복사하고(그 이름이 있으면 덮어쓰지 않는다) 트랜잭션 하나로 옮긴 뒤 읽는다.
     * 옮기다 실패하면 sqlite가 되돌려 파일은 옮기기 전 그대로이고 UNREADABLE(UPGRADE_FAILED)이다(07).
     */
    private LoadResult upgrade(int seen) {
        try (Connection db = openToWrite()) {
            // 잠금을 기다리는 사이 다른 실행이 옮겼으면 그 번호로 판단한다(07).
            int version = version(db);
            if (version > steps.size() + 1) {
                return LoadResult.unreadable(Reason.NEWER_VERSION, version);
            }
            boolean old = version < steps.size() + 1;
            if (old) {
                Path copy = folder.resolve("planningpet.v" + version + ".db");
                if (!Files.exists(copy)) {
                    // 잠근 채 자바로 파일을 열면 닫을 때 잠금이 풀리므로(07) sqlite가 읽은 바이트를 쓴다.
                    writeWhole(copy, db.unwrap(SQLiteConnection.class).serialize("main"));
                }
                Schema.upgrade(db, version, steps);
            }
            LoadResult result = LoadResult.loaded(Rows.read(db, clock), version, old); // 읽지 못하면 옮긴 것도 되돌린다.
            commit(db);
            return result;
        } catch (IOException | SQLException | RuntimeException e) {
            return LoadResult.unreadable(Reason.UPGRADE_FAILED, seen);
        }
    }

    /** 다른 이름에 다 쓴 뒤 이름을 바꾼다. 쓰다 실패하거나 꺼져도 잘린 파일이 file로 남지 않는다. */
    private static void writeWhole(Path file, byte[] bytes) throws IOException {
        Path writing = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(writing, bytes);
            Files.move(writing, file);
        } finally {
            Files.deleteIfExists(writing);
        }
    }

    @Override
    public boolean refresh(AppData data) {
        return refresh(data, waitMillis);
    }

    @Override
    public boolean refreshNow(AppData data) {
        return refresh(data, 0);
    }

    /** 잠금을 wait밀리초까지 기다린다. */
    private boolean refresh(AppData data, int wait) {
        Path file = folder.resolve(FILE);
        if (!Files.exists(file)) {
            return false;
        }
        try (Connection db = openToRead(file, wait)) {
            db.setAutoCommit(false); // 읽는 동안 다른 실행이 저장해도 한 때의 값이다(06 21번).
            AppData latest = current(db, 0);
            if (latest == null || Rows.of(latest).equals(Rows.of(data))) {
                return false;
            }
            data.restore(latest);
            return true;
        } catch (SQLException | IOException e) {
            return false; // 저장할 때 같은 까닭으로 실패하면 그때 알린다.
        }
    }

    @Override
    public TourState tour() {
        Path file = folder.resolve(FILE);
        if (!Files.exists(file)) {
            return null;
        }
        try (Connection db = openToRead(file, 0)) {
            db.setAutoCommit(false); // 두 값이 한 때의 것이다.
            return version(db) == steps.size() + 1 ? Rows.tour(db) : null;
        } catch (SQLException | RuntimeException e) {
            return null; // 0.5초 뒤 다시 읽는다.
        }
    }

    /** 쓰기 잠금을 잡고 최신 값을 data에 넣은 위에 edit를 적용해 달라진 행만 트랜잭션 하나로 쓴다(D-130). */
    @Override
    public void change(AppData data, Runnable edit) throws IOException {
        write(data, true, edit);
    }

    /** 파일과 다른 행만 트랜잭션 하나로 쓴다. 첫 저장은 표를 만드는 일도 같은 트랜잭션이다. */
    @Override
    public void save(AppData data) throws IOException {
        write(data, false, () -> { });
    }

    /** latest면 파일의 값을 data에 먼저 넣는다. 던지면 data는 edit 전 값이다. 커밋하지 않고 닫으면 sqlite가 되돌린다. */
    private void write(AppData data, boolean latest, Runnable edit) throws IOException {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new SaveFailure(e instanceof AccessDeniedException ? Kind.READONLY : Kind.OTHER, 0, e);
        }
        long began = System.nanoTime();
        long waited = -1;
        try (Connection db = openToWrite()) {
            waited = millisSince(began);
            AppData file = current(db, waited);
            if (file == null) {
                Schema.create(db);
            }
            AppData before = latest && file != null ? file : data.copy();
            data.restore(before);
            boolean committed = false;
            try {
                edit.run();
                int n = Rows.write(db, file == null ? Map.of() : Rows.of(file), Rows.of(data));
                commit(db);
                written = n;
                committed = true;
            } finally {
                if (!committed) {
                    data.restore(before);
                }
            }
        } catch (SQLException e) {
            throw new SaveFailure(kind(e), waited < 0 ? millisSince(began) : waited, e);
        }
    }

    private static long millisSince(long nanos) {
        return (System.nanoTime() - nanos) / 1_000_000;
    }

    /** 자세한 번호(SQLITE_BUSY_SNAPSHOT 같은 것)는 아래 8비트가 그 종류다. */
    private static Kind kind(SQLException e) {
        int code = e instanceof SQLiteException s ? s.getResultCode().code & 0xff : -1;
        if (code == SQLiteErrorCode.SQLITE_BUSY.code || code == SQLiteErrorCode.SQLITE_LOCKED.code) {
            return Kind.LOCKED;
        }
        if (code == SQLiteErrorCode.SQLITE_FULL.code) {
            return Kind.DISK_FULL;
        }
        boolean shut = code == SQLiteErrorCode.SQLITE_READONLY.code || code == SQLiteErrorCode.SQLITE_CANTOPEN.code
                || code == SQLiteErrorCode.SQLITE_PERM.code;
        return shut ? Kind.READONLY : Kind.OTHER;
    }

    /** 연 트랜잭션이 보는 파일의 값. 파일이 없었거나 표가 없으면(형식 번호 0) null이다. 형식 번호가 이 앱의 것이 아니면 쓰지 않는다(07). waited는 잠금을 기다린 시간이다. */
    private AppData current(Connection db, long waited) throws IOException, SQLException {
        int version = version(db);
        if (version != 0 && version != steps.size() + 1) {
            throw new SaveFailure(Kind.VERSION_CHANGED, waited, "켠 동안 파일의 형식 번호가 " + version + "로 바뀌었다");
        }
        try {
            return version == 0 ? null : Rows.read(db, clock);
        } catch (RuntimeException e) {
            throw new SaveFailure(Kind.OTHER, waited, e);
        }
    }

    /** 커밋만 한다. 이 드라이버의 commit()은 이어서 쓰기 잠금을 다시 잡아, 그것을 못 잡으면 저장했는데 실패로 알린다. */
    private static void commit(Connection db) throws SQLException {
        db.setAutoCommit(true);
    }

    int written() {
        return written;
    }

    /** 쓰기 잠금을 잡은 트랜잭션으로 연다(IMMEDIATE). 먼저 읽고 잠금을 올리면 두 실행이 서로 막아 바로 실패한다. */
    private Connection openToWrite() throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        config.setBusyTimeout(waitMillis);
        Connection db = config.createConnection("jdbc:sqlite:" + folder.resolve(FILE));
        try {
            db.setAutoCommit(false);
            return db;
        } catch (SQLException e) { // 잠금을 못 잡았다.
            db.close();
            throw e;
        }
    }

    /** 읽기 전용으로 연다. 저장 도중 꺼져 저널이 남았으면 sqlite가 되돌리도록 읽고 쓰기로 다시 연다(06 21번). */
    private static Connection openToRead(Path file, int wait) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setBusyTimeout(wait);
        config.setReadOnly(true);
        Connection db = config.createConnection("jdbc:sqlite:" + file);
        try {
            version(db);
            return db;
        } catch (SQLiteException e) {
            db.close();
            if (e.getResultCode() != SQLiteErrorCode.SQLITE_READONLY_ROLLBACK) {
                throw e;
            }
            config.setReadOnly(false);
            return config.createConnection("jdbc:sqlite:" + file);
        }
    }

    /** 파일의 형식 번호(PRAGMA user_version). 표를 만들기 전은 0이다. */
    static int version(Connection db) throws SQLException {
        try (Statement s = db.createStatement(); ResultSet r = s.executeQuery("PRAGMA user_version")) {
            return r.getInt(1);
        }
    }

    /** 표가 하나라도 있으면 참이다. 형식 번호 0인데 표가 있으면 다른 프로그램의 sqlite 파일이다. */
    private static boolean hasTables(Connection db) throws SQLException {
        try (Statement s = db.createStatement(); ResultSet r = s.executeQuery("SELECT count(*) FROM sqlite_master")) {
            return r.getInt(1) > 0;
        }
    }
}
