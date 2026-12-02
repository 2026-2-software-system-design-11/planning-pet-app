package planningpet.common.view;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

/** 디자인 시스템(docs/ux/design-system.md)의 값. 2030 바쁜 사용자를 위한 Warm Minimal Desk 테마. */
public final class Theme {
    /** 글자. 깊은 에스프레소 차콜 잉크. */
    public static final Color INK = new Color(0x1F1C18);
    /** 보조 글자(부제, 안내, 라벨). 따뜻한 토프. */
    public static final Color INK_SUB = new Color(0x665E54);
    public static final Color INK_DIM = new Color(0x1F, 0x1C, 0x18, 108);
    /** 선 아이콘. 절제된 보태니컬 세이지 포레스트. */
    public static final Color ICON = new Color(0x2D6A4F);
    public static final Color MINT = new Color(0x3B8266);
    /** 주 행동 버튼과 고른 탭의 채움(위에서 아래로 MINT_TOP에서 MINT_DEEP). */
    public static final Color MINT_TOP = new Color(0x3B8266);
    public static final Color MINT_DEEP = new Color(0x2D6A4F);
    public static final Color MINT_SELECTED = new Color(0x52B788);
    public static final Color MINT_SOFT = new Color(0xDCECE3);
    public static final Color MINT_PALE = new Color(0xEFF6F1);
    /** 고른 메뉴의 알약 바탕. */
    public static final Color NAV_PILL = new Color(0xE9F2EC);
    public static final Color MINT_LINE = new Color(0xB7D5C4);
    /** 사이드바 카드. 따뜻한 아이보리 페이퍼. */
    public static final Color SIDE = new Color(0xFF, 0xFD, 0xF8, 255);
    /** 본문 판. 눈이 편안한 웜 린넨 바탕. */
    public static final Color PANEL = new Color(0xF7, 0xF4, 0xEE, 255);
    public static final Color BG = new Color(0xF7F4EE);
    /** 창 바탕 그라데이션의 위와 아래. */
    public static final Color BG_TOP = new Color(0xEFECE4);
    public static final Color BG_BOTTOM = new Color(0xE8E3D9);
    public static final Color CARD_TOP = new Color(0xFFFDF9);
    public static final Color CARD_BOTTOM = new Color(0xFCF9F2);
    public static final Color CARD_LINE = new Color(0xD5CEC2);
    /** 카드 가장자리. 1px 따뜻한 종이 경계선. */
    public static final Color CARD_EDGE = new Color(0xE6E0D5);
    public static final Color CARD_SHADOW = new Color(0x2D, 0x26, 0x1C, 12);
    public static final Color TRACK = new Color(0xE6E0D5);
    public static final Color DAY = new Color(0xF3EFE7);
    public static final Color DAY_SELECTED = new Color(0xDCECE3);
    public static final Color SUNDAY = new Color(0xC24135);
    public static final Color SATURDAY = new Color(0x3D6B99);
    public static final Color TASK_TEXT = new Color(0x267351);
    public static final Color COIN = new Color(0xD99B26);
    public static final Color COIN_RIM = new Color(0xB67B14);
    public static final Color HEART = new Color(0xD95F59);
    public static final Color SPARK = new Color(0xD99B26);
    /** 놓인 아이템의 테두리와 체크 배지. */
    public static final Color CHECK = new Color(0x2D6A4F);
    /** 홈 달력의 오늘. */
    public static final Color DAY_TODAY = new Color(0xEFF6F1);
    /** 끝낸 할 일 줄의 바탕. */
    public static final Color ROW_DONE = new Color(0xF3, 0xEF, 0xE7, 220);
    /** 홈 펫 아바타 프레임의 따뜻한 스튜디오 배경. */
    public static final Color SKY_TOP = new Color(0xF5EFE4);
    public static final Color SKY_BOTTOM = new Color(0xFCF9F2);
    public static final Color GRASS = new Color(0xE2ECE0);
    public static final Color GRASS_FAR = new Color(0xEEF4EC);
    public static final Color GRASS_DEEP = new Color(0xA9CBB2);
    /** 진행 막대 바탕. */
    public static final Color TRACK_DEEP = new Color(0xD5CEC2);
    /** 반려동물 고르기 창 리본과 카드 톤. */
    public static final Color RIBBON_TOP = new Color(0x3B8266);
    public static final Color RIBBON_DEEP = new Color(0x2D6A4F);
    public static final Color RIBBON_TAIL = new Color(0x95C9B0);
    public static final Color COOL_TOP = new Color(0xF7F4EE);
    public static final Color COOL_BOTTOM = new Color(0xEFEBE2);
    public static final Color COOL_LINE = new Color(0xD5CEC2);
    public static final Color COOL_HILL = new Color(0xDCECE3);
    public static final Color WARM_TOP = new Color(0xFFF9EE);
    public static final Color WARM_BOTTOM = new Color(0xF8EEDB);
    public static final Color WARM_LINE = new Color(0xE6D5B8);
    public static final Color WARM_HILL = new Color(0xE2E9C6);
    public static final Color WARM_ICON = new Color(0x8B5A2B);
    public static final Color SKY_PAW = new Color(0xD5CEC2);
    public static final Color MOUNTAIN = new Color(0xE6E0D5);
    public static final Color DAISY = new Color(0xFFFDF9);
    public static final Color DAISY_HEART = new Color(0xE8B64C);
    /** 주 행동 버튼/선택 알약 위 글자와 아이콘 색. */
    public static final Color ON_PRIMARY = new Color(0xFFFDF9);
    /** 보조 버튼 하단 그라데이션과 비활성 바탕. */
    public static final Color BTN_BOTTOM = new Color(0xF7F4EE);
    public static final Color BTN_DISABLED = new Color(0xEFECE4);
    /** 통계 행, 칩, 잠긴 카드의 차분한 보조 표면. */
    public static final Color SURFACE_MUTED = new Color(0xF2EEE6);
    /** 월간 요약 상단 띠. */
    public static final Color MONTH_BAND = new Color(0xECEFF4);
    /** 통계 추이 차트 막대와 선. */
    public static final Color CHART_BAR_TOP = new Color(0xB7D5C4);
    public static final Color CHART_BAR_BOTTOM = new Color(0x8BBFA3);
    public static final Color CHART_LINE = new Color(0x2D6A4F);
    /** 차트와 시간표의 옅은 격자선. */
    public static final Color GRID_LINE = new Color(0xF2EEE6);
    /** 시간표 자정 아래 다음 날 음영. */
    public static final Color NIGHT_TINT = new Color(0x2D, 0x26, 0x1C, 12);
    /** 키보드 초점 고리. */
    public static final Color FOCUS_RING = new Color(0x3B, 0x82, 0x66, 115);
    /** 마감·오류·긴급 표시. */
    public static final Color DANGER = new Color(0xC24135);
    /** 사이드바 항목 호버 바탕. */
    public static final Color NAV_HOVER = new Color(0xF2, 0xEE, 0xE6, 255);

