package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.RepaintManager;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.common.view.Input;
import planningpet.common.view.Motion;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.pet.model.Bubble;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;
import planningpet.pet.model.PetState;
import planningpet.pet.view.PetMood;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;

/** 홈 펫 카드. 번호는 docs/porting/home.md S3m, S3n, S3o 2절. 기준 그림은 proto/petcard-*.png이고 글 띠를 덮었다. */
class PetCardTest {
    /** 2026-11-20 10:00의 앱 데이터에 기본 목걸이를 입은 펫 하나(고양이 나비, 강아지 바둑이)를 두고 고른다. */
    static AppData data(PetKind kind, int exp, Task... tasks) {
        AppData data = new AppData(Clock.fixed(Instant.parse("2026-11-20T01:00:00Z"), ZoneId.of("Asia/Seoul")), List.of(tasks),
                List.of());
        PetState p = new PetState(kind, kind == PetKind.CAT ? "나비" : "바둑이");
        p.setExp(exp);
        data.addPet(p);
        data.setActiveKind(kind);
        return data;
    }

    /** 시각 없는 할 일. due가 0보다 크면 11월 day부터 due까지의 기간 할 일이다. 끝냈으면 11/20에 끝냈다. */
    static Task task(String title, int day, int due, boolean done) {
        LocalDate d = LocalDate.of(2026, 11, day);
        LocalDate end = due > 0 ? LocalDate.of(2026, 11, due) : null;
        return new Task(title, 1, Kind.TASK, title, d, null, 30, "", false, Category.OTHER, null, null, end, end == null ? null : d,
                done, done ? LocalDate.of(2026, 11, 20) : null, 0, 0, null, null);
    }

    /** 고른 펫과 bubble의 펫 말을 그리는 카드. */
    static PetCard card(AppData data, Bubble bubble) {
        return new PetCard(data, bubble, () -> { });
    }

