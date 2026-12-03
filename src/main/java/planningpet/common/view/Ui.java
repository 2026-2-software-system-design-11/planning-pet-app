package planningpet.common.view;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DateFormatter;
import javax.swing.text.DefaultFormatterFactory;
import javax.swing.text.Document;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;

/**
 * 화면 여러 곳이 같이 쓰는 작은 부품. 입력칸과 칸 글이 쓰는 것, 툴팁의 HTML 글자 바꾸기, 일정 입력 창의 칸 도우미와 오류 글 줄 바꾸기, 창이 뜰 때
 * 초점 주기만 옮겼고, 나머지는 그것을 쓰는 화면의 단위가 더한다(docs/porting/pick.md, home.md, task-dialog.md, character.md).
 */
public final class Ui {
    private Ui() {
    }

    /** 창이 뜨면 이 칸에 초점을 준다. JOptionPane은 처음 값 단추에 초점을 주어 이름 칸에 바로 쓸 수 없었다. */
    public static void focusWhenShown(JComponent c) {
        c.addAncestorListener(new AncestorListener() {
            @Override
            public void ancestorAdded(AncestorEvent e) {
                SwingUtilities.invokeLater(c::requestFocusInWindow);
            }

            @Override
            public void ancestorRemoved(AncestorEvent e) {
            }

            @Override
            public void ancestorMoved(AncestorEvent e) {
            }
        });
    }