    public static final int CARD_RADIUS = 14;
    public static final int BUTTON_RADIUS = 10;
    public static final int IMAGE_RADIUS = 14;
    public static final int BUBBLE_RADIUS = 12;
    /** 카드 사이 간격(디자인 시스템 4절). */
    public static final int GAP = 12;
    private static final Font REGULAR = load("Regular");
    private static final Font MEDIUM = load("Medium");
    private static final Font BOLD = load("Bold");
    private static final Font HEAVY = load("ExtraBold");

    private Theme() {
    }

    /** HTML 라벨용 6자리 16진 색 문자열(#RRGGBB). */
    public static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** 앱에 넣은 Pretendard(SIL OFL, planningpet/fonts, D-112). 못 읽으면 시스템 글꼴. */
    private static Font load(String weight) {
        return load("/planningpet/fonts/Pretendard-" + weight + ".otf", weight);
    }

    /** 글꼴 파일을 바꿔 끼우는 검사용 입구(docs/porting/theme.md). */
    static Font load(String resource, String weight) {
        try (java.io.InputStream in = Theme.class.getResourceAsStream(resource)) {
            if (in != null) {
                Font f = Font.createFont(Font.TRUETYPE_FONT, in);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
                return f;
            }
        } catch (java.awt.FontFormatException | java.io.IOException e) {
            // 아래 시스템 글꼴로 간다.
        }
        List<String> names = List.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        String family = names.contains("Malgun Gothic") ? "Malgun Gothic"
                : names.contains("Apple SD Gothic Neo") ? "Apple SD Gothic Neo" : Font.DIALOG;
        return new Font(family, weight.equals("Regular") || weight.equals("Medium") ? Font.PLAIN : Font.BOLD, 12);
    }

