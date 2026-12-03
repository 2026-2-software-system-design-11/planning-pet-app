package planningpet.usage.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 저장의 이름과 기록의 값. */
class SaveNamesTest {
    private static final Pattern CONSTANT = Pattern.compile("static final String ([A-Z_]+) = \"([^\"]+)\"");
    private static final Pattern CALL = Pattern.compile("\\b(?:change|make|set)\\((?:\"([^\"]+)\"|([A-Z_]+)),");

    /** controller가 저장에 붙이는 이름이 모두 값 하나로 옮겨지고, 값마다 쓰는 곳이 있다. */
    @Test
    void everySaveHasAName() throws IOException {
        Set<SaveNames> used = EnumSet.of(SaveNames.OTHER);
        List<Path> files;
        try (Stream<Path> all = Files.walk(Path.of("src/main/java"))) {
            files = all.filter(p -> p.toString().endsWith("Controller.java")).toList();
        }
        for (Path p : files) {
            String source = Files.readString(p);
            Map<String, String> constants = new HashMap<>();
            CONSTANT.matcher(source).results().forEach(m -> constants.put(m.group(1), m.group(2)));
            Matcher m = CALL.matcher(source);
            while (m.find()) {
                String what = m.group(1) != null ? m.group(1) : constants.get(m.group(2));
                assertNotNull(what, p + " " + m.group());
                used.add(SaveNames.of(what));
                assertEquals(false, SaveNames.of(what) == SaveNames.OTHER, p + " " + what);
            }
        }
        assertEquals(EnumSet.allOf(SaveNames.class), used);
    }

    @Test
    void unknownTextIsOther() {
        assertEquals(List.of(SaveNames.OTHER, SaveNames.OTHER, SaveNames.TASK_COMPLETE),
                List.of(SaveNames.of("토익 공부"), SaveNames.of(null), SaveNames.of("할 일 완료")));
    }
}
