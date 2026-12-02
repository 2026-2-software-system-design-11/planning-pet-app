package planningpet.home.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import planningpet.common.view.Card;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.pet.model.PetState;
import planningpet.pet.view.PetFlash;
import planningpet.pet.view.PetGaze;
import planningpet.pet.view.PetRigArt;
import planningpet.reward.model.Level;

/**
 * 홈 펫 카드의 그림 도구: 2030 모던 워크스페이스용 클린 스튜디오 아바타 프레임, 펫 그리기, 말풍선 줄 바꿈.
 */
final class PetCardArt {
    /** 말풍선은 이 줄 수까지 보이고 넘치면 끝을 줄인다. */
    static final int BUBBLE_MAX_LINES = 2;
    /** 아바타 칸과 오른쪽 열 사이 간격. */
    static final int GAP = 12;

    private PetCardArt() {
    }

    /** 아바타 타일 안의 은은한 스튜디오 배경과 부드러운 바닥 곡선. */
    static void scene(Graphics2D g, Rectangle f, int ground) {
        scene(g, f, ground, null);
    }

    /** 검사용 오버로드. 구름 이미지 여부와 관계없이 깔끔한 스튜디오 배경을 그린다. */
    static void scene(Graphics2D g, Rectangle f, int ground, BufferedImage cloud) {
        int x = f.x;
        int y = f.y;
        int w = f.width;
        int h = f.height;
        g.setPaint(new GradientPaint(0, y, Theme.SKY_TOP, 0, Math.max(y + 1, ground), Theme.SKY_BOTTOM));
        g.fillRect(x, y, w, h);
        Path2D floor = new Path2D.Double();
        floor.moveTo(x, ground - h * 0.08);
        floor.curveTo(x + w * 0.30, ground - h * 0.14, x + w * 0.70, ground - h * 0.04, x + w, ground - h * 0.08);
        floor.lineTo(x + w, y + h);
        floor.lineTo(x, y + h);
        floor.closePath();
        g.setPaint(new GradientPaint(0, (float) (ground - h * 0.14), Theme.GRASS_FAR, 0, y + h, Theme.GRASS));
        g.fill(floor);
    }

    /** 아바타 타일 폭: 컴팩트 카드에서 정사각형에 가까운 아바타 영역(84~124px). */
    static int petWidth(Rectangle f) {
        int byH = Math.max(82, Math.min(f.height - 24, 118));
        return Math.max(82, Math.min(byH, (int) (f.width * 0.34)));
    }

    /** 아바타 타일 영역. */
    static Rectangle avatarRect(Rectangle f) {
        int s = petWidth(f);
        int ay = f.y + Math.max(12, (f.height - s) / 2);
        return new Rectangle(f.x + 12, ay, s, s);
    }

    /** 땅 선: 아바타 타일 아래에서 높이의 1/9(8px 이상). */
    static int ground(Rectangle f) {
        return f.y + f.height - Math.max(8, f.height / 9);
    }

    /** 펫 상자 한 변: 3단계 그림이 위쪽 여백을 빼고 깔끔히 들어가는 크기. */
    static int petSize(Rectangle f) {
        return (int) Math.min(f.width * 1.15, (ground(f) - f.y - 8) / 0.96);
    }

    /** 홈 카드 비율로 키운 상자에 그린 펫의 저장된 자세 높이. */
    static int drawnHeight(PetState p, int size) {
        int stage = Level.of(p.getExp()).getStage();
        return (int) (size * PetRigArt.cardScale(p.getKind(), stage) * PetRigArt.heightRatio(p.getKind(), stage, p.getPose()));
    }

    /** 타일에 그린 펫 그림 상자(발 아래부터 그린 높이까지, 폭은 상자의 5분의 4). 마우스가 이 위에 있으면 따라본다. */
    static Rectangle petBox(PetState p, Rectangle tile) {
        double box = petSize(tile) * PetRigArt.cardScale(p.getKind(), Level.of(p.getExp()).getStage());
        int h = drawnHeight(p, petSize(tile));
        return new Rectangle((int) (tile.x + tile.width / 2 - box * 0.4), ground(tile) - h, (int) (box * 0.8), h);
    }

    /** 타일에 그린 펫의 머리 회전 중심. */
    static Point2D head(PetState p, Rectangle tile) {
        int stage = Level.of(p.getExp()).getStage();
        return PetRigArt.headAt(p.getKind(), stage, tile.x + tile.width / 2, ground(tile), petSize(tile) * PetRigArt.cardScale(p.getKind(), stage));
    }

    /** 펫 그림 높이를 칸 높이로 나눈 값. */
    static double petFill(PetState p, Rectangle f) {
        return drawnHeight(p, petSize(f)) / (double) Math.max(1, ground(f) - f.y);
    }

