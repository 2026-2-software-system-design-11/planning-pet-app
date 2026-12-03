package planningpet.stats.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import javax.swing.Icon;
import planningpet.common.view.Icons;
import planningpet.common.view.Theme;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.Pose;
import planningpet.pet.model.WearId;
import planningpet.pet.view.PetRigArt;
import planningpet.schedule.model.Category;

/**
 * 통계 화면만 쓰는 그림. 아이콘은 common.view.Icons와 같이 24 칸 격자에 둥근 선으로 그리고 크기만큼 늘린다(디자인 시스템 9절).
 * 디자인 시스템 9절 표에 없는 통계만의 그림이라 Icons에 넣지 않고 따로 둔다(docs/porting/stats-screen.md S9a).
 */
public final class StatsArt {
    /** 셀 일정이 없을 때 카드에 쓰는 말(05 통계, D-55). */
    static final String NONE = "아직 셀 일정이 없어요";

    /**
     * 그림의 종류. 카드 제목의 과녁, 원 조각, 화살표 둘과 "?" 원, 기간 꺾쇠 둘, 미완료 일정 줄의 고리, 일정 유형(D-54)의 책, 아령, 노트북,
     * 컵, 꼬리표다.
     */
    enum Kind { TARGET, PIE, SWAP, HELP, LEFT, RIGHT, RING, BOOK, DUMBBELL, LAPTOP, CUP, TAG }

    /** 일정 유형마다 아이콘, 아이콘 색, 막대의 왼쪽과 오른쪽 색(디자인 시스템 10절, 2026-11-23 통계 예시). */
    record Look(Kind icon, Color ink, Color top, Color bottom) {
    }

    /** 기타는 연보라다. 회색은 흐림(끝냄, 못 누름)으로 읽혀 쓰지 않는다(D-97, 디자인 시스템 10절). */
    private static final Map<Category, Look> LOOKS = Map.of(
            Category.STUDY, new Look(Kind.BOOK, new Color(0x3A8EDB), new Color(0x62E2B6), new Color(0x2CC490)),
            Category.EXERCISE, new Look(Kind.DUMBBELL, new Color(0xE55C64), new Color(0x6CBBFF), new Color(0x3A8EF0)),
            Category.PROJECT, new Look(Kind.LAPTOP, new Color(0x8F55DD), new Color(0xC390FF), new Color(0x9B5DE5)),
            Category.PERSONAL, new Look(Kind.CUP, new Color(0xEE9A1C), new Color(0xFFDA55), new Color(0xF6B921)),
            Category.OTHER, new Look(Kind.TAG, new Color(0xA64DB8), new Color(0xE794F7), new Color(0xC760DB)));

    /** 머리 오른쪽에서 내다보는 고양이(05 통계, 디자인 시스템 10절). 1단계 리그 고양이의 머리로 한 번 그려 둔다(D-124). */
    static final BufferedImage PEEK_CAT = peekCat();
    /** 통계 화면일 때 사이드바 아래에서 자는 고양이(05 통계, D-50). 1단계 리그 고양이의 자기 자세로 방석 위에 한 번 그려 둔다(D-124). */
    static final BufferedImage SLEEP_CAT = sleepCat();

    private StatsArt() {
    }

