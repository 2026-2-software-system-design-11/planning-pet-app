package planningpet.schedule.model;

/** 일정 입력 창에서 잘못된 칸 하나(06 2번 출력). id는 문장의 종류다. */
public record FieldError(Id id, String message) {
    /** 문장의 종류. 문장은 TaskDraft.validate가 쓴다. */
    public enum Id {
        TITLE_BLANK(FormField.TITLE), TITLE_LONG(FormField.TITLE),
        DUE_FIXED(FormField.DUE), DUE_BEFORE_START(FormField.DUE), DUE_BEFORE_TODAY(FormField.DUE), DUE_BEFORE_PLACED(FormField.DUE),
        START_AFTER_PLACED(FormField.DUE),
        START_MISSING(FormField.START), START_STEP_END(FormField.START), START_STEP(FormField.START), START_END(FormField.START),
        MINUTES_RANGE(FormField.MINUTES), MEMO_LONG(FormField.MEMO),
        REPEAT_PERIOD(FormField.REPEAT), REPEAT_NO_DAY(FormField.REPEAT), REPEAT_END_BEFORE(FormField.REPEAT),
        REPEAT_NO_COPY(FormField.REPEAT), REPEAT_TOO_MANY(FormField.REPEAT);

        public final FormField field;

        Id(FormField field) {
            this.field = field;
        }
    }

    /** "제목"처럼 입력 창의 칸 이름이다. */
    public String field() {
        return id.field.label;
    }
}
