package planningpet.pet.view;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.function.IntToDoubleFunction;
import planningpet.common.view.Motion;
import planningpet.common.view.Theme;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.reward.model.Level;

/** 체크한 화면의 펫(홈 펫 카드, 일정관리 펫)을 그린다. 단계가 오른 직후면 단계 반짝임이다(D-127, design-system.md 11절 "펫 표정"). */
public final class PetFlash {
    private PetFlash() {
    }

    /**
     * 펫 p를 (x, ground)에 상자 box x scale(단계)로 그린다. 반짝임 중이면 옛 단계 그림이 반짝 눈으로 `STANDARD` 곡선을 따라 1.12배까지
     * 커지고 뒤에 흰 빛이, 둘레에 별 넷이 반짝이며, 끝나면 새 단계 그림이 200ms에 제 크기로 돌아온다. 아니면 상황 표정과 입이다. gaze가 있으면 그쪽을 따라본다(null은 안 봄).
     */
    public static void draw(Graphics2D g, PetState p, double t, double x, double ground, double box, IntToDoubleFunction scale,
            PetGaze gaze) {
        boolean look = gaze != null && gaze.on();
        double f = PetMood.flash(p.getKind());
        int stage = f >= 0 ? PetMood.flashFrom() : Level.of(p.getExp()).getStage();
        double size = box * scale.applyAsDouble(stage) * grow(p.getKind());
        double top = ground - size * PetRigArt.heightRatio(p.getKind(), stage, p.getPose());
        double glow = f >= 0 ? Math.sin(Math.PI * f) : 0;
        if (glow > 0) {
            float r = (float) (box * 0.6);
            Graphics2D lg = (Graphics2D) g.create();
            lg.setPaint(new RadialGradientPaint((float) x, (float) (ground + top) / 2, r, new float[] {0, 1},
                    new Color[] {new Color(255, 255, 255, (int) (178 * glow)), new Color(255, 255, 255, 0)},
                    MultipleGradientPaint.CycleMethod.NO_CYCLE));
            lg.fill(new Ellipse2D.Double(x - r, (ground + top) / 2 - r, 2 * r, 2 * r));
            lg.dispose();
        }
        PetRigArt.drawAt(g, p.getKind(), stage, p.getPose(), p.getWear().values(), t, 99, x, ground, size,
                f >= 0 ? PetFace.LEVEL_UP : PetMood.face(p.getKind(), look), PetMood.talk(), look ? gaze.x() : 0, look ? gaze.y() : 0);
        // 머리 끝 왼쪽 위, 오른쪽 위, 몸 양옆(가로는 그린 크기, 세로는 그린 높이의 배). 가로 0.3배라 홈 카드 칸 안이다
        double[][] at = {{-0.3, 0}, {0.3, -0.04}, {-0.3, 0.55}, {0.3, 0.62}};
        for (int i = 0; f >= 0 && i < at.length; i++) {
            double q = Math.max(0, Math.min(1, (f * Motion.STAGE_FLASH - 150 * i) / (Motion.STAGE_FLASH - 450)));
            star(g, x + at[i][0] * size, top + at[i][1] * (ground - top), box * 0.09 * Math.sin(Math.PI * q));
        }
    }

    /** 펫 kind의 배율: 반짝임 동안 1에서 1.12로 커지고, 뒤 200ms에 새 단계 그림이 1.12에서 1로 돌아온다. 둘 다 `STANDARD` 곡선이다. */
    static double grow(PetKind kind) {
        double f = PetMood.flash(kind), s = PetMood.settle(kind);
        return 1 + (Motion.STAGE_FLASH_GROW - 1) * (f >= 0 ? Motion.standard(f) : s >= 0 ? 1 - Motion.standard(s) : 0);
    }

    /** 가운데 (cx, cy), 반지름 r의 `SPARK` 색 네 갈래 별. */
    static void star(Graphics2D g, double cx, double cy, double r) {
        Path2D s = new Path2D.Double();
        s.moveTo(cx, cy - r);
        for (int i = 1; i < 8; i++) { // 끝 넷과 그 사이의 안쪽 점 넷
            double d = i % 2 == 0 ? r : r * 0.3;
            s.lineTo(cx + d * Math.sin(Math.PI / 4 * i), cy - d * Math.cos(Math.PI / 4 * i));
        }
        s.closePath();
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        sg.setColor(Theme.SPARK);
        sg.fill(s);
        sg.dispose();
    }
}