    /** 128x112 투명 그림의 (64, 60)에 폭 112로 기본 목걸이를 한 고양이 머리를 그린다. */
    private static BufferedImage peekCat() {
        BufferedImage im = new BufferedImage(128, 112, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        PetRigArt.drawFace(g, PetKind.CAT, 1, Set.of(WearId.BASIC_NECKLACE), 64, 60, 112);
        g.dispose();
        return im;
    }

    /** 300x200 투명 그림에 하늘색 방석 두 타원을 깔고 기본 목걸이를 한 고양이의 자기 자세를 그린다. 숨쉬기 없이 t 0이다. */
    private static BufferedImage sleepCat() {
        BufferedImage im = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x9CC9EA));
        g.fill(new Ellipse2D.Double(24, 140, 252, 52));
        g.setColor(new Color(0xC6E2F5));
        g.fill(new Ellipse2D.Double(36, 136, 228, 40));
        PetRigArt.drawAt(g, PetKind.CAT, 1, Pose.SLEEP, Set.of(WearId.BASIC_NECKLACE), 0, 99, 150, 168, 230);
        g.dispose();
        return im;
    }

    /** 유형의 모양. 열쇠가 Category라 다섯 유형이 모두 표에 있다(docs/porting/stats-screen.md S9f). */
    static Look look(Category category) {
        return LOOKS.get(category);
    }

    /** Swing 부품에 붙이는 아이콘. */
    static Icon icon(Kind kind, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                draw((Graphics2D) g, kind, x, y, size, color);
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    /** (x, y)에서 size 크기로 그린다. 부르는 쪽의 그래픽 설정은 바꾸지 않는다. */
    static void draw(Graphics2D graphics, Kind kind, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        double k = size / 24.0;
        g.scale(k, k);
        g.setColor(color);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (kind) {
            case TARGET -> {
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Arc2D.Double(2.5, 3.5, 18, 18, 60, 300, Arc2D.OPEN));
                g.draw(new Ellipse2D.Double(7, 8, 9, 9));
                g.fill(new Ellipse2D.Double(10, 11, 3, 3));
                g.draw(path(11.5, 12.5, 19.5, 4.5));
                g.draw(path(17, 2.5, 17, 7, 21.5, 7));
            }
            case PIE -> {
                g.draw(new Arc2D.Double(3, 4, 17, 17, 90, 270, Arc2D.PIE));
                g.fill(new Arc2D.Double(5, 2, 17, 17, 0, 90, Arc2D.PIE));
            }
            case SWAP -> {
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(3, 8, 20, 8));
                g.draw(path(16, 4, 20, 8, 16, 12));
                g.draw(path(21, 16, 4, 16));
                g.draw(path(8, 12, 4, 16, 8, 20));
            }
            case HELP -> {
                g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Ellipse2D.Double(2.5, 2.5, 19, 19));
                Path2D q = new Path2D.Double();
                q.moveTo(9.2, 9.6);
                q.curveTo(9.2, 7.6, 10.6, 6.6, 12.1, 6.6);
                q.curveTo(13.8, 6.6, 15, 7.8, 15, 9.3);
                q.curveTo(15, 11.6, 12.2, 11.7, 12.2, 14);
                g.draw(q);
                g.fill(new Ellipse2D.Double(10.9, 16, 2.6, 2.6));
            }
            case LEFT -> {
                g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(14.5, 5.5, 8, 12, 14.5, 18.5));
            }
            case RIGHT -> {
                g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(9.5, 5.5, 16, 12, 9.5, 18.5));
            }
            case RING -> {
                g.setStroke(new BasicStroke(2.4f));
                g.draw(new Ellipse2D.Double(2.5, 2.5, 19, 19));
            }
            case BOOK -> {
                Path2D left = new Path2D.Double();
                left.moveTo(12, 6.5);
                left.curveTo(9.5, 4.8, 6, 4.6, 2.5, 5.5);
                left.lineTo(2.5, 18.5);
                left.curveTo(6, 17.6, 9.5, 17.8, 12, 19.5);
                left.closePath();
                g.draw(left);
                Path2D right = new Path2D.Double();
                right.moveTo(12, 6.5);
                right.curveTo(14.5, 4.8, 18, 4.6, 21.5, 5.5);
                right.lineTo(21.5, 18.5);
                right.curveTo(18, 17.6, 14.5, 17.8, 12, 19.5);
                right.closePath();
                g.draw(right);
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(5, 9, 9.5, 9.6));
                g.draw(path(5, 12.5, 9.5, 13.1));
                g.draw(path(14.5, 9.6, 19, 9));
                g.draw(path(14.5, 13.1, 19, 12.5));
            }
            case DUMBBELL -> {
                g.fill(new RoundRectangle2D.Double(1.5, 9, 3, 6, 1.5, 1.5));
                g.fill(new RoundRectangle2D.Double(4.5, 6, 3.6, 12, 2, 2));
                g.fill(new RoundRectangle2D.Double(19.5, 9, 3, 6, 1.5, 1.5));
                g.fill(new RoundRectangle2D.Double(15.9, 6, 3.6, 12, 2, 2));
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(8, 12, 16, 12));
            }
            case LAPTOP -> {
                g.draw(new RoundRectangle2D.Double(4.5, 5, 15, 10.5, 2.5, 2.5));
                g.draw(path(2, 18.5, 22, 18.5));
                g.draw(path(4.5, 15.5, 2.5, 18.5));
                g.draw(path(19.5, 15.5, 21.5, 18.5));
            }
            case CUP -> {
                Path2D cup = new Path2D.Double();
                cup.moveTo(4, 9);
                cup.lineTo(16.5, 9);
                cup.lineTo(16, 16);
                cup.curveTo(15.8, 18.5, 14, 20, 11.5, 20);
                cup.lineTo(9, 20);
                cup.curveTo(6.5, 20, 4.7, 18.5, 4.5, 16);
                cup.closePath();
                g.draw(cup);
                g.draw(new Arc2D.Double(13.5, 10, 7, 6, -90, 180, Arc2D.OPEN));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path(8, 6.5, 8.6, 4.8, 8, 3));
                g.draw(path(12, 6.5, 12.6, 4.8, 12, 3));
            }
            case TAG -> {
                g.draw(path(3.5, 4.5, 11.5, 4.5, 20.5, 13.5, 13.5, 20.5, 3.5, 11.5, 3.5, 4.5));
                g.fill(new Ellipse2D.Double(6.5, 7.5, 3, 3));
            }
        }
        g.dispose();
    }

    /** 카드 제목 오른쪽 위의 흐린 발자국 둘(디자인 시스템 10절). x는 큰 발자국의 왼쪽 끝이다. */
    static void paws(Graphics2D g, int x, int y) {
        Color c = new Color(Theme.MINT_SELECTED.getRed(), Theme.MINT_SELECTED.getGreen(), Theme.MINT_SELECTED.getBlue(), 150);
        Icons.draw(g, Icons.Kind.PAW, x, y + 10, 22, c);
        Icons.draw(g, Icons.Kind.PAW, x + 18, y, 18, c);
    }

    /** 점을 차례로 잇는 선. */
    private static Path2D path(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        return p;
    }

    /** 통계 부품이 같이 쓰는 매끄럽게 그리기 설정. 받은 그래픽에 건다. */
    static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }
}
