package planningpet.pet.controller;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import planningpet.app.controller.AppController;
import planningpet.app.controller.Change;
import planningpet.app.model.AppData;
import planningpet.app.model.Examples;
import planningpet.pet.model.PetEvents;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.PetTalk;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Situation;
import planningpet.pet.model.Slot;
import planningpet.pet.model.Wardrobe;
import planningpet.pet.model.WearId;
import planningpet.reward.model.Level;

/**
 * 펫 controller(06 28번, 30번, 07). 반려동물 고르기, 데려오기, 고른 펫 바꾸기, 화살표, 이름, 자세, 꾸미기 적용을 받아 22번 change로
 * 감싼다(docs/porting/pet-controller.md, docs/porting/character.md, choose의 examples 인자는 docs/porting/examples.md C5b).
 */
public final class PetController {
    private final AppData data;
    private final AppController app;
    private final PetTalk talk;

    public PetController(AppData data, AppController app) {
        this.data = data;
        this.app = app;
        this.talk = new PetTalk(data);
    }

    /** 떠 있는 캐릭터 창이 다른 실행의 저장을 읽는다(06 28번, D-157). 잠겨 있으면 다음에 읽는다. */
    public void latest() {
        app.peek();
    }

    /** D-27: 앞뒤 공백을 지우고 10자까지, 비우면 고양이는 나비, 강아지는 바둑이. choose, adopt, rename이 같이 쓴다. */
    static String nameOf(PetKind kind, String name) {
        String n = name.strip();
        // 06 읽는 법: 글자 수는 코드 포인트로 센다. 프로토타입은 UTF-16 단위로 잘라 이모지가 반쪽만 남았다.
        String picked = n.codePointCount(0, n.length()) > 10 ? n.substring(0, n.offsetByCodePoints(0, 10)) : n;
        return !picked.isEmpty() ? picked : PetState.defaultName(kind);
    }

    /**
     * UC-17. 첫 펫을 넣고 고른다. 최신 값에 펫이 이미 있으면 아무것도 하지 않는다(06 22번, D-130). examples면 예시로 둘러보기이고 같은 change 안에서 오늘과 이번 주에
     * 맞춘 예시 일정과 시작한 날(D-153)을 넣어 저장에 실패하면 함께 되돌아간다(D-74, 06 31번). 말하지 않는다(첫 말은 15번 FIRST_RUN).
     * 결과는 만든 펫의 종류다(06 22번).
     */
    public Change<PetKind> choose(PetKind kind, String name, boolean examples) {
        return app.make("반려동물 고르기", () -> {
            if (!data.getPets().isEmpty()) {
                return null;
            }
            data.addPet(new PetState(kind, nameOf(kind, name)));
            data.setActiveKind(kind);
            if (examples) {
                Examples.fill(data);
                data.setTourDay(data.today());
            }
            return kind;
        });
    }

    /**
     * UC-20(D-48). 그 종류가 없으면 펫을 만들어 넣고 고르며, 새 펫이 ADOPTED를 메인과 나의 방 말풍선에 말한다(D-56, D-62). 이미 있으면
     * 아무것도 하지 않는다. 저장하는 사이 다른 실행이 그 종류를 데려왔으면 이름, 경험치, 고른 펫을 바꾸지 않는다. 결과는 데려온 종류다(06 22번).
     */
    public Change<PetKind> adopt(PetKind kind, String name) {
        if (data.pet(kind) != null) {
            return Change.none();
        }
        return app.make("펫 데려오기", () -> {
            if (data.pet(kind) != null || data.getPets().isEmpty()) { // 다른 실행이 처음부터 시작했으면 첫 펫은 고르기 창이 만든다(D-153)
                return null;
            }
            PetState pet = new PetState(kind, nameOf(kind, name));
            data.addPet(pet);
            data.setActiveKind(kind);
            String line = talk.say(Situation.ADOPTED, pet);
            app.say(line, null);
            app.sayInRoom(line);
            app.spoke(PetEvents.Spoken.ADOPTED, PetEvents.Balloon.HOME);
            app.spoke(PetEvents.Spoken.ADOPTED, PetEvents.Balloon.ROOM);
            return kind;
        }, made -> data.usage().record(() -> PetEvents.adopted(made, name)));
    }

    /**
     * UC-21(D-48). 그 종류의 펫이 있고 지금 고른 펫이 아니면 고르고, 새 펫이 SELECTED를 말한다(D-62). 그 말은 오늘 목록을 따라 다시
     * 세면 USUAL이 된다(06 16번 다시 세기). 없거나 이미 고른 펫이면 아무것도 하지 않는다. 결과는 앞의 고른
     * 펫이고, 최신 값에서 이미 고른 펫이면 바뀐 것이 없다(06 22번). via는 기록에만 쓴다.
     */
    public Change<PetKind> select(PetKind kind, PetEvents.Via via) {
        if (data.pet(kind) == null || data.activePet().getKind() == kind) {
            return Change.none();
        }
        return app.make("고른 펫 바꾸기", () -> {
            if (data.pet(kind) == null) { // 다른 실행이 처음부터 시작했다(D-153)
                return null;
            }
            PetKind from = data.activePet().getKind();
            data.setActiveKind(kind);
            app.say(talk.say(Situation.SELECTED), data.today());
            app.spoke(PetEvents.Spoken.SELECTED, PetEvents.Balloon.HOME);
            return from == kind ? null : from;
        }, from -> data.usage().record(() -> PetEvents.selected(kind, via)));
    }

