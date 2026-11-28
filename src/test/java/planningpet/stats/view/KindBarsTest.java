package planningpet.stats.view;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.Tasks;
import planningpet.stats.model.Period;
import planningpet.stats.model.Rate;
import planningpet.stats.model.Stats;

/** 일정 유형별 달성률 막대. 번호는 docs/porting/stats-screen.md S9f 2절. 그림을 견주지 않고 셈한 값과 점 색을 본다. */
class KindBarsTest {
    private static BufferedImage painted(Map<Category, Rate> rates, int w, int h) {
        KindBars bars = new KindBars();
        bars.set(rates);
        return Snap.paint(bars, w, h);
    }

    /** 다섯 유형 모두 1 / 2. */
    private static Map<Category, Rate> all() {
        Map<Category, Rate> m = new LinkedHashMap<>();
        for (Category c : Category.values()) {
            m.put(c, new Rate(1, 2));
        }
        return m;
    }

    /** 이번 주(오늘 11-17 화)의 유형별 값. */
    private static Map<Category, Rate> thisWeek(AppData data) {
        return new Stats(data).byCategory(Period.week(data.today(), data.getWeekStart()));
    }

    /** 칠한 픽셀 가운데 RGB가 color와 칸마다 tol 안으로 가까운 것의 상자(왼쪽, 위, 오른쪽 끝 + 1, 아래 끝 + 1). 없으면 오른쪽이 -1이다. */
    static int[] box(BufferedImage img, Color color, int tol) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                Color p = new Color(img.getRGB(x, y), true);
                if (p.getAlpha() > 0 && Math.abs(p.getRed() - color.getRed()) <= tol
                        && Math.abs(p.getGreen() - color.getGreen()) <= tol && Math.abs(p.getBlue() - color.getBlue()) <= tol) {
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.min(b[1], y);
                    b[2] = Math.max(b[2], x + 1);
                    b[3] = Math.max(b[3], y + 1);
                }
            }
        }
        return b;
    }

    /** 줄 가운데가 mid인 줄의 아이콘 자리(12, mid - 13, 26, 26)에 아이콘 색이 가장 많은 유형. */
    private static Category iconIn(BufferedImage img, int mid) {
        Category best = null;
        int most = 0;
        for (Category c : Category.values()) {
            int[] b = box(img.getSubimage(12, mid - 13, 26, 26), StatsArt.look(c).ink(), 10);
            int n = b[2] < 0 ? 0 : (b[2] - b[0]) * (b[3] - b[1]);
            if (n > most) {
                most = n;
                best = c;
            }
        }
        return best;
    }

    @Test
    void eKind1CategoryOrder() {
        Map<Category, Rate> m = new LinkedHashMap<>();
        for (Category c : new Category[] {Category.OTHER, Category.PERSONAL, Category.PROJECT, Category.EXERCISE,
            Category.STUDY}) {
            m.put(c, new Rate(1, 2));
        }
        BufferedImage img = painted(m, 317, 248);
        for (int i = 0; i < 5; i++) {
            int mid = 5 + 46 * i + 23;
            assertEquals(Category.values()[i], iconIn(img, mid), "줄 " + i);
            int[] name = box(img.getSubimage(40, mid - 12, 80, 24), Theme.INK, 40);
            assertEquals(52, 40 + name[0], 2, "줄 " + i + " 이름 왼쪽");
        }
    }

    /** 막대 왼쪽: 아이콘 26과 사이 14 뒤의 "개인/취미" 폭 이름 칸과 사이 18. */
    private static int barX() {
        return 12 + 26 + 14 + new KindBars().getFontMetrics(Theme.bold(15)).stringWidth("개인/취미") + 18;
    }

    /** 아주 굵은 17 글의 폭. */
    private static int heavy(String s) {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        StatsArt.smooth(g);
        int w = g.getFontMetrics(Theme.heavy(17)).stringWidth(s);
        g.dispose();
        return w;
    }

    private static boolean near(BufferedImage img, int x, int y, Color c, int tol) {
        return box(img.getSubimage(x, y, 1, 1), c, tol)[2] > 0;
    }

    /** 백분율 칸(x 250부터)에 놓인 INK 글의 폭. */
    private static int pctInk(BufferedImage img, int mid) {
        int[] b = box(img.getSubimage(250, mid - 12, img.getWidth() - 250, 24), Theme.INK, 60);
        return b[2] - b[0];
    }

    @Test
    void T_STAT_2_onlyCategoriesWithTasks() {
        AppData data = Apps.data("2026-11-17T12:00",
                Tasks.task("운동", Tasks.d(16)).category(Category.EXERCISE).done(Tasks.d(16)).task(),
                Tasks.task("기타", Tasks.d(16)).task(), Tasks.task("오늘", Tasks.d(17)).task(),
                Tasks.task("내일", Tasks.d(18)).task());
        BufferedImage img = painted(thisWeek(data), 317, 248);
        int end = 317 - 22 - heavy("100%") - 7;
        assertEquals(Category.EXERCISE, iconIn(img, 97), "첫 줄 운동");
        assertTrue(near(img, end, 97, StatsArt.look(Category.EXERCISE).bottom(), 10), "운동 막대는 끝까지 찬다");
        assertEquals(heavy("100%"), pctInk(img, 97), 5, "100%");
        assertEquals(Category.OTHER, iconIn(img, 143), "둘째 줄 기타");
        assertEquals(Theme.TRACK.getRGB(), img.getRGB(end, 143), "기타 막대는 바탕만");
        assertEquals(heavy("0%"), pctInk(img, 143), 5, "0%");
        assertEquals(0, img.getRGB(45, 189) >>> 24, "셋째 줄은 없다");
    }

    @Test
    void eKind3BarFill() {
        int x = barX();
        int barW = 317 - x - heavy("100%") - 22;
        StatsArt.Look study = StatsArt.look(Category.STUDY);
        BufferedImage none = painted(Map.of(Category.STUDY, new Rate(0, 3)), 317, 248);
        assertEquals(Theme.TRACK.getRGB(), none.getRGB(x + 7, 120), "0이면 바탕만");
        BufferedImage little = painted(Map.of(Category.STUDY, new Rate(1, 50)), 317, 248);
        assertTrue(near(little, x + 7, 120, study.top(), 8), "1 / 50은 높이 14만큼 찬다");
        assertEquals(Theme.TRACK.getRGB(), little.getRGB(x + 20, 120), "14 뒤는 바탕");
        BufferedImage full = painted(Map.of(Category.STUDY, new Rate(1, 1)), 317, 248);
        assertTrue(near(full, x + 3, 120, study.top(), 8), "왼쪽 끝은 첫 색");
        assertTrue(near(full, x + barW - 3, 120, study.bottom(), 8), "오른쪽 끝은 둘째 색");
    }

    @Test
    void eKind5BarPlace() {
        for (int w : new int[] {317, 220}) {
            BufferedImage img = painted(Map.of(Category.STUDY, new Rate(1, 2)), w, 248);
            int left = Integer.MAX_VALUE;
            int right = -1;
            for (int x = 80; x < w - 8 - heavy("50%") - 2; x++) {
                if (img.getRGB(x, 120) != KindBars.PLATE.getRGB()) {
                    left = Math.min(left, x);
                    right = x + 1;
                }
            }
            assertEquals(barX(), left, 1, w + " 막대 왼쪽");
            assertEquals(Math.max(30, w - barX() - heavy("100%") - 22), right - left, 1, w + " 막대 폭");
        }
    }

    @Test
    void T_STAT_6_noTasksSaysNone() {
        BufferedImage img = painted(thisWeek(Apps.data("2026-11-17T12:00")), 317, 172);
        int[] words = box(img, Theme.INK_SUB, 4);
        assertTrue(words[2] > 0, "빈 글");
        assertEquals(317, words[0] + words[2], 3, "가로 가운데 " + words[0] + "~" + words[2]);
        assertTrue(words[1] > 70 && words[3] < 100, "세로 가운데 " + words[1] + "~" + words[3]);
        assertEquals(-1, box(img, KindBars.PLATE, 0)[2], "판이 없다");
    }

    @Test
    void eKind4RowHeightAndTop() {
        int[][] want = {{100, 1, 25, 33}, {100, 2, 25, 21}, {100, 5, 20, 0}, {248, 1, 46, 97}, {248, 2, 46, 74},
            {248, 5, 46, 5}};
        for (int[] c : want) {
            assertEquals(c[2], KindBars.rowHeight(c[0], c[1]), "줄 높이 " + c[0] + " " + c[1]);
            assertEquals(c[3], KindBars.top(c[0], c[1]), "첫 줄 위 " + c[0] + " " + c[1]);
        }
    }

    @Test
    void eKind4PlateAndLine() {
        Map<Category, Rate> two = Map.of(Category.EXERCISE, new Rate(1, 1), Category.OTHER, new Rate(0, 1));
        BufferedImage img = painted(two, 317, 248);
        assertEquals(KindBars.PLATE.getRGB(), img.getRGB(45, 100), "판 안");
        assertEquals(0, img.getRGB(45, 66) >>> 24, "판 위(첫 줄 위 74 - 4)는 비어 있다");
        assertEquals(0, img.getRGB(45, 172) >>> 24, "판 아래(74 + 92 + 4)는 비어 있다");
        assertNotEquals(KindBars.PLATE.getRGB(), img.getRGB(45, 120), "줄 사이 선(74 + 46)");
        assertEquals(KindBars.PLATE.getRGB(), img.getRGB(45, 140), "둘째 줄 안");
    }

    @Test
    void eKind6TinyBox() {
        assertDoesNotThrow(() -> painted(Map.of(), 0, 0));
        assertDoesNotThrow(() -> painted(all(), 0, 0));
    }
}
