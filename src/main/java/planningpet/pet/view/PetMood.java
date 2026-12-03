package planningpet.pet.view;

import java.awt.Window;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.common.view.Motion;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;

/**
 * 앱에 하나인 펫 표정의 상황(D-127). 데이터 변경마다 레벨이 오른 펫과 그 말, 그날 처음 열기(브리핑), 새 말을 움직임 시계의 시각으로
 * 적어 두고, 그릴 때 앱 시계와 함께 `PetFace`로 표정을 고른다. 걸지 않았으면 표정은 늘 자세의 얼굴이다.
 */
public final class PetMood {
    private static PetMood current;
    private final AppData data;
    private final Bubble bubble;
    private final Motion motion;
    private final Map<PetKind, Level> levels = new EnumMap<>(PetKind.class);
    /** 걱정과 입이 끝나는 때 앱의 창을 모두 한 번 다시 그린다. 따로 건다. */
    final Timer worryEnd = redraw();
    final Timer talkEnd = redraw();
    private PetKind leveled;
    private int leveledLines;
    private String leveledLine;
    private LocalDate briefed;
    private long briefAt = Long.MIN_VALUE;
    private int lines;
    private long lineAt = Long.MIN_VALUE;
    private String line = "";
    private PetKind staged;
    private int fromStage;
    private long stagedAt = Long.MIN_VALUE;

    public PetMood(AppData data, Bubble bubble, Motion motion) {
        this.data = data;
        this.bubble = bubble;
        this.motion = motion;
        briefed = bubble.getBriefedDay();
        lines = bubble.getNewLines();
        data.getPets().forEach(p -> levels.put(p.getKind(), Level.of(p.getExp())));
        data.onChange(this::sync);
    }

    /** 펫 kind의 단계 반짝임 진행(0에서 1, STAGE_FLASH 동안). 없거나 끝났거나 움직임 줄이기이면 -1이다. */
    public static double flash(PetKind kind) {
        double s = current == null || kind != current.staged || current.motion.reduced() ? -1 : current.since(current.stagedAt);
        return s >= 0 && s * 1000 < Motion.STAGE_FLASH ? s * 1000 / Motion.STAGE_FLASH : -1;
    }

    /** 반짝임 뒤 새 단계 그림이 제 크기로 돌아오는 진행(0에서 1, STAGE_SETTLE 동안). 아니면 -1이다. */
    public static double settle(PetKind kind) {
        double ms = current == null || kind != current.staged || current.motion.reduced() ? -1 : current.since(current.stagedAt) * 1000;
        return ms >= Motion.STAGE_FLASH && ms < Motion.STAGE_FLASH + Motion.STAGE_SETTLE ? (ms - Motion.STAGE_FLASH) / Motion.STAGE_SETTLE : -1;
    }

    /** 반짝이는 동안 그리는 옛 단계. */
    public static int flashFrom() {
        return current == null ? 1 : current.fromStage;
    }

    /** 앱의 상황으로 건다. null이면 뗀다. */
    public static void use(PetMood m) {
        current = m;
    }

    /** 펫 kind의 지금 표정(따라보는 중이면 curious). 걸지 않았으면 null(자세의 얼굴)이다. */
    public static String face(PetKind kind, boolean curious) {
        return current == null ? null : current.pick(kind, curious);
    }

    /** 고른 펫의 입이 지금 talk_o인가(홈과 일정관리 말풍선의 새 말). */
    public static boolean talk() {
        return current != null && PetFace.mouthOpen(current.since(current.lineAt), current.line, current.motion.reduced());
    }

    String pick(PetKind kind, boolean curious) {
        LocalDate today = data.today();
        boolean levelUp = kind == leveled && bubble.getNewLines() == leveledLines && Objects.equals(bubble.getLine(), leveledLine);
        return PetFace.pick(new PetFace.Cue(levelUp, PetFace.worry(since(briefAt), data.getBook().getTasks(), today), curious,
                data.now().toLocalTime(), PetFace.allDone(data.getBook(), today)));
    }

    /** 다른 실행의 값을 읽었다. 오른 레벨과 단계는 그 앱의 말이라 적어 두기만 한다(D-127 (1)과 (7), D-157). */
    public void read() {
        levels(false);
    }

    /** 레벨을 적는다. 이 앱에서(here) 올랐으면 반짝 눈과 단계 반짝임을 시작한다. */
    private void levels(boolean here) {
        for (PetState p : data.getPets()) {
            Level now = Level.of(p.getExp());
            Level before = levels.put(p.getKind(), now);
            if (here && before != null && now.getLevel() > before.getLevel()) {
                leveled = p.getKind();
                leveledLines = bubble.getNewLines();
                leveledLine = bubble.getLine();
            }
            if (here && before != null && now.getStage() > before.getStage()) { // 단계 반짝임(D-127 (7))
                staged = p.getKind();
                fromStage = before.getStage();
                stagedAt = motion.now();
                motion.rush(Motion.STAGE_FLASH + Motion.STAGE_SETTLE); // 반짝임과 돌아오기는 지나가는 움직임이라 펫 칸을 매 틱 다시 그린다
            } else if (before != null && now.getStage() < before.getStage() && p.getKind() == staged) { // 체크를 풀면 반짝임도 멈춘다
                stagedAt = Long.MIN_VALUE;
            }
        }
    }

    /** 데이터 변경: 레벨이 오른 펫, 그날 처음 열기, 새 말을 적고 표정이 끝나는 때에 창을 다시 그린다. */
    void sync() {
        levels(true);
        if (!Objects.equals(briefed, bubble.getBriefedDay())) {
            briefed = bubble.getBriefedDay();
            briefAt = motion.now();
        }
        if (bubble.getNewLines() != lines) {
            lines = bubble.getNewLines();
            line = bubble.getLine() == null ? "" : bubble.getLine();
            lineAt = motion.now();
        }
        // 움직임 줄이기에는 숨쉬기 다시 그리기가 없어 걱정(걱정할 일이 있을 때만)과 입이 끝나는 때에 따로 한 번씩 다시 그린다.
        if (PetFace.worry(since(briefAt), data.getBook().getTasks(), data.today())) {
            later(worryEnd, PetFace.WORRY_SECONDS - since(briefAt));
        }
        if (since(lineAt) < PetFace.talkSeconds(line)) {
            later(talkEnd, PetFace.talkSeconds(line) - since(lineAt));
        }
    }

    private static Timer redraw() {
        Timer t = new Timer(0, e -> List.of(Window.getWindows()).forEach(Window::repaint));
        t.setRepeats(false);
        return t;
    }

    /** timer를 left초와 20ms 뒤에 한 번 울린다. */
    private static void later(Timer timer, double left) {
        timer.stop();
        timer.setInitialDelay((int) Math.round(left * 1000) + 20);
        timer.start();
    }

    /** at부터 지난 초. 없었으면 무한대다. */
    private double since(long at) {
        return at == Long.MIN_VALUE ? Double.POSITIVE_INFINITY : (motion.now() - at) / 1e9;
    }
}