    /** UC-21 화살표(D-80). pets 차례에서 앞(-1)이나 다음(+1) 펫을 고르고 끝에서 처음으로 돈다. 고르기와 말은 select와 같다. */
    public Change<PetKind> step(int delta) {
        List<PetState> all = data.getPets();
        if (all.isEmpty()) { // 프로토타입은 펫이 없으면 ArithmeticException이다(docs/porting/character.md E-PET-26)
            return Change.none();
        }
        return select(all.get(Math.floorMod(all.indexOf(data.activePet()) + delta, all.size())).getKind(), PetEvents.Via.ARROW);
    }

    /**
     * UC-23(D-57). D-27 규칙으로 이름을 바꾸고 그 펫이 RENAMED를 메인 말풍선에 말한다(D-62). 고른 펫이 아니면 홈에 없어 말하지 않는다.
     * name이 null이면 칸을 건드리지 않은 것이라 최신 이름이 남는다(S249). 종류는 바꾸지 않는다. 결과는 앞의 이름이다.
     */
    public Change<String> rename(PetKind kind, String name) {
        if (data.pet(kind) == null) { // 그 종류의 펫이 없으면 select처럼 아무것도 하지 않는다. 프로토타입은 NullPointerException이다(E-PET-25)
            return Change.none();
        }
        return app.make("펫 이름 바꾸기", () -> {
            PetState pet = data.pet(kind);
            if (pet == null) { // 다른 실행이 처음부터 시작했다(D-153)
                return null;
            }
            String from = pet.getName();
            if (name != null) {
                pet.setName(nameOf(kind, name));
            }
            if (data.getActiveKind() == kind) {
                app.say(talk.say(Situation.RENAMED, pet), null);
                app.spoke(PetEvents.Spoken.RENAMED, PetEvents.Balloon.HOME);
            }
            return from.equals(pet.getName()) ? null : from;
        }, from -> data.usage().record(() -> PetEvents.renamed(kind, name)));
    }

    /** UC-22(D-50). 다섯 자세 가운데 하나일 때만 바꾼다. 다섯 밖의 값은 Pose로 넘길 수 없어 null이 그 자리이고 아무것도 하지 않는다. 결과는 앞의 자세다. */
    public Change<Pose> pose(PetKind kind, Pose pose) {
        PetState pet = data.pet(kind);
        if (pose == null || pet == null) {
            return Change.none();
        }
        return app.make("자세 고르기", () -> {
            Pose from = pet.getPose();
            pet.setPose(pose); // 다른 실행이 처음부터 시작했으면 데이터에 없는 펫이다(D-153)
            return data.pet(kind) == null || from == pose ? null : from;
        }, from -> data.usage().record(() -> PetEvents.posed(kind, pose, from)));
    }

    /**
     * 06 28번(D-51) 꾸미기 적용. 결과는 앞의 장신구다(06 22번). 입혀 보기 전의 worn과 다른 칸만 chosen으로 바꾼다(D-131). 값이 null인 칸은 안 입음이다
     * (프로토타입과 같다). 그 펫의 레벨(10번)에서 열리지 않았거나 칸이 맞지 않는 장신구의 칸은 저장된 값이 남는다(S306). 프로토타입과 일부러
     * 다름: 프로토타입은 빼서 캐릭터 창의 "꾸미기 적용"이 켜진 채 남았다(docs/porting/README.md 4절 S8g).
     */
    public Change<Map<Slot, WearId>> applyWear(PetKind kind, Map<Slot, WearId> worn, Map<Slot, WearId> chosen,
            PetEvents.WearVia via) {
        if (data.pet(kind) == null) {
            return Change.none();
        }
        return app.make("펫 꾸미기", () -> {
            PetState pet = data.pet(kind);
            if (pet == null) { // 다른 실행이 처음부터 시작했다(D-153)
                return null;
            }
            int level = Level.of(pet.getExp()).getLevel();
            Map<Slot, WearId> saved = Map.copyOf(pet.getWear());
            Map<Slot, WearId> wear = new EnumMap<>(Slot.class);
            for (Slot slot : Slot.values()) {
                WearId w = chosen.get(slot);
                boolean open = w != null && Wardrobe.slotOf(w) == slot && Wardrobe.opensAt(w) <= level;
                WearId next = w == worn.get(slot) || w != null && !open ? saved.get(slot) : w;
                if (next != null) {
                    wear.put(slot, next);
                }
            }
            pet.setWear(wear);
            return saved.equals(wear) ? null : saved;
        }, from -> data.usage().record(() -> PetEvents.wearApplied(kind, data.pet(kind).getWear(), via)));
    }
}
