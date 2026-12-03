package planningpet.app.model;

/** 예시로 둘러보기(06 31번, D-153). */
public final class Tour {
    private Tour() {
    }

    /**
     * 둘러보는 중인가. 시작한 앱 날짜가 오늘이고 남은 예시(고치지 않은 것)가 있다. 시작한 날이 없으면(바로 시작, 예시를 지움, 옛 데이터)
     * 아니다.
     */
    public static boolean on(AppData data) {
        return data.today().equals(data.getTourDay()) && !Examples.samples(data).isEmpty();
    }
}