    /** 칸 아래에 두는 흐린 작은 안내 글. */
    public static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.INK_DIM);
        l.setFont(Theme.font(12));
        return l;
    }

    /** 운영체제별 전역 단축키 접두사. macOS는 ⌘, Windows·Linux는 Ctrl+다. */
    public static String shortcutPrefix() {
        return shortcutPrefix(System.getProperty("os.name", ""));
    }

    /** 주어진 os.name 문자열에 맞는 전역 단축키 접두사(⌘ 또는 Ctrl+)를 돌려준다. */
    public static String shortcutPrefix(String osName) {
        return osName != null && osName.toLowerCase(Locale.ROOT).contains("mac") ? "⌘" : "Ctrl+";
    }

    /** HTML 라벨과 툴팁에 넣을 글자. 할 일 제목이나 펫 말의 꺾쇠와 앰퍼샌드가 태그로 읽히지 않게 한다(docs/porting/home.md S3q). */
    public static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * 칸에 max자를 넘게 써지지 않게 한다(붙여 넣으면 max자에서 자른다). 글자는 06 읽는 법대로 코드 포인트로 세어
     * 이모지 하나가 한 자이고 반쪽만 들어가지 않는다. 프로토타입과 일부러 다름(UTF-16 단위로 셌다, docs/porting/README.md 4절).
     */
    public static void limit(JTextComponent c, int max) {
        ((AbstractDocument) c.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void replace(FilterBypass fb, int off, int len, String text, AttributeSet a) throws BadLocationException {
                Document d = fb.getDocument();
                String all = d.getText(0, d.getLength());
                int room = max - all.codePointCount(0, all.length()) + all.codePointCount(off, off + len);
                String t = text == null ? "" : text;
                boolean over = t.codePointCount(0, t.length()) > room;
                super.replace(fb, off, len, over ? t.substring(0, t.offsetByCodePoints(0, Math.max(0, room))) : t, a);
            }
        });
    }

    /**
     * max 폭에 들어가게 끝을 "…"로 줄인다. 끝에서 한 자씩 빼며 앞뒤 공백을 지운 글과 "…"가 들어가면 멈추고, 한 자가 남으면 폭을 넘어도
     * 멈춘다(docs/porting/home.md S3d). 글자는 06 읽는 법대로 코드 포인트로 세어 이모지가 반쪽으로 잘리지 않는다. 프로토타입과 일부러
     * 다름(UTF-16 단위로 잘랐다, docs/porting/README.md 4절).
     */
    public static String fit(String s, FontMetrics fm, int max) {
        return fit(s, fm::stringWidth, max);
    }

    /**
     * fit과 같고 폭을 그리는 글꼴 자신의 글자로 잰다. JDK는 FontMetrics를 이름, 모양, 크기가 같은 글꼴끼리 나눠 써서, Linux에서 HTML 라벨의
     * 대체 글꼴 붙은 합성 글꼴이 먼저 재어지면 Pretendard에 없는 글자의 폭이 그리는 것과 달라진다(docs/porting/README.md 4절, #502).
     */
    public static String fit(String s, Font font, FontRenderContext frc, int max) {
        return fit(s, t -> width(t, font, frc), max);
    }

    /** font 자신의 글자로 잰 글 폭(FontMetrics.stringWidth처럼 반올림). */
    public static int width(String s, Font font, FontRenderContext frc) {
        return s.isEmpty() ? 0 : (int) (0.5 + new TextLayout(s, font, frc).getAdvance());
    }

    private static String fit(String s, ToIntFunction<String> width, int max) {
        if (width.applyAsInt(s) <= max) {
            return s;
        }
        String cut = s;
        while (cut.codePointCount(0, cut.length()) > 1 && width.applyAsInt(cut.strip() + "…") > max) {
            cut = cut.substring(0, cut.offsetByCodePoints(cut.length(), -1));
        }
        return cut.strip() + "…";
    }

    /**
     * room 폭을 넘는 글은 그 폭에서 줄을 바꿔 잘리지 않게 한다. 줄은 빈칸에서 바꾸고, 빈칸 없이 폭을 넘는 낱말만 글자에서 끊는다.
     * 글자는 06 읽는 법대로 코드 포인트로 세어 이모지가 반쪽으로 나뉘지 않는다. 프로토타입과 일부러 다름(UTF-16 단위로 끊었다,
     * docs/porting/task-dialog.md E-LINE-6).
     * 괄호 묶음("03:55(다음 날)로")은 한 낱말로 보아 괄호 안의 빈칸에서 줄을 바꾸지 않는다(S162). 묶음이 room보다 넓을 때만 그 안에서
     * 바꾼다. 입력 창 오류 글(D-100)이 쓴다. 폭은 라벨 글꼴로 잰다. 폭 안이면 글 그대로다. Swing HTML은 글자색의 알파를 버리므로, 접은
     * 글은 라벨 글자색을 흰 바탕에 섞은 불투명 색으로 적어 흐린 글(INK_DIM)도 흐리게 보인다(docs/porting/task-dialog.md S4i).
     */
    public static String wrap(String text, JComponent label, int room) {
        FontMetrics fm = label.getFontMetrics(label.getFont());
        if (fm.stringWidth(text) <= room) {
            return text;
        }
        List<String> lines = new ArrayList<>();
        String line = "";
        List<String> words = new ArrayList<>();
        int depth = 0;
        for (String word : text.split(" ")) {
            words.add(depth > 0 ? words.remove(words.size() - 1) + " " + word : word);
            depth = Math.max(0, depth + (int) word.chars().filter(c -> c == '(').count() - (int) word.chars().filter(c -> c == ')').count());
        }
        words = words.stream().flatMap(w -> fm.stringWidth(w) > room ? Arrays.stream(w.split(" ")) : Stream.of(w)).toList();
        for (String word : words) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(next) <= room) {
                line = next;
                continue;
            }
            if (!line.isEmpty()) {
                lines.add(line);
            }
            line = word;
            while (fm.stringWidth(line) > room && line.codePointCount(0, line.length()) > 1) {
                int cut = line.offsetByCodePoints(line.length(), -1);
                while (cut > 0 && fm.stringWidth(line.substring(0, cut)) > room) {
                    int previous = line.offsetByCodePoints(cut, -1);
                    if (previous == 0) {
                        break; // 한 글자도 폭에 안 들어가면 글자 하나는 둔다
                    }
                    cut = previous;
                }
                lines.add(line.substring(0, cut));
                line = line.substring(cut);
            }
        }
        lines.add(line);
        Color c = label.getForeground();
        Color bg = Theme.CARD_TOP;
        int a = c.getAlpha();
        int r = (c.getRed() * a + bg.getRed() * (255 - a)) / 255;
        int g = (c.getGreen() * a + bg.getGreen() * (255 - a)) / 255;
        int b = (c.getBlue() * a + bg.getBlue() * (255 - a)) / 255;
        int rgb = (r << 16) | (g << 8) | b;
        return String.format("<html><font color='#%06x'>", rgb) + String.join("<br>", lines.stream().map(Ui::esc).toList()) + "</font></html>";
    }

    /** 펫 말풍선(05 일정관리 "펫"): 흰 바탕과 CARD_LINE 테두리의 둥근 상자(둥글기 BUBBLE_RADIUS), 여백 8, 14, 8, 14다. */
    public static JLabel bubble() {
        JLabel l = new JLabel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.CARD_TOP);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.BUBBLE_RADIUS, Theme.BUBBLE_RADIUS);
                g.setColor(Theme.CARD_LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.BUBBLE_RADIUS, Theme.BUBBLE_RADIUS);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        l.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        return l;
    }

    /** 한 줄에 왼쪽부터 사이 4로 놓는 판. 일정 입력 창의 칸 줄과 단추 줄이 쓴다. */
    public static JPanel flow(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent c : parts) {
            p.add(c);
        }
        return p;
    }

    /**
     * 걸리는 시간 칸(D-38). 10분부터 720분, 5분 단위다. 5분 단위가 아닌 값은 받지 않아 쳐 넣으면 이전 값으로 돌아간다. 처음 값이 범위 밖이면
     * 범위를 그 값까지 넓혀 그대로 연다. 프로토타입과 일부러 다름(수정 창의 저장 값, docs/porting/task-dialog.md E-UI-7).
     */
    public static JSpinner minutes(int value) {
        return new JSpinner(new SpinnerNumberModel(value, Math.min(10, value), Math.max(720, value), 5) {
            @Override
            public void setValue(Object v) {
                if (v instanceof Number n && n.intValue() % 5 != 0) {
                    throw new IllegalArgumentException("5분 단위가 아님");
                }
                super.setValue(v);
            }
        });
    }

    /**
     * 날짜 칸(D-43). 화살표가 커서 자리(처음에는 연도) 대신 늘 하루씩 바꾸도록 DateEditor가 아닌 기본 편집기에 날짜 형식을 붙인다.
     * SpinnerDateModel의 기본 단위가 하루다. 형식에 맞지 않는 글은 칸을 벗어날 때 이전 값으로 돌아간다(05 일정 입력 창 3번).
     * 요일 글은 05 그림대로 운영체제 로캘과 관계없이 한국어다. 프로토타입과 일부러 다름(운영체제 로캘을 따랐다, docs/porting/README.md 4절).
     */
    public static void dayEditor(JSpinner s, String pattern) {
        JSpinner.DefaultEditor editor = new JSpinner.DefaultEditor(s);
        JFormattedTextField field = editor.getTextField();
        field.setEditable(true);
        // 날짜 자리만 엄격히 읽어 없는 날짜(11-31)를 다음 달로 굴려 받지 않고 형식 오류처럼 이전 값으로 돌아간다. 프로토타입과 일부러
        // 다름(porting/README.md 4절). 친 요일은 프로토타입처럼 읽지 않아 "2026-11-20 (월)"도 11-20이다. parse는 날짜 뒤의 요일 글을 남겨 둔다.
        SimpleDateFormat day = new SimpleDateFormat(pattern.replace(" (E)", ""), Locale.KOREAN);
        day.setLenient(false);
        field.setFormatterFactory(new DefaultFormatterFactory(new DateFormatter(new SimpleDateFormat(pattern, Locale.KOREAN)) {
            @Override
            public Object stringToValue(String text) throws ParseException {
                Object value = super.stringToValue(text);
                day.parse(text);
                return value;
            }
        }));
        s.setEditor(editor);
    }

    /** 날짜 칸의 날. 칸 값은 운영체제 시간대의 그날 00:00이다. */
    public static LocalDate dateOf(JSpinner s) {
        return ((Date) s.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** 날짜 칸에 날을 넣는다. */
    public static void setDate(JSpinner s, LocalDate d) {
        s.setValue(Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant()));
    }
}