    /** 아바타 타일 안에 스튜디오 배경과 숨 쉬는 펫을 그린다. */
    static void avatar(Graphics2D g, PetState p, Rectangle tile, double t, PetGaze gaze) {
        int r = Theme.IMAGE_RADIUS;
        Graphics2D s = (Graphics2D) g.create();
        s.clip(new RoundRectangle2D.Double(tile.x, tile.y, tile.width, tile.height, r, r));
        scene(s, tile, ground(tile));
        pet(s, p, tile, t, gaze);
        s.dispose();
        g.setColor(Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(tile.x + 0.5, tile.y + 0.5, tile.width - 1, tile.height - 1, r, r));
    }

    /** 펫: 주어진 타일 가운데에 발을 땅 선에 붙이고 그림자와 펫을 그린다. */
    static void pet(Graphics2D g, PetState p, Rectangle f, double t) {
        pet(g, p, f, t, null);
    }

    /** 마우스를 따라보는 펫(D-127 (8)). */
    static void pet(Graphics2D g, PetState p, Rectangle f, double t, PetGaze gaze) {
        int ground = ground(f);
        int cx = f.x + f.width / 2;
        int size = petSize(f);
        g.setColor(withAlpha(Theme.INK, 22));
        g.fill(new Ellipse2D.Double(cx - size * 0.28, ground - size / 24.0, size * 0.56, size / 12.0));
        PetFlash.draw(g, p, t, cx, ground, size, stage -> PetRigArt.cardScale(p.getKind(), stage), gaze);
    }

    static Color mix(Color a, Color b, double k) {
        return new Color((int) (a.getRed() * (1 - k) + b.getRed() * k), (int) (a.getGreen() * (1 - k) + b.getGreen() * k),
                (int) (a.getBlue() * (1 - k) + b.getBlue() * k));
    }

    static Color withAlpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /**
     * 컴팩트 펫 한마디 스트립: (x, top)에서 폭 w, bottom 위까지.
     * 깔끔한 SURFACE_MUTED 박스에 작은 하트 아이콘과 최대 2줄 메시지를 그린다.
     */
    static Rectangle bubble(Graphics2D g, String text, int x, int top, int w, int bottom, boolean[] cut) {
        cut[0] = false;
        if (text.isBlank() || w < 40 || bottom - top < 24) {
            return null;
        }
        g.setFont(Theme.font(12));
        FontMetrics fm = g.getFontMetrics();
        int heart = 12;
        int textW = Math.max(20, w - 10 - heart - 6 - 10);
        int lineH = fm.getHeight();
        int room = Math.max(1, Math.min(BUBBLE_MAX_LINES, (bottom - top - 10) / lineH));
        List<String> lines = wrap(text, fm, textW);
        if (lines.size() > room) {
            cut[0] = true;
            List<String> shown = new ArrayList<>(lines.subList(0, room));
            shown.set(room - 1, Ui.fit(shown.get(room - 1) + " " + String.join(" ", lines.subList(room, lines.size())), fm, textW));
            lines = shown;
        }
        int bh = lines.size() * lineH + 10;
        g.setColor(Theme.SURFACE_MUTED);
        g.fillRoundRect(x, top, w, bh, 8, 8);
        g.setColor(Theme.CARD_EDGE);
        g.setStroke(new BasicStroke(1f));
        g.drawRoundRect(x, top, w - 1, bh - 1, 8, 8);
        Icons.draw(g, Icons.Kind.HEART, x + 9, top + 5 + (lineH - heart) / 2, heart, Theme.HEART);
        g.setColor(Theme.INK_SUB);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), x + 9 + heart + 6, top + 5 + fm.getAscent() + i * lineH);
        }
        return new Rectangle(x, top, w, bh);
    }

    /** 띄어쓰기 단위로 max 폭에서 줄을 바꾼다. 띄어쓰기 없이 긴 글은 글자(코드 포인트) 단위로 자른다. */
    static List<String> wrap(String text, FontMetrics fm, int max) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            while (word.codePointCount(0, word.length()) > 1 && fm.stringWidth(word) > max) {
                int cut = word.codePointCount(0, word.length()) - 1;
                while (cut > 1 && fm.stringWidth(word.substring(0, word.offsetByCodePoints(0, cut))) > max) {
                    cut--;
                }
                int end = word.offsetByCodePoints(0, cut);
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line = new StringBuilder();
                }
                lines.add(word.substring(0, end));
                word = word.substring(end);
            }
            String next = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(next) > max && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        lines.add(line.toString());
        return lines;
    }
}
