package planningpet.app.controller;

/**
 * 06 22번 "변경의 결과". failed는 저장에 실패해 되돌렸는가이다. value는 최신 값에서 바뀐 것이고, 바뀐 것이 없거나 되돌렸으면 null이다. 이미 끝낸
 * 일처럼 저장은 되고 바뀐 것이 없는 길과 저장할 것이 없어 change를 부르지 않은 길은 둘 다 failed가 거짓이고 value가 null이다.
 */
public record Change<T>(boolean failed, T value) {
    /** 저장할 것이 없어 change를 부르지 않았다. */
    public static <T> Change<T> none() {
        return new Change<>(false, null);
    }

    /** 최신 값에서 바뀐 것이 저장되었다. */
    public boolean changed() {
        return value != null;
    }
}
