package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.WindowListener;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.OnboardingEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.usage.MemoryUsageLog;

/** 고르기 창의 바로 시작, Enter, 닫기. 번호는 docs/porting/pick.md 2절의 E-PWIN. 지금은 11-16 10:00, 첫 실행이다. */
class PickDialogStartTest {
    private final AppData data = new AppData(Clock.fixed(
            LocalDateTime.of(2026, 11, 16, 10, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
    /** 저장, 오류 창의 글, 창 닫기, 고른 뒤 알림을 일어난 차례로 적는다. */
    private final List<String> calls = new ArrayList<>();
    private boolean failing;
    private final AppController app = new AppController(data, new DataStore() {
        public LoadResult load() { return LoadResult.firstRun(); }
        public void save(AppData d) throws IOException {
            if (failing) {
                throw new IOException("디스크가 찼다");
            }
            calls.add("저장");
        }
    }, calls::add);
    private final PickDialog pick = new PickDialog();

    PickDialogStartTest() {
        pick.close = () -> calls.add("닫기");
        pick.onStart(new PetController(data, app), data, joined -> calls.add("고름"));
    }

    private List<String> pets() {
        return data.getPets().stream().map(p -> p.getKind() + " " + p.getName()).toList();
    }

    @Test
    void ePwin1StartWithEmptyName() {
        pick.dog.doClick();
        pick.start.doClick();
        assertEquals(List.of("DOG 바둑이"), pets());
        assertEquals(PetKind.DOG, data.getActiveKind());
        assertEquals(List.of("저장", "닫기", "고름"), calls);
    }

    /** 예시로 둘러보기(docs/porting/examples.md C5b E-PICK-12, pick.md E-PWIN-3). */
    @Test
    void ePick12Examples() {
        failing = true;
        pick.examples.doClick();
        assertEquals(List.of(), pets());
        assertEquals(List.of(0, 0), List.of(data.getBook().getTasks().size(), data.getSampleIds().size()));
        assertEquals(List.of("반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요."), calls);
        failing = false;
        calls.clear();
        pick.examples.doClick();
        assertEquals(List.of("CAT 나비"), pets());
        assertEquals(List.of(21, 21), List.of(data.getBook().getTasks().size(), data.getSampleIds().size()));
        assertEquals(List.of("저장", "닫기", "고름"), calls);
    }

    @Test
    void ePwin4SaveFailedKeepsWindow() {
        failing = true;
        pick.dog.doClick();
        pick.start.doClick();
        assertEquals(List.of(), pets());
        assertEquals(List.of("반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요."), calls);
        failing = false;
        pick.start.doClick();
        assertEquals(List.of("DOG 바둑이"), pets());
        assertEquals(List.of("반려동물 고르기 저장에 실패해서 바꾸기 전으로 돌렸어요.", "저장", "닫기", "고름"), calls);
    }

    @Test
    void ePwin2EnterIsStart() {
        JRootPane root = new JRootPane();
        pick.into(root);
        JPanel holder = new JPanel();
        holder.add(root);
        holder.addNotify(); // 창 없이 보이는 부품으로 만든다. 기본 버튼은 보일 때만 눌린다.
        pick.name.setText("콩");
        KeyStroke enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
        assertFalse(pick.name.getActionMap().get(pick.name.getInputMap().get(enter)).isEnabled(), "칸의 Enter는 꺼져 있다");
        Action press = root.getActionMap().get(root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(enter));
        KeyEvent key = new KeyEvent(pick.name, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n');
        assertTrue(SwingUtilities.notifyAction(press, enter, key, root, 0));
        holder.removeNotify();
        assertEquals(List.of("CAT 콩"), pets());
        assertEquals(List.of("저장", "닫기", "고름"), calls);
    }

    @Test
    void ePwin5CloseButtonOnly() {
        WindowListener listener = pick.onClose(() -> calls.add("닫았다"));
        listener.windowClosed(null);
        assertEquals(List.of(), calls, "바로 시작 뒤의 dispose");
        listener.windowClosing(null);
        assertEquals(List.of("닫았다"), calls);
        assertEquals(List.of(), pets());
    }

    /** 800x500 화면에 뜬 고르기 창. */
    private MemoryUsageLog shown() {
        MemoryUsageLog log = MemoryUsageLog.on(data, Clock.systemDefaultZone());
        pick.record(data.usage(), OnboardingEvents.Reason.START_OVER);
        pick.shown(new Rectangle(800, 500), 1.5);
        assertEquals(Map.of("reason", "start_over", "screen_w", 800L, "screen_h", 500L, "scale_pct", 150L), log.only("onboarding_shown"));
        return log;
    }

    @Test
    void eventsOfShown() {
        shown();
    }

    private static Map<String, Object> finished(String outcome, String kind, boolean named) {
        return Map.of("outcome", outcome, "pet_kind", kind, "name_given", named);
    }

    /** 저장에 실패하면 창이 남아 다시 누르고, 저장되면 창이 닫힌다(#790). 이름은 남기지 않는다. */
    @Test
    void eventsOfPick() {
        MemoryUsageLog log = shown();
        failing = true;
        pick.name.setText("  ");
        pick.examples.doClick();
        failing = false;
        pick.dog.doClick();
        pick.name.setText("콩");
        pick.start.doClick();
        assertEquals(List.of(finished("save_failed", "cat", false), finished("start", "dog", true)),
                log.without("seconds", "onboarding_finished"));
    }

    @Test
    void eventsOfExamples() {
        MemoryUsageLog log = shown();
        pick.examples.doClick();
        pick.closeIfPicked(data, () -> { });
        assertEquals(List.of(finished("examples", "cat", false)), log.without("seconds", "onboarding_finished"));
    }

    @Test
    void eventsOfClose() {
        MemoryUsageLog log = shown();
        pick.onClose(() -> { }).windowClosed(null);
        pick.onClose(() -> { }).windowClosing(null);
        assertEquals(List.of(finished("closed", "cat", false)), log.without("seconds", "onboarding_finished"));
    }

    /** 다른 실행이 먼저 골랐다. 보이지 않은 창은 남기지 않는다. */
    @Test
    void eventsOfOtherApp() {
        MemoryUsageLog log = shown();
        data.addPet(new PetState(PetKind.DOG, "초코"));
        data.setActiveKind(PetKind.DOG);
        pick.start.doClick();
        assertEquals(List.of(finished("other_app_first", "cat", false)), log.without("seconds", "onboarding_finished"));
        PickDialog hidden = new PickDialog();
        hidden.record(data.usage(), OnboardingEvents.Reason.START_OVER);
        hidden.closeIfPicked(data, () -> { });
        assertEquals(1, log.all("onboarding_finished").size());
    }

    @Test
    void ePwin6Window() {
        JRootPane root = new JRootPane();
        pick.into(root);
        assertSame(pick.panel, root.getContentPane());
        assertSame(pick.start, root.getDefaultButton());
        assertEquals("플래닝펫 시작", PickDialog.TITLE);
    }
}
