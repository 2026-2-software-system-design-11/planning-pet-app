package planningpet.home.view;

import java.util.regex.Pattern;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import planningpet.app.model.AppData;
import planningpet.home.model.HomeEvents;
import planningpet.home.model.HomeEvents.Outcome;

/** 빠른 추가 칸에 쓴 글 하나의 처음과 끝을 기록한다(docs/data/events-c.md). 글은 남기지 않는다. */
final class QuickCompose {
    private static final Pattern URL = Pattern.compile("https?://|www\\.", Pattern.CASE_INSENSITIVE);
    private final AppData data;
    private final JTextField field;
    /** 쓰기 시작한 때(nanoTime). 쓰는 중이 아니면 null이다. */
    private Long since;
    private int longest;

    QuickCompose(AppData data, JTextField field) {
        this.data = data;
        this.field = field;
    }

    /** 칸의 글이 바뀌었다. 한글 조합은 글을 뺐다가 다시 넣으므로 지운 것은 지금 사건 뒤에 본다. */
    void edited() {
        if (!field.getText().isBlank()) {
            if (since == null) {
                since = System.nanoTime();
                longest = 0;
            }
            longest = Math.max(longest, length());
        } else if (since != null) {
            SwingUtilities.invokeLater(() -> {
                if (field.getText().isBlank()) {
                    ended(Outcome.CLEARED);
                }
            });
        }
    }

    /** 쓰던 글이 outcome으로 끝났다. 칸이 비었으면 지운 것이다. 쓰는 중이 아니면 아무것도 하지 않는다. */
    void ended(Outcome outcome) {
        if (since == null) {
            return;
        }
        boolean cleared = field.getText().isBlank();
        int len = cleared ? longest : length();
        long seconds = seconds();
        since = null;
        data.usage().record(() -> HomeEvents.composeEnded(cleared ? Outcome.CLEARED : outcome, len, seconds));
    }

    /** 쓰던 글의 꼴. */
    HomeEvents.Typing typing() {
        String text = field.getText();
        return new HomeEvents.Typing(length(), URL.matcher(text).find(), text.chars().anyMatch(Character::isDigit),
                since == null || text.isBlank() ? null : seconds());
    }

    private long seconds() {
        return (System.nanoTime() - since) / 1_000_000_000L;
    }

    private int length() {
        return field.getText().codePointCount(0, field.getText().length());
    }
}
