package planningpet.app.model;

/**
 * 06 21번 load의 결과. 읽었으면 data가, 읽을 수 없으면 reason이 있다. 화면 글은 못 읽음 창 app.view.UnreadableDialog가 갖는다(05). version은
 * 파일의 형식 번호(올렸으면 올리기 앞, 보지 못했으면 null)이고 upgraded는 이 실행이 올렸는지다. 둘은 사용 기록에만 쓴다.
 */
public record LoadResult(Status status, AppData data, Reason reason, Integer version, boolean upgraded) {
    public enum Status { LOADED, FIRST_RUN, UNREADABLE }

    /** 읽을 수 없는 이유(07 저장 형식). */
    public enum Reason {
        /** 앱보다 높은 형식 번호. 새 버전의 플래닝펫에서 만든 파일이다(T-STORE-4). */
        NEWER_VERSION,
        /** sqlite 파일이 아니거나, 형식 번호 0인데 표가 있는 다른 프로그램의 sqlite 파일이다(T-STORE-3). */
        NOT_DATA_FILE,
        /** 낮은 형식 번호의 파일을 옮기다 실패했다. 파일은 옮기기 전 그대로다. */
        UPGRADE_FAILED,
        /** 파일을 읽다 오류가 났다. */
        READ_ERROR
    }

    public static LoadResult loaded(AppData data) { return loaded(data, null, false); }
    public static LoadResult loaded(AppData data, Integer version, boolean upgraded) { return new LoadResult(Status.LOADED, data, null, version, upgraded); }
    public static LoadResult firstRun() { return new LoadResult(Status.FIRST_RUN, null, null, null, false); }
    public static LoadResult unreadable(Reason reason) { return unreadable(reason, null); }
    public static LoadResult unreadable(Reason reason, Integer version) { return new LoadResult(Status.UNREADABLE, null, reason, version, false); }
}
