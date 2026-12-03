package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.DataStore;
import planningpet.app.model.LoadResult;
import planningpet.common.view.Motion;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetFace;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;

/** 표정의 상황 세기(D-127, 06 35번). 움직임 시계는 손으로 옮긴다. */
class PetMoodTest {
    private final long[] now = {0};
    private final Bubble bubble = new Bubble();

    @AfterEach
    void off() {
        PetMood.use(null);
    }

    private PetMood mood(AppData data) {
        PetMood m = new PetMood(data, bubble, new Motion(() -> now[0], false));
        PetMood.use(m);
        return m;
    }

    /** T-FACE-7: 레벨이 오른 펫만 그 말이 말풍선에 있는 동안 반짝 눈이다. */
    @Test
    void tFace7LevelUpWhileLineShows() {
        AppData data = Apps.data("2026-11-18T12:00");
        data.addPet(new PetState(PetKind.DOG, "바둑이"));
        PetMood m = mood(data);
        data.pet(PetKind.CAT).setExp(130);
        bubble.say("잘했어! 레벨이 올랐어. 이제 Lv.3");
        data.changed();
        assertEquals(PetFace.LEVEL_UP, PetMood.face(PetKind.CAT, false));
        assertNull(m.pick(PetKind.DOG, false));
        bubble.say("잘했어! +10P");
        data.changed();
        assertNull(m.pick(PetKind.CAT, false));
    }

    /** 그날 처음 열면 지난 일이 있을 때 3초 걱정하고, 새 말은 말 길이만큼 입이 움직인다. */
    @Test
    void briefingWorriesThreeSecondsAndTalks() {
        AppData data = Apps.data("2026-11-18T12:00", task("빨래", d(17)).task());
        PetMood m = mood(data);
        bubble.setBriefedDay(d(18));
        bubble.say("오늘은 할 일이 없어.");
        data.changed();
        assertEquals(PetFace.WORRY, m.pick(PetKind.CAT, true));
        assertTrue(PetMood.talk());
        now[0] = 3_000_000_000L;
        assertEquals(PetFace.CURIOUS, m.pick(PetKind.CAT, true));
        assertNull(m.pick(PetKind.CAT, false));
        assertFalse(PetMood.talk());
    }

    /** 저장에 실패한 날을 다음 저장이 센 것은 브리핑이 아니라 걱정하지 않는다(E-BRF-8, D-134). */
    @Test
    void lateCountDoesNotWorry() {
        AppData data = Apps.data("2026-11-18T12:00", task("빨래", d(17)).task());
        PetMood m = mood(data);
        data.setLastOpenDay(d(18));
        data.changed();
        assertNull(m.pick(PetKind.CAT, false));
        bubble.setBriefedDay(d(18));
        data.changed();
        assertEquals(PetFace.WORRY, m.pick(PetKind.CAT, false));
    }