    /** 글자 단계. 20 이상은 아주 굵게(제목, 큰 숫자), 그 아래는 중간 굵기(본문). */
    public static Font font(int size) {
        return (size >= 20 ? HEAVY : MEDIUM).deriveFont((float) size);
    }

    /** 굵게(메뉴, 이름, 버튼, 라벨). */
    public static Font bold(int size) {
        return BOLD.deriveFont((float) size);
    }

    /** 아주 굵게(화면 제목, 로고, 레벨과 포인트 숫자). */
    public static Font heavy(int size) {
        return HEAVY.deriveFont((float) size);
    }

    /** 보통(긴 안내 문장). */
    public static Font regular(int size) {
        return REGULAR.deriveFont((float) size);
    }

    /** Swing 기본값에 글꼴, 글자 색, 버튼 그리기를 건다. 부품을 만들기 전에 한 번 부른다. */
    public static void install() {
        UIManager.put("swing.boldMetal", Boolean.FALSE);
        for (Object key : List.copyOf(UIManager.getLookAndFeelDefaults().keySet())) {
            String k = key.toString();
            if (k.endsWith(".font")) {
                UIManager.put(key, new FontUIResource(font(14)));
            } else if (k.endsWith(".foreground") && !k.startsWith("ProgressBar")) {
                UIManager.put(key, new ColorUIResource(INK));
            }
        }
        UIManager.put("Button.font", new FontUIResource(bold(14)));
        UIManager.put("ToggleButton.font", new FontUIResource(bold(14)));
        UIManager.put("ButtonUI", RoundButtonUI.class.getName());
        UIManager.put("ToggleButtonUI", RoundButtonUI.class.getName());
        UIManager.put("ComboBoxUI", ComboUI.class.getName());
        UIManager.put("ScrollBarUI", SlimScrollBarUI.class.getName());
        UIManager.put("ComboBox.background", new ColorUIResource(CARD_TOP));
        UIManager.put("ComboBox.disabledBackground", new ColorUIResource(CARD_TOP));
        UIManager.put("ComboBox.disabledForeground", new ColorUIResource(INK_DIM));
        UIManager.put("ComboBox.selectionBackground", new ColorUIResource(MINT_PALE));
        UIManager.put("ComboBox.selectionForeground", new ColorUIResource(INK));
        for (String k : List.of("Panel", "CheckBox", "RadioButton", "OptionPane")) {
            UIManager.put(k + ".background", new ColorUIResource(BG));
        }
        for (String k : List.of("TextField", "FormattedTextField", "TextArea", "Spinner", "List")) {
            UIManager.put(k + ".background", new ColorUIResource(CARD_TOP));
            UIManager.put(k + ".caretForeground", new ColorUIResource(INK));
            UIManager.put(k + ".selectionBackground", new ColorUIResource(MINT_SOFT));
            UIManager.put(k + ".selectionForeground", new ColorUIResource(INK));
        }
        UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_LINE, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));
        UIManager.put("TextArea.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_LINE, 1),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        UIManager.put("ToolTip.background", new ColorUIResource(CARD_TOP));
        UIManager.put("ToolTip.foreground", new ColorUIResource(INK));
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_LINE, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        UIManager.put("ProgressBar.foreground", new ColorUIResource(MINT));
        UIManager.put("ProgressBar.background", new ColorUIResource(TRACK));
        UIManager.put("ProgressBar.selectionForeground", new ColorUIResource(INK));
    }

    /** 배경 그림이 보이게 카드 밖의 패널을 투명하게 한다. 화면을 다시 만든 뒤마다 부른다. */
    public static void clear(Component c) {
        if (c instanceof JPanel p && !(p instanceof Card)) {
            p.setOpaque(false);
        }
        if (c instanceof javax.swing.JToggleButton t && !(t.getUI() instanceof RoundButtonUI)) {
            t.setOpaque(false);
        }
        if (c instanceof javax.swing.JScrollPane s) {
            s.setOpaque(false);
            s.getViewport().setOpaque(false);
            if (s.getColumnHeader() != null) {
                s.getColumnHeader().setOpaque(false);
            }
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                clear(child);
            }
        }
    }
}
