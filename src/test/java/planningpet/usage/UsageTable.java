package planningpet.usage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 사용 기록 폴더를 표로 찍는다. 앱에 싣지 않는다. 폴더의 자리와 속성의 값은 찍지 않는다.
 * {@code java -cp build/classes/java/test planningpet.usage.UsageTable <usage 폴더>}
 */
public final class UsageTable {
    private UsageTable() {
    }

    public static void main(String[] args) throws IOException {
        lines(Path.of(args[0])).forEach(System.out::println);
    }

    /** 실행마다 한 줄, 다음에 이벤트마다 한 줄. 나누는 글은 탭이다. */
    static List<String> lines(Path folder) throws IOException {
        Map<String, Integer> counts = new TreeMap<>();
        Stream.Builder<String> out = Stream.builder();
        out.add(String.join("\t", "run", "outcome", "events", "missing", "lost", "dropped"));
        for (Path p : runs(folder)) {
            UsageFile f = UsageFile.read(p);
            f.events().forEach(e -> counts.merge(String.valueOf(e.get("e")), 1, Integer::sum));
            Object lost = f.end() == null ? "" : f.end().get("lost");
            out.add(Stream.of(p.getFileName(), f.outcome(), f.events().size(), f.missing().size(), lost, f.dropped())
                    .map(String::valueOf).collect(Collectors.joining("\t")));
        }
        counts.forEach((name, n) -> out.add(name + "\t" + n));
        return out.build().toList();
    }

    /** 줄이다 멈춰 원본이 남은 .gz는 읽지 않는다. */
    private static List<Path> runs(Path folder) throws IOException {
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(p -> p.getFileName().toString().matches("run-.*\\.jsonl(\\.gz)?"))
                    .filter(p -> !p.toString().endsWith(".gz") || Files.notExists(Path.of(p.toString().replaceFirst("\\.gz$", "")))).sorted().toList();
        }
    }
}