    /** 지난 일이 있는 11-18에 세는 저장이 실패한 앱. 그 뒤 저장은 된다. 표정은 앱의 말풍선에 건다. */
    private AppController missedOpen() {
        AppData data = Apps.data("2026-11-18T12:00", task("빨래", d(17)).task());
        data.setLastOpenDay(d(17));
        boolean[] failing = {true};
        AppController app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) throws IOException {
                if (failing[0]) {
                    throw new IOException("디스크가 찼다");
                }
            }
        }, e -> { });
        PetMood.use(new PetMood(data, app.getBubble(), new Motion(() -> now[0], false)));
        app.onWindowShown();
        failing[0] = false;
        assertEquals(d(17), data.getLastOpenDay());
        return app;
    }

    /** E-BRF-8: 실패한 날을 다음 저장이 세면 걱정하지 않는다(D-134). */
    @Test
    void E_BRF_8_lateCountInAppDoesNotWorry() {
        assertTrue(missedOpen().change("할 일 추가", () -> { }));
        assertNull(PetMood.face(PetKind.CAT, false));
    }

    /** E-BRF-8: 실패한 날에 다시 열어 세면 브리핑이라 걱정한다(D-134). */
    @Test
    void E_BRF_8_reopenedBriefingWorries() {
        missedOpen().onWindowShown();
        assertEquals(PetFace.WORRY, PetMood.face(PetKind.CAT, false));
    }

    /** T-LIVE-14: 다른 앱이 먼저 연 것을 읽고 3초가 지나 열어도 이 앱의 브리핑부터 3초 걱정한다. 그날 다시 열면 걱정하지 않는다. */
    @Test
    void T_LIVE_14_ownBriefingAfterRead() {
        AppData data = Apps.data("2026-11-18T12:00", task("빨래", d(17)).task());
        data.setLastOpenDay(d(17));
        AppController app = new AppController(data, new DataStore() {
            public LoadResult load() { return LoadResult.firstRun(); }
            public void save(AppData d) { }
            public boolean refreshNow(AppData d) {
                d.setLastOpenDay(d(18));
                return true;
            }
        }, e -> { });
        PetMood.use(new PetMood(data, app.getBubble(), new Motion(() -> now[0], false)));
        app.peek();
        assertNull(PetMood.face(PetKind.CAT, false));
        now[0] = 3_200_000_000L;
        app.onWindowShown();
        assertEquals(PetFace.WORRY, PetMood.face(PetKind.CAT, false));
        now[0] = 6_300_000_000L;
        app.onWindowShown();
        assertNull(PetMood.face(PetKind.CAT, false));
    }

    /** T-FACE-9: 단계가 오르면 1초 동안 옛 단계 그림이 커지며 반짝이고 끝에서 새 단계다. 움직임 줄이기이면 없다. */
    @Test
    void tFace9StageFlash() {
        AppData data = Apps.data("2026-11-18T12:00");
        Motion clock = new Motion(() -> now[0], false);
        PetMood.use(new PetMood(data, bubble, clock));
        data.pet(PetKind.CAT).setExp(240); // 레벨 4, 단계 2
        data.changed();
        assertEquals(Motion.FRAME, clock.delay(), "반짝임은 지나가는 움직임 틱");
        now[0] = 1_199_000_000L;
        clock.tick();
        assertEquals(Motion.FRAME, clock.delay(), "돌아오기까지 1.2초 동안 16ms 틱");
        now[0] = 1_200_000_000L;
        clock.tick();
        assertEquals(0, clock.delay(), "1.2초에 끝나 틱이 선다(숨쉬기 칸이 없는 시계)");
        now[0] = 500_000_000L;
        assertEquals(0.5, PetMood.flash(PetKind.CAT), 1e-9);
        assertEquals(1, PetMood.flashFrom());
        assertTrue(top(data, 0.5) < top(data, 1.5) - 3, "커진 옛 그림");
        now[0] = 1_000_000_000L;
        assertEquals(-1, PetMood.flash(PetKind.CAT));
        data.pet(PetKind.CAT).setExp(750);
        data.changed();
        now[0] = 1_300_000_000L;
        data.pet(PetKind.CAT).setExp(749); // 반짝이는 중에 단계가 내려가면 바로 멈춘다
        data.changed();
        assertEquals(-1, PetMood.flash(PetKind.CAT));
        PetMood.use(new PetMood(data, bubble, new Motion(() -> now[0], true)));
        data.pet(PetKind.CAT).setExp(750); // 레벨 7, 단계 3
        data.changed();
        assertEquals(-1, PetMood.flash(PetKind.CAT));
    }

    /** T-FACE-16: 반짝임이 끝나면 새 단계 그림이 1.12배로 나타나 200ms 동안 제 크기로 돌아온다. */
    @Test
    void tFace16SettleAfterFlash() {
        AppData data = Apps.data("2026-11-18T12:00");
        mood(data);
        data.pet(PetKind.CAT).setExp(240);
        data.changed();
        now[0] = 1_000_000_000L;
        assertEquals(Motion.STAGE_FLASH_GROW, PetFlash.grow(PetKind.CAT), 1e-9);
        now[0] = 1_100_000_000L;
        double mid = PetFlash.grow(PetKind.CAT);
        assertTrue(mid > 1 && mid < Motion.STAGE_FLASH_GROW, "사이 " + mid);
        now[0] = 1_200_000_000L;
        assertEquals(1, PetFlash.grow(PetKind.CAT), 1e-9);
    }

    /** 시계를 sec초로 두고 1단계 높이로 그린 펫의 진한 외곽선 위 끝. 1.5초에는 반짝임이 끝나 새 단계를 1단계 배율로 그린다. */
    private int top(AppData data, double sec) {
        now[0] = (long) (sec * 1e9);
        BufferedImage im = new BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        PetFlash.draw(g, data.activePet(), 0, 150, 280, 200, s -> s == 1 ? 1 : PetRigArt.sitScale(PetKind.CAT, s, 0.57), null);
        g.dispose();
        return IntStream.range(0, 300 * 300).filter(i -> dark(im.getRGB(i % 300, i / 300))).findFirst().orElse(0) / 300;
    }

    /** 리그 외곽선처럼 진한 칠(빛과 별은 아니다). */
    private static boolean dark(int argb) {
        return (argb >>> 24) >= 128 && (argb >> 16 & 255) < 140 && (argb >> 8 & 255) < 100;
    }

    /** 움직임 줄이기: 걱정할 일이 없으면 걱정 끝 다시 그리기는 없고, 입 끝 다시 그리기는 말 길이(1.12초) 뒤다. */
    @Test
    void reducedRedrawsWhenTalkEnds() {
        AppData data = Apps.data("2026-11-18T12:00");
        PetMood m = new PetMood(data, bubble, new Motion(() -> now[0], true));
        bubble.setBriefedDay(d(18));
        bubble.say("오늘 할 일 1개 남았어.");
        data.changed();
        assertFalse(m.worryEnd.isRunning());
        assertEquals(1140, m.talkEnd.getInitialDelay());
        assertTrue(m.talkEnd.isRunning());
    }
}
