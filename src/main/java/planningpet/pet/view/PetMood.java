package planningpet.pet.view;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import planningpet.app.model.AppData;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;

/**
 * 앱에 하나인 펫 표정의 상황(D-127). 데이터 변경마다 레벨이 오른 펫과 그 말을 적어 두고, 그릴 때 앱 시계와 함께 `PetFace`로 표정을
 * 고른다. 걸지 않았으면 표정은 늘 자세의 얼굴이다.
 */
public final class PetMood {
    private static PetMood current;
    private final AppData data;
    private final Bubble bubble;
    private final Map<PetKind, Integer> levels = new EnumMap<>(PetKind.class);
    private PetKind leveled;
    private int leveledLines;
    private String leveledLine;

    public PetMood(AppData data, Bubble bubble) {
        this.data = data;
        this.bubble = bubble;
        data.getPets().forEach(p -> levels.put(p.getKind(), Level.of(p.getExp()).getLevel()));
        data.onChange(this::sync);
    }

    /** 앱의 상황으로 건다. null이면 뗀다. */
    public static void use(PetMood m) {
        current = m;
    }

    /** 펫 kind의 지금 표정(따라보는 중이면 curious). 걸지 않았으면 null(자세의 얼굴)이다. */
    public static String face(PetKind kind, boolean curious) {
        return current == null ? null : current.pick(kind, curious);
    }

    String pick(PetKind kind, boolean curious) {
        LocalDate today = data.today();
        boolean levelUp = kind == leveled && bubble.getNewLines() == leveledLines && Objects.equals(bubble.getLine(), leveledLine);
        return PetFace.pick(new PetFace.Cue(levelUp, false, curious, data.now().toLocalTime(), PetFace.allDone(data.getBook(), today)));
    }

    /** 데이터 변경: 레벨이 오른 펫과 그 말을 적는다. */
    void sync() {
        for (PetState p : data.getPets()) {
            Integer before = levels.put(p.getKind(), Level.of(p.getExp()).getLevel());
            if (before != null && Level.of(p.getExp()).getLevel() > before) {
                leveled = p.getKind();
                leveledLines = bubble.getNewLines();
                leveledLine = bubble.getLine();
            }
        }
    }
}
