package planningpet.app.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.MemoryStore;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.usage.MemoryUsageLog;

/** 저장의 사용 기록(D-161, docs/data). 바뀐 것이 저장된 때만이고 앞 값은 파일의 최신 값이다. 한 파일을 읽은 두 실행 A와 B다. */
class SaveEventsTest {
    private static final String NOW = "2026-11-16T10:00";
    @TempDir
    Path folder;
    private Run a;
    private Run b;

    /** 데이터와 저장소 하나, 받은 기록. */
    private static final class Run {
        final MemoryUsageLog log;
        final PetController pets;

        Run(AppData data, DataStore store) {
            log = MemoryUsageLog.on(data, Apps.clock(NOW));
            AppController app = new AppController(data, store, e -> { });
            pets = new PetController(data, app);
        }
    }

    /** first를 저장하고 A와 B가 읽는다. */
    private void start(AppData first) throws IOException {
        new SqliteDataStore(folder, Apps.clock(NOW)).save(first);
        a = read();
        b = read();
    }

    private Run read() {
        SqliteDataStore store = new SqliteDataStore(folder, Apps.clock(NOW));
        return new Run(store.load().data(), store);
    }

    /** 저장이 늘 실패하는 실행. */
    private static Run failing(AppData data) {
        MemoryStore store = new MemoryStore();
        store.failing = true;
        return new Run(data, store);
    }

    /** 둘째 펫만이고 다른 앱이 먼저 데려왔으면 없다. 이름은 쳤는지만이다. */
    @Test
    void adopted() throws IOException {
        start(new AppData(Apps.clock(NOW)));
        a.pets.choose(PetKind.CAT, "", false);
        a.pets.adopt(PetKind.DOG, " ");
        b.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(Map.of("pet_kind", "dog", "name_given", false)), a.log.all("pet_adopted"));
        assertEquals(List.of(), b.log.all("pet_adopted"));
        Run one = new Run(Apps.data(NOW), new MemoryStore());
        one.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(Map.of("pet_kind", "dog", "name_given", true)), one.log.all("pet_adopted"));
        Run full = failing(Apps.data(NOW));
        full.pets.adopt(PetKind.DOG, "초코");
        assertEquals(List.of(), full.log.all("pet_adopted"));
    }
}