    /** w x h 카드를 그리고 오른쪽 정보 열과 말풍선의 글 띠를 자홍색으로 덮어 기준 그림과 견준다(S3n). */
    static void assertCovered(String name, PetCard c, int w, int h) throws IOException {
        Snap.layOut(c, w, h);
        BufferedImage img = new BufferedImage(w + 4, h + 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        c.paint(g);
        Rectangle f = new Rectangle(1, 1, w - 2, h - 4);
        Rectangle tile = PetCardArt.avatarRect(f);
        int x = tile.x + tile.width + PetCardArt.GAP;
        int iw = Math.max(40, f.x + f.width - 14 - x);
        int top = f.y + 12;
        g.setColor(new Color(0xFF00FF));
        g.fillRect(x - 1, top - 1, iw + 2, 35);
        g.fillRect(x - 1, top + 42, iw + 2, 20);
        if (c.periodText() != null) {
            g.fillRect(x - 1, top + 72, iw + 2, 16);
        }
        Rectangle b = c.bubbleBox;
        if (b != null) {
            g.fillRect(b.x + 26, b.y + 4, Math.max(0, b.width - 30), Math.max(0, b.height - 8));
        }
        g.dispose();
        Snap.assertLooksLikePrototype("petcard-" + name, img);
    }

    @Test
    void ePcard1CardSizes() throws IOException {
        PetCard c = card(data(PetKind.CAT, 0), new Bubble());
        assertEquals(new Dimension(330, 168), c.getPreferredSize());
        assertEquals(new Dimension(260, 148), c.getMinimumSize());
        // 이름 줄의 글은 덮은 띠 안이라 수로 본다(S3n E-PCOL-1).
        assertEquals(List.of("나비", "고양이", "Lv. 1"), List.of(c.nameText(), c.kindText(), c.levelText()));
        for (int[] s : new int[][] {{360, 240}, {300, 210}, {800, 500}}) {
            assertCovered("size-" + s[0] + "x" + s[1], c, s[0], s[1]);
        }
    }

    /**
     * 창 없이 그리면 시각 0이다(E-PCARD-1). 앱의 Motion 시계를 받으면 그 시각으로 그리고, 보이는 동안만 아바타 칸을 다시 그린다
     * (#721 BR-1, BR-2, 공용 시계로 옮김).
     */
    @Test
    void ePcard4Clock() throws IOException {
        PetCard c = card(data(PetKind.CAT, 0), new Bubble());
        long[] now = {0};
        Motion m = new Motion(() -> now[0], false);
        assertEquals(0.0, c.breath.t());
        c.motion(m);
        boolean[] shown = {true};
        c.breath.use(m, () -> shown[0]);
        for (double t : new double[] {1.3, 1e6}) {
            now[0] = (long) (t * 1e9);
            assertEquals(t, c.breath.t());
            assertCovered("time-" + t, c, 360, 240);
        }
        try (Input.Dirty d = Input.dirty()) {
            m.tick();
            Rectangle tile = PetCardArt.avatarRect(new Rectangle(1, 1, 358, 236));
            assertEquals(List.of(new Rectangle(tile.x, tile.y, tile.width + 2, tile.height + 2)), d.where());
            shown[0] = false;
            m.seen();
            assertEquals(0, m.delay());
        }
    }

    @Test
    void ePcard5OddSizes() throws IOException {
        AppData d = data(PetKind.CAT, 0);
        PetCard c = card(d, new Bubble());
        int[][] sizes = {{0, 0}, {4, 8}, {20, 20}, {120, 60}, {300, 100}, {1600, 300}, {360, 600}};
        double[] fill = {0, 0.7534, 0.7534, 0.7534, 0.7534, 0.7905, 0.7905};
        for (int i = 0; i < sizes.length; i++) {
            int w = sizes[i][0];
            int h = sizes[i][1];
            assertCovered("odd-" + w + "x" + h, c, w, h);
            if (w > 0) {
                Rectangle tile = PetCardArt.avatarRect(new Rectangle(1, 1, w - 2, h - 4));
                assertEquals(fill[i], PetCardArt.petFill(d.activePet(), tile), 0.00005);
            }
        }
    }

    /** 360x240 카드에 밥그릇 색(0x9ED9C0) 픽셀이 있는지. */
    private static boolean bowl(AppData d) {
        return Arrays.stream(Snap.pixels(Snap.paint(card(d, new Bubble()), 360, 240))).anyMatch(p -> p == 0xFF9ED9C0);
    }

    /** 360x240 카드에 Zzz 색(0x6C8EE0) 픽셀이 있는지. */
    private static boolean zzz(AppData d) {
        return Arrays.stream(Snap.pixels(Snap.paint(card(d, new Bubble()), 360, 240))).anyMatch(p -> p == 0xFF6C8EE0);
    }

    /** 저장된 자세로 그리고 그 자세의 높이 비율이 아바타 타일에 맞는다(character.md S8b E-PCARD-6). 자기는 앉은 채 Zzz다(D-124). */
    @Test
    void ePcard6SavedPose() {
        AppData d = data(PetKind.CAT, 0);
        Rectangle tile = PetCardArt.avatarRect(new Rectangle(1, 1, 358, 236));
        assertFalse(bowl(d));
        assertFalse(zzz(d));
        d.activePet().setPose(Pose.SLEEP);
        assertEquals(0.8, PetCardArt.petFill(d.activePet(), tile), 0.00005);
        assertTrue(zzz(d));
        d.activePet().setPose(Pose.EAT);
        assertEquals(0.7429, PetCardArt.petFill(d.activePet(), tile), 0.00005);
        assertTrue(bowl(d));
    }

    @Test
    void ePcard7ActivePetAndChange() throws IOException {
        AppData d = data(PetKind.CAT, 0);
        PetState dog = new PetState(PetKind.DOG, "바둑이");
        dog.setExp(240);
        d.addPet(dog);
        d.setActiveKind(PetKind.DOG);
        PetCard c = card(d, new Bubble());
        assertCovered("two-dog", c, 360, 240);
        List<JComponent> asked = new ArrayList<>();
        RepaintManager before = RepaintManager.currentManager(c);
        RepaintManager.setCurrentManager(new RepaintManager() {
            @Override
            public void addDirtyRegion(JComponent x, int a, int b, int w, int h) {
                asked.add(x);
            }
        });
        try {
            d.setActiveKind(PetKind.CAT);
            d.changed();
        } finally {
            RepaintManager.setCurrentManager(before);
        }
        assertEquals(List.of(c.expBar, c.doneBar, c), asked);
        assertCovered("size-360x240", c, 360, 240);
    }

    /** 경험치 막대는 아바타 타일 오른쪽(x)에 높이 6, top+34(y=47)에 놓인다(S3n E-PCOL-1). */
    @Test
    void ePcol1ExpBarPlace() {
        PetCard c = card(data(PetKind.CAT, 0), new Bubble());
        int[][] cases = {{360, 240, 143, 202}, {330, 168, 136, 179}, {300, 210, 126, 159}, {800, 500, 143, 642}, {120, 60, 107, 40}};
        for (int[] k : cases) {
            Snap.layOut(c, k[0], k[1]);
            assertEquals(new Rectangle(k[2], 47, k[3], 6), c.expBar.getBounds());
        }
    }

    @Test
    void ePcol5LevelAndExp() throws IOException {
        int[] exps = {49, 50, 210, 1599, 1600, 9999, -5};
        String[] texts = {"Lv. 1 경험치 49 / 50", "Lv. 2 경험치 0 / 80", "Lv. 3 경험치 80 / 110", "Lv. 9 경험치 329 / 330",
            "Lv. 10 최고 레벨", "Lv. 10 최고 레벨", "Lv. 1 경험치 -5 / 50"};
        double[] ratios = {0.98, 0, 80 / 110.0, 329 / 330.0, 1, 1, 0};
        for (int i = 0; i < exps.length; i++) {
            PetCard c = card(data(PetKind.CAT, exps[i]), new Bubble());
            assertEquals(texts[i], c.levelText() + " " + c.expText());
            assertEquals(ratios[i], c.expBar.ratio(), 1e-9);
            for (String size : new String[] {"360x240", "300x210"}) {
                String[] wh = size.split("x");
                assertCovered("col-exp" + exps[i] + "-" + size, c, Integer.parseInt(wh[0]), Integer.parseInt(wh[1]));
            }
        }
    }

    @Test
    void ePcol7Change() throws IOException {
        AppData d = data(PetKind.CAT, 0);
        PetCard c = card(d, new Bubble());
        d.activePet().setExp(210);
        assertEquals(0, c.expBar.ratio());
        d.changed();
        assertEquals(80 / 110.0, c.expBar.ratio(), 1e-9);
        assertEquals("Lv. 3", c.levelText());
        assertCovered("col-change-210", c, 360, 240);
    }

    private static PetCard named(PetKind kind, String name) {
        AppData d = data(kind, 0);
        d.clearPets();
        d.addPet(new PetState(kind, name));
        return card(d, new Bubble());
    }

    /** 이름은 이름 자리(열 폭 - 22 - 레벨 폭 - 10 - 종류 폭 - 5)에 맞춰 Ui.fit으로 준다. 글은 덮은 띠 안이다(S3n E-PCOL-2~4). */
    @Test
    void ePcol2To4Names() throws IOException {
        assertEquals("강아지", named(PetKind.DOG, "바둑이").kindText());
        assertCovered("col-dog-360x240", named(PetKind.DOG, "바둑이"), 360, 240);
        assertCovered("col-dog-300x210", named(PetKind.DOG, "바둑이"), 300, 210);
        assertCovered("col-blank-360x240", named(PetKind.CAT, ""), 360, 240);
        String[][] names = {{"long", "가나다라마바사아자차"}, {"emoji", "😀".repeat(10)}, {"one", "가"}};
        for (String[] n : names) {
            for (int[] s : new int[][] {{360, 240}, {300, 210}, {800, 500}}) {
                assertCovered("col-" + n[0] + "-" + s[0] + "x" + s[1], named(PetKind.CAT, n[1]), s[0], s[1]);
            }
        }
    }

    /** 카드가 250보다 높으면 오른쪽 열이 넘는 몫의 1/3만큼 내려온다. 아주 작은 카드도 예외 없이 그린다(S3n E-PCOL-6). */
    @Test
    void ePcol6TallAndTiny() throws IOException {
        PetCard c = card(data(PetKind.CAT, 0), new Bubble());
        for (int[] s : new int[][] {{360, 280}, {360, 340}, {360, 600}, {1600, 300}, {300, 100}, {120, 60}, {0, 0}}) {
            assertCovered("col-tall-" + s[0] + "x" + s[1], c, s[0], s[1]);
        }
    }

    /** 오늘 달성 막대는 아바타 타일 오른쪽(x)에 높이 6, top+62(y=75)에 놓인다(S3o E-PTODAY-1). */
    @Test
    void ePtoday1MiniCard() {
        PetCard c = card(data(PetKind.CAT, 0), new Bubble());
        assertEquals("오늘 끝낸 일 0 / 0", c.doneText());
        int[][] cases = {{360, 240, 143, 202}, {330, 168, 136, 179}, {300, 210, 126, 159}, {800, 500, 143, 642}, {120, 60, 107, 40}};
        for (int[] k : cases) {
            Snap.layOut(c, k[0], k[1]);
            assertEquals(new Rectangle(k[2], 75, k[3], 6), c.doneBar.getBounds());
        }
        assertEquals(List.of(0.0, 0), List.of(c.doneBar.ratio(), c.doneBar.segments()));
    }

    @Test
    void ePtoday2DoneCounts() throws IOException {
        int[][] counts = {{1, 4}, {0, 1}, {4, 4}, {3, 10}, {3, 11}, {12, 12}};
        int[] segments = {4, 1, 4, 10, 0, 0};
        for (int i = 0; i < counts.length; i++) {
            Task[] tasks = new Task[counts[i][1]];
            for (int j = 0; j < tasks.length; j++) {
                tasks[j] = task("일" + j, 20, 0, j < counts[i][0]);
            }
            PetCard c = card(data(PetKind.CAT, 0, tasks), new Bubble());
            assertEquals("오늘 끝낸 일 " + counts[i][0] + " / " + counts[i][1], c.doneText());
            assertEquals(counts[i][0] / (double) counts[i][1], c.doneBar.ratio(), 1e-9);
            assertEquals(segments[i], c.doneBar.segments());
            for (String size : new String[] {"360x240", "300x210"}) {
                String[] wh = size.split("x");
                assertCovered("today-" + counts[i][0] + "of" + counts[i][1] + "-" + size, c, Integer.parseInt(wh[0]),
                        Integer.parseInt(wh[1]));
            }
        }
    }

    /** 기간 할 일 줄은 덮은 띠 안이라 글을 수로 본다(S3o E-PTODAY-3). 그린 것은 E-PTODAY-8이 본다. */
    @Test
    void ePtoday3PeriodLine() throws IOException {
        PetCard one = card(data(PetKind.CAT, 0, task("할 일", 20, 0, true), task("E사 지원서", 16, 22, false)), new Bubble());
        assertEquals(List.of("오늘 끝낸 일 1 / 1", "기간 할 일 1개 (~11/22)"), List.of(one.doneText(), one.periodText()));
        for (int[] s : new int[][] {{360, 240}, {300, 210}, {800, 500}}) {
            assertCovered("period-1-" + s[0] + "x" + s[1], one, s[0], s[1]);
        }
        PetCard two = card(data(PetKind.CAT, 0, task("멀리", 18, 25, false), task("가까이", 19, 21, false),
                task("끝냄", 16, 24, true)), new Bubble());
        assertEquals(List.of("오늘 끝낸 일 1 / 1", "기간 할 일 2개 (~11/21)"), List.of(two.doneText(), two.periodText()));
        assertCovered("period-2-360x240", two, 360, 240);
        PetCard due = card(data(PetKind.CAT, 0, task("오늘 마감", 16, 20, false)), new Bubble());
        assertEquals("오늘 끝낸 일 0 / 1", due.doneText());
        assertEquals(null, due.periodText());
        assertCovered("period-dueday-360x240", due, 360, 240);
    }

    /** 기간 줄은 막대 아래 열 폭 안에 그리고 말풍선은 그 줄을 덮지 않고 카드 안에 있다. 없으면 그 자리가 빈다(E-PTODAY-8, #802). */
    @Test
    void ePtoday8PeriodLineDrawn() {
        Task end = task("할 일", 20, 0, true);
        Task near = task("E사 지원서", 16, 22, false);
        for (int[] s : new int[][] {{330, 168}, {300, 156}, {390, 184}, {360, 240}}) {
            for (String said : new String[] {"", "잘했어! +10P"}) {
                assertPeriodLine(s[0], s[1], said, "기간 할 일 1개 (~11/22)", end, near);
                assertPeriodLine(s[0], s[1], said, "기간 할 일 2개 (~11/21)", end, near, task("가까이", 19, 21, false));
                assertPeriodLine(s[0], s[1], said, "", end, task("오늘 마감", 16, 20, false));
            }
        }
    }

    /** 막대 아래에서 말풍선까지의 띠가, 빈 카드의 그 띠에 text를 같은 글꼴로 쓴 것과 픽셀이 같다. */
    private static void assertPeriodLine(int w, int h, String said, String text, Task... tasks) {
        Bubble bubble = new Bubble();
        bubble.say(said);
        PetCard c = card(data(PetKind.CAT, 0, tasks), bubble);
        Snap.layOut(c, w, h);
        BufferedImage got = Snap.paint(c);
        BufferedImage want = Snap.paint(card(data(PetKind.CAT, 0), new Bubble()), w, h);
        Rectangle bar = c.doneBar.getBounds();
        Graphics2D g = want.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setFont(Theme.font(11));
        g.setColor(Theme.INK_SUB);
        g.drawString(text, bar.x, 95);
        g.dispose();
        int bottom = text.isEmpty() ? 89 : 103;
        Rectangle band = new Rectangle(bar.x, bar.y + bar.height, bar.width, bottom - bar.y - bar.height);
        String name = w + "x" + h + " " + text + " " + said;
        assertArrayEquals(Snap.pixels(want.getSubimage(band.x, band.y, band.width, band.height)),
                Snap.pixels(got.getSubimage(band.x, band.y, band.width, band.height)), name);
        if (!said.isEmpty()) {
            assertTrue(c.bubbleBox.y == bottom && c.bubbleBox.y + c.bubbleBox.height <= h - 13 && !c.bubbleCut, name + " " + c.bubbleBox);
        }
    }

    /** 말풍선은 y=89(f.y+12+76, 기간 줄이 있으면 103)에서 틀 아래 - 10까지 최대 2줄로 놓인다. 글 자리는 덮고 자리와 줄였는지를 본다(S3o E-PTODAY-4~6). */
    @Test
    void ePtoday4To6Bubble() throws IOException {
        FontMetrics fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getFontMetrics(Theme.font(12));
        int lineH = fm.getHeight();
        int h1 = lineH + 10;
        int h2 = 2 * lineH + 10;
        String w6 = String.join(" ", java.util.Collections.nCopies(6, "가나다라마바사아자차"));
        String[][] talks = {{"one", "잘했어! +10P"}, {"six", w6}, {"blank", "   "}};
        int bigLines = PetCardArt.wrap(w6, fm, 642 - 38).size();
        // hCut1과 hCut2는 긴 말이 1줄과 2줄로 갈리는 높이 경계다.
        int hCut1 = 112 + 2 * lineH - 1;
        int hCut2 = 112 + 2 * lineH;
        int[][] heights = {{h1, h1, h1, h1, h1, h1, h1}, {h2, h2, bigLines * lineH + 10, h2, h1, h2, h2}, null};
        boolean[] six = {true, true, false, true, true, true, true};
        int[][] sizes = {{360, 240}, {300, 210}, {800, 500}, {360, 600}, {360, hCut1}, {360, hCut2}, {360, 240}};
        for (int t = 0; t < talks.length; t++) {
            for (int i = 0; i < sizes.length; i++) {
                Bubble said = new Bubble();
                said.say(talks[t][1]);
                boolean period = i == sizes.length - 1;
                PetCard c = card(period ? data(PetKind.CAT, 0, task("E사 지원서", 16, 22, false)) : data(PetKind.CAT, 0), said);
                int w = sizes[i][0];
                int h = sizes[i][1];
                assertCovered("talk-" + talks[t][0] + (period ? "-period-" : "-") + w + "x" + h, c, w, h);
                Rectangle f = new Rectangle(1, 1, w - 2, h - 4);
                Rectangle tile = PetCardArt.avatarRect(f);
                int bx = tile.x + tile.width + PetCardArt.GAP;
                int bw = Math.max(40, f.x + f.width - 14 - bx);
                assertEquals(heights[t] == null ? null : new Rectangle(bx, period ? 103 : 89, bw, heights[t][i]), c.bubbleBox);
                assertEquals(t == 1 && six[i], c.bubbleCut);
            }
        }
    }

    /** 할 일을 끝내고 펫이 말하면 변경 알림 한 번에 수, 칸 막대, 말풍선이 함께 바뀐다(S3o E-PTODAY-7). */
    @Test
    void ePtoday7Change() throws IOException {
        int lineH = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getFontMetrics(Theme.font(12)).getHeight();
        AppData d = data(PetKind.CAT, 0, task("일", 20, 0, false), task("이", 20, 0, false));
        Bubble said = new Bubble();
        PetCard c = card(d, said);
        new planningpet.reward.model.Rewards(d).complete(d.getBook().getTasks().get(0), d.today());
        said.say("잘했어! +10P");
        assertEquals(0, c.doneBar.ratio());
        d.changed();
        assertEquals(List.of("오늘 끝낸 일 1 / 2", 0.5, 2), List.of(c.doneText(), c.doneBar.ratio(), c.doneBar.segments()));
        assertCovered("today-change", c, 360, 240);
        assertEquals(new Rectangle(143, 89, 202, lineH + 10), c.bubbleBox);
    }

    /** T-FACE-12: 홈 펫 카드는 펫 그림 위에서만 마우스 쪽을 따라보고, 나가면 300ms에 제자리다. */
    @Test
    void tFace12CardGaze() {
        try (PressClock clock = new PressClock()) {
            AppData data = data(PetKind.CAT, 0);
            PetCard c = card(data, new Bubble());
            Snap.layOut(c, 330, 168);
            Rectangle box = PetCardArt.petBox(data.activePet(), PetCardArt.avatarRect(new Rectangle(1, 1, 328, 164)));
            Input.mouse(c, MouseEvent.MOUSE_MOVED, box.x + box.width - 2, box.y + box.height / 3);
            assertTrue(c.gaze.on() && c.gaze.x() > 0 && c.gaze.y() < 0);
            Input.mouse(c, MouseEvent.MOUSE_MOVED, 300, 20);
            clock.at(300);
            assertFalse(c.gaze.on());
        }
    }

    /** T-FACE-14: 홈 카드의 단계 반짝임 별은 칸 111, 101, 82에서 고양이와 강아지의 1에서 2단계, 2에서 3단계 모두 1초 동안 둥근 칸 밖으로 나가지 않는다. */
    @Test
    void tFace14StarsInTile() {
        for (int h : new int[] {164, 125, 100}) {
            starsInTile(PetCardArt.avatarRect(new Rectangle(1, 1, 328, h)));
        }
    }

    private static void starsInTile(Rectangle tile) {
        Shape round = new RoundRectangle2D.Double(tile.x, tile.y, tile.width, tile.height, Theme.IMAGE_RADIUS, Theme.IMAGE_RADIUS);
        for (PetKind kind : PetKind.values()) {
            for (int exp : new int[] {239, 749}) {
                try (PressClock clock = new PressClock()) {
                    AppData data = data(kind, exp);
                    PetMood.use(new PetMood(data, new Bubble(), clock.motion));
                    data.activePet().setExp(exp + 1);
                    data.changed();
                    for (int ms = 0; ms < Motion.STAGE_FLASH; ms += 50) {
                        clock.at(ms);
                        BufferedImage im = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = im.createGraphics();
                        PetCardArt.pet(g, data.activePet(), tile, 0, null); // 칸으로 자르지 않고 그린다
                        g.dispose();
                        for (int i = 0; i < 400 * 400; i++) {
                            int x = i % 400, y = i / 400;
                            boolean spark = im.getRGB(x, y) >>> 24 > 0 && (im.getRGB(x, y) & 0xFFFFFF) == (Theme.SPARK.getRGB() & 0xFFFFFF);
                            assertTrue(!spark || round.contains(x + 0.5, y + 0.5), kind + " " + exp + " " + ms + "ms " + x + "," + y + " " + tile);
                        }
                    }
                } finally {
                    PetMood.use(null);
                }
            }
        }
    }
}
