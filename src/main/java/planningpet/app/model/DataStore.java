package planningpet.app.model;

import java.io.IOException;

/** 데이터 파일을 읽고 쓴다(06 21번). sqlite 구현은 app.store.SqliteDataStore다(07 저장 형식, D-111). */
public interface DataStore {
    /** 읽은 데이터, 첫 실행(파일 없음), 읽을 수 없음(이유와 함께) 가운데 하나. */
    LoadResult load();

    /**
     * 다른 실행이 저장한 최신 값을 data에 넣는다(06 21번). 값이 달라졌으면 참이고, 읽지 못하면 그대로 두고 거짓이다. 기본은 다른 실행이 없는
     * 저장소의 것이다.
     */
    default boolean refresh(AppData data) {
        return false;
    }

    /** 잠금을 기다리지 않는 refresh. 잠겨 있으면 그대로 두고 거짓이다(06 21번, D-145). */
    default boolean refreshNow(AppData data) {
        return refresh(data);
    }

    /** 파일에 저장된 TourState. 잠금을 기다리지 않는다. 파일이 없거나 읽지 못하면 null이다(06 21번, D-153). 기본은 다른 실행이 없는 저장소의 것이다. */
    default TourState tour() {
        return null;
    }

    /**
     * 앱의 저장(06 22번, D-130). 다른 실행이 먼저 저장한 값을 data에 넣고 edit를 적용해 쓴다. 쓰지 못하면 IOException이고, 그때와 edit가
     * 예외를 던질 때 data는 edit 전 값이다. 기본은 다른 실행이 없는 저장소의 것이다.
     */
    default void change(AppData data, Runnable edit) throws IOException {
        AppData before = data.copy();
        boolean saved = false;
        try {
            edit.run();
            save(data);
            saved = true;
        } finally {
            if (!saved) {
                data.restore(before);
            }
        }
    }

    /** 저장소를 data와 같게 만든다. 쓰지 못하면 IOException이다. */
    void save(AppData data) throws IOException;
}
