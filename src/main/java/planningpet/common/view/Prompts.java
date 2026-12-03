package planningpet.common.view;

import java.util.function.IntSupplier;
import planningpet.app.model.AppData;
import planningpet.app.model.PromptEvents;
import planningpet.app.model.PromptEvents.Answer;
import planningpet.app.model.PromptEvents.Prompt;
import planningpet.usage.model.Ref;

/** 묻는 창의 답을 기록한다(docs/data/events-f.md). */
public final class Prompts {
    private Prompts() {
    }

    /** show로 창을 띄우고 고른 단추의 번호를 돌려준다(창을 닫으면 -1). answers는 단추 차례의 뜻이고 item은 사려던 아이템, dialog는 물은 일정 창이다(없으면 null). */
    public static int ask(AppData data, Prompt prompt, Enum<?> item, Ref dialog, IntSupplier show, Answer... answers) {
        long from = System.nanoTime();
        int chosen = show.getAsInt();
        long seconds = (System.nanoTime() - from) / 1_000_000_000L;
        data.usage().record(() -> PromptEvents.answered(prompt, chosen < 0 ? Answer.CLOSED : answers[chosen], seconds, item, dialog));
        return chosen;
    }
}
