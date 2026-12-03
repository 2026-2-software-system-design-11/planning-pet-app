package planningpet.usage.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 사용 기록 하나의 값(D-159). */
class EventTest {
    private enum Place { HOME, SCHEDULE_LIST }

    private static final LocalDate DAY = LocalDate.of(2026, 12, 4);

    @Test
    void keepsPlainValuesInOrder() {
        Event e = Event.of("task_completed").with("sample", true).with("points", 10).with("list", Place.SCHEDULE_LIST)
                .with("due", DAY).with("task_ref", Ref.task("t1"));
        assertEquals("task_completed", e.name());
        assertEquals(List.of("sample=true", "points=10", "list=schedule_list", "due=2026-12-04", "task_ref=Ref[TASK]"),
                e.props().entrySet().stream().map(Map.Entry::toString).toList());
    }

    @Test
    void nullsAreNotWritten() {
        Event e = Event.of("x").with("a", (Place) null).with("b", (LocalDate) null).with("c", Ref.series(null))
                .with("d", (List<?>) null);
        assertEquals(Map.of(), e.props());
    }

    @Test
    void collectionsHoldOnlyPlainValues() {
        Ref ref = Ref.task("t1");
        assertEquals(List.of("home", 3L, 4L, ref), Event.of("x").with("many", List.of(Place.HOME, 3, 4L, ref)).props().get("many"));
        for (Object bad : new Object[] {"자소서 초안", 1.5, true, DAY, List.of(1)}) {
            assertThrows(IllegalArgumentException.class, () -> Event.of("x").with("many", List.of(bad)), bad.toString());
        }
        assertThrows(IllegalArgumentException.class, () -> Event.of("x").with("many", Collections.singletonList(null)));
    }

    @Test
    void longCollectionsKeepTheFirst200AndTheTotal() {
        Event e = Event.of("x").with("many", IntStream.range(0, 201).boxed().toList());
        assertEquals(List.of(200, 199L, 201L), List.of(((List<?>) e.props().get("many")).size(),
                ((List<?>) e.props().get("many")).get(199), e.props().get("many_total")));
        assertEquals(List.of("many"), List.copyOf(Event.of("x").with("many", Collections.nCopies(200, 1)).props().keySet()));
    }

    @Test
    void valuesDoNotChangeLater() {
        List<Object> many = new ArrayList<>(List.of(1));
        Event first = Event.of("x").with("many", many);
        many.add(2);
        first.with("more", 1);
        assertEquals(Map.of("many", List.of(1L)), first.props());
        assertThrows(UnsupportedOperationException.class, () -> first.props().put("a", "b"));
        assertThrows(UnsupportedOperationException.class, () -> ((List<?>) first.props().get("many")).clear());
    }

    @Test
    void namesAndKeysAreSmallLettersDigitsAndUnderscores() {
        assertEquals("a1_b", Event.of("a1_b").name());
        for (String bad : new String[] {null, "", "A", "1a", "_a", "a b", "할일", "a-b", "a\n"}) {
            assertThrows(IllegalArgumentException.class, () -> Event.of(bad), bad);
            assertThrows(IllegalArgumentException.class, () -> Event.of("x").with(bad, 1), bad);
            assertThrows(IllegalArgumentException.class, () -> Event.of("x").with(bad, (Place) null), bad);
        }
    }

    @Test
    void codeTakesOnlyCodeLetters() {
        String longest = "a".repeat(200);
        for (String ok : new String[] {"planningpet.app.Main$1:12", "Mac_OS-15.1+a", longest}) {
            assertEquals(ok, Event.of("x").code("k", ok).props().get("k"));
        }
        for (String bad : new String[] {null, "", "자소서 초안", "a b", "/Users/a", "a\n", longest + "a", "me@a"}) {
            assertEquals("other", Event.of("x").code("k", bad).props().get("k"), bad);
        }
    }

    /** 글을 받는 길은 code 하나다. */
    @Test
    void onlyCodeTakesText() {
        assertEquals(List.of("code"), Stream.of(Event.class.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers()))
                .filter(m -> List.of(m.getParameterTypes()).lastIndexOf(String.class) > 0).map(Method::getName).toList());
        assertTrue(Arrays.stream(Event.class.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers()))
                .flatMap(m -> Arrays.stream(m.getParameterTypes())).noneMatch(t -> t == Object.class || t == CharSequence.class));
    }
}
