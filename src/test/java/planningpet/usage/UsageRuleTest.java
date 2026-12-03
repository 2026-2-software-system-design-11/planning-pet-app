package planningpet.usage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 소스를 읽어 사용 기록의 규칙을 본다(docs/data/README.md). */
class UsageRuleTest {
    /** Event.code로 글을 적는 파일. 코드가 정한 글(클래스 이름과 자리)만 넘긴다. 늘리면 무엇을 넘기는지 여기에 적는다. RunEvents는 Java의 os.version, os.arch, java.version, user.language다. */
    private static final Set<String> CODE = Set.of("Usage.java", "RunEvents.java");
    /** 이벤트를 만들지 않고 이름만 견주는 파일. FileUsageLog는 창을 숨기면 바로 쓴다. 늘리면 왜 견주는지 여기에 적는다. */
    private static final Set<String> READS = Set.of("window_hidden FileUsageLog.java");
    private static final Pattern TITLE = Pattern.compile("\n## ([a-z0-9_]+)\n");
    private static final Pattern EVENT = Pattern.compile("Event\\.of\\(\"([a-z0-9_]+)\"\\)");
    private static final Pattern PROP = Pattern.compile("\\.(?:with|code)\\(\\s*\"([a-z0-9_]+)\"");

    private static Map<Path, String> read(String folder, String end) throws IOException {
        Map<Path, String> all = new TreeMap<>();
        try (Stream<Path> files = Files.walk(Path.of(folder))) {
            for (Path p : files.filter(f -> f.toString().endsWith(end)).toList()) {
                all.put(p, Files.readString(p));
            }
        }
        return all;
    }

    private static Set<String> found(Pattern pattern, String text) {
        Set<String> all = new TreeSet<>();
        for (Matcher m = pattern.matcher(text); m.find(); ) {
            all.add(m.group(1));
        }
        return all;
    }

    /** 기록하는 코드는 네트워크를 쓰지 않는다. */
    @Test
    void noNetwork() throws IOException {
        read("src/main/java/planningpet/usage", ".java").forEach((p, source) -> {
            for (String word : List.of("java.net", "javax.net", "java.rmi", "ProcessBuilder", "java.awt.Desktop", "SocketChannel")) {
                assertEquals(false, source.contains(word), p + " " + word);
            }
        });
    }

    /** 글을 적는 길을 부르는 파일은 정해 둔 것뿐이다. 이벤트를 만드는 파일에서 .code( 를 찾는다. */
    @Test
    void codeIsCalledOnlyWhereListed() throws IOException {
        Set<String> files = new TreeSet<>();
        read("src/main/java", ".java").forEach((p, source) -> {
            if (source.contains("usage.model.Event") && source.contains(".code(") || p.endsWith("Usage.java")) {
                files.add(p.getFileName().toString());
            }
        });
        assertEquals(CODE, files);
    }

    /** 남기는 이벤트와 속성이 모두 갈래 문서에 있다. */
    @Test
    void everyEventAndPropertyIsDocumented() throws IOException {
        String docs = String.join("\n", read("docs/data", ".md").values());
        Set<String> missing = new TreeSet<>();
        read("src/main/java", ".java").forEach((p, source) -> {
            found(EVENT, source).stream().filter(e -> !docs.contains("\n## " + e + "\n")).forEach(e -> missing.add(e + " " + p.getFileName()));
            if (!found(EVENT, source).isEmpty()) {
                found(PROP, source).stream().filter(k -> !Pattern.compile("\n\\|[^|]*`" + k + "`").matcher(docs).find())
                        .forEach(k -> missing.add(k + " " + p.getFileName()));
            }
        });
        assertEquals(Set.of(), missing);
    }

    /** 이벤트 이름 하나는 한 클래스가 만들고 한 갈래 문서에 있다. 이름을 넘겨 만드는 함수가 있어 이름의 글이 든 파일을 센다. */
    @Test
    void eachEventIsMadeInOnePlace() throws IOException {
        Map<String, Set<String>> titled = new TreeMap<>();
        Map<String, Set<String>> made = new TreeMap<>();
        Set<String> wrong = new TreeSet<>();
        read("docs/data", ".md").forEach((p, text) -> {
            Matcher m = TITLE.matcher(text);
            while (m.find()) {
                if (!titled.computeIfAbsent(m.group(1), k -> new TreeSet<>()).add(p.getFileName().toString())) {
                    wrong.add(m.group(1) + " 두 절 " + p.getFileName());
                }
            }
        });
        read("src/main/java", ".java").forEach((p, source) -> titled.keySet().stream()
                .filter(e -> source.contains('"' + e + '"') && !READS.contains(e + " " + p.getFileName()))
                .forEach(e -> made.computeIfAbsent(e, k -> new TreeSet<>()).add(p.toString())));
        titled.forEach((e, files) -> {
            Set<String> classes = made.getOrDefault(e, Set.of());
            if (files.size() != 1 || classes.size() != 1) {
                wrong.add(e + " " + files + " " + classes);
            }
        });
        assertEquals(Set.of(), wrong);
        assertEquals(true, titled.size() > 70, titled.size() + "개");
    }
}
