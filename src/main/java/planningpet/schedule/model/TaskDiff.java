package planningpet.schedule.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 06 22번 "변경의 결과". 변경 하나가 최신 값의 일정에서 더하고 지우고 고친 것이다. 모두 그때의 사본이라 뒤에 바뀌지 않는다. 다른 앱이 지운 일을 되살린 것은
 * 더한 것이다.
 */
public record TaskDiff(List<Task> added, List<Task> removed, List<Edit> edited) {
    public static final TaskDiff NONE = new TaskDiff(List.of(), List.of(), List.of());

    /** 고친 일의 앞과 뒤. */
    public record Edit(Task before, Task after) {
    }

    /** edit를 하고 바뀐 것을 잰다. */
    public static TaskDiff of(TaskBook book, Runnable edit) {
        Map<String, Task> before = copies(book);
        edit.run();
        Map<String, Task> after = copies(book);
        List<Edit> edited = new ArrayList<>();
        before.forEach((id, t) -> {
            if (after.containsKey(id) && !t.sameAs(after.get(id))) {
                edited.add(new Edit(t, after.get(id)));
            }
        });
        return new TaskDiff(after.values().stream().filter(t -> !before.containsKey(t.getId())).toList(),
                before.values().stream().filter(t -> !after.containsKey(t.getId())).toList(), List.copyOf(edited));
    }

    private static Map<String, Task> copies(TaskBook book) {
        Map<String, Task> out = new LinkedHashMap<>();
        book.getTasks().forEach(t -> out.put(t.getId(), t.copy()));
        return out;
    }

    public boolean isEmpty() {
        return added.isEmpty() && removed.isEmpty() && edited.isEmpty();
    }

    /** 바뀐 것이 없으면 null. */
    public TaskDiff orNull() {
        return isEmpty() ? null : this;
    }
}
