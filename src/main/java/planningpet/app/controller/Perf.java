package planningpet.app.controller;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import planningpet.app.model.AppData;
import planningpet.app.model.PerfEvents;
import planningpet.app.model.PerfEvents.Op;

/** 일마다 걸린 시간을 모은다(docs/data/events-g.md perf_summarized). 화면 스레드에서만 부른다. 기록하지 않으면 모으지 않고, 모으다 난 오류는 밖으로 나가지 않는다(D-161). */
public final class Perf {
    private final AppData data;
    private final Map<Op, Times> times = new EnumMap<>(Op.class);
    /** 요약할 차례를 기다리는 일. */
    private final Set<Op> due = EnumSet.noneOf(Op.class);

    /** 걸린 시간(백만분의 1초)의 모음. */
    private static final class Times {
        private int[] micros = new int[16];
        private int size;

        void add(long nanos) {
            if (size == micros.length) {
                micros = Arrays.copyOf(micros, size * 2);
            }
            micros[size++] = (int) Math.min(Integer.MAX_VALUE, nanos / 1000);
        }

        int[] sorted() {
            int[] all = Arrays.copyOf(micros, size);
            Arrays.sort(all);
            return all;
        }
    }

    Perf(AppData data) {
        this.data = data;
    }

    /** 하는 데 nanos가 걸렸다. */
    void add(Op op, long nanos) {
        data.usage().safely(() -> times.computeIfAbsent(op, o -> new Times()).add(nanos));
    }

    /** run을 부르고 걸린 시간을 모은다. 던진 것은 세지 않고 그대로 나간다. */
    public <T> T time(Op op, Supplier<T> run) {
        long from = System.nanoTime();
        T made = run.get();
        add(op, System.nanoTime() - from);
        return made;
    }

    /** 부를 때마다 run의 시간을 모은다. */
    public Runnable timed(Op op, Runnable run) {
        return () -> time(op, () -> {
            run.run();
            return null;
        });
    }

    /** 지금까지 모은 일을 요약할 차례에 넣는다. */
    public void due() {
        data.usage().safely(() -> due.addAll(times.keySet()));
    }

    /** 차례가 된 일 하나를 요약해 남기고 비운다. 없으면 아무것도 하지 않는다. */
    public void next() {
        if (!due.isEmpty()) {
            data.usage().safely(this::one);
        }
    }

    private void one() {
        Op op = due.iterator().next();
        due.remove(op);
        int[] micros = times.remove(op).sorted();
        data.usage().record(() -> PerfEvents.summarized(data, op, micros));
    }

    /** 모은 것을 모두 요약해 남긴다. */
    void all() {
        data.usage().safely(() -> {
            due.addAll(times.keySet());
            while (!due.isEmpty()) {
                one();
            }
        });
    }
}
