package planningpet.app.model;

import java.io.IOException;

/** 저장하지 못한 까닭의 종류(06 21번). 화면에는 쓰지 않는다. */
public final class SaveFailure extends IOException {
    /** 다른 실행이 잠금, 디스크 가득, 쓸 수 없는 파일이나 폴더, 켠 동안 바뀐 형식 번호, 그 밖. */
    public enum Kind { LOCKED, DISK_FULL, READONLY, VERSION_CHANGED, OTHER }

    private final Kind kind;
    private final long waitMillis;

    public SaveFailure(Kind kind, long waitMillis, Exception cause) {
        super(cause);
        this.kind = kind;
        this.waitMillis = waitMillis;
    }

    public SaveFailure(Kind kind, long waitMillis, String message) {
        super(message);
        this.kind = kind;
        this.waitMillis = waitMillis;
    }

    public Kind kind() { return kind; }

    /** 쓰기 잠금을 잡거나 못 잡기까지 걸린 시간. 그 앞에서 실패했으면 0이다. */
    public long waitMillis() { return waitMillis; }
}
