package planningpet.schedule.model;

/** 일정 입력 창의 칸. label은 오류가 나는 칸의 이름이고 나머지는 null이다. */
public enum FormField {
    KIND(null), TITLE("제목"), CATEGORY(null), DATE(null), PERIOD(null), DUE("마감"), START("시작 시각"), MINUTES("걸리는 시간"),
    MEMO("메모"), REPEAT("반복"), REPEAT_END(null);

    public final String label;

    FormField(String label) {
        this.label = label;
    }
}
