package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.usage.MemoryUsageLog;

/** 펫 데려오기 창의 사용 기록(docs/data/events-e.md). */
@ExtendWith(ThemeOn.class)
class AdoptEventsTest {
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, e -> { });
    private final MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
    private final PetScreen room = new PetScreen(data, app, new PetController(data, app));
    private int shown;

    /** 취소와 창 닫기, 저장 실패, 다시 띄운 창에서 데려오기가 닫힘마다 하나다. 펫이 다 있어 뜨지 않은 창은 없다. */
    @Test
    void closed() {
        room.showAdopt = (d, pane) -> d.cancel.doClick(0);
        room.openAdopt();
        room.showAdopt = (d, pane) -> pane.setValue(null);
        room.openAdopt();
        room.showAdopt = (d, pane) -> {
            store.failing = shown++ == 0;
            d.ok.doClick(0);
        };
        room.openAdopt();
        room.openAdopt();
        assertEquals(outcomes("cancel", "cancel", "save_failed", "adopted"), log.all("adopt_dialog_closed"));
    }

    /** 창이 열린 사이 다른 앱이 데려왔으면 데려온 것이 아니다. */
    @Test
    void otherAppFirst() {
        room.showAdopt = (d, pane) -> {
            data.addPet(new PetState(PetKind.DOG, "초코"));
            d.ok.doClick(0);
        };
        room.openAdopt();
        assertEquals(outcomes("other_app_first"), log.all("adopt_dialog_closed"));
    }

    /** 창이 열린 사이 다른 앱이 처음부터 시작해 펫이 하나도 없으면 데려오지 않고 창이 다시 뜬다. */
    @Test
    void otherAppStartedOver() {
        room.showAdopt = (d, pane) -> {
            data.clearPets();
            (shown++ == 0 ? d.ok : d.cancel).doClick(0);
        };
        room.openAdopt();
        assertEquals(outcomes("other_app_first", "cancel"), log.all("adopt_dialog_closed"));
        assertEquals(List.of(), data.getPets());
    }

    private static List<Map<String, Object>> outcomes(String... names) {
        return Stream.of(names).map(name -> Map.<String, Object>of("outcome", name)).toList();
    }
}
