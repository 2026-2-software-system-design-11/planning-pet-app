package planningpet.schedule.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.model.AppData;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Slot;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskBook;
import planningpet.schedule.model.TimetableLayout;

/**
 * 일정관리의 일주일 시간표(07, 05 일정관리). 0시부터 다음 날 4시(28:00)까지 그린다(D-77). 옮기는 몫은 docs/porting/schedule.md
 * S5b, S5c2(누르기), S5d(자동 배치 뒤 진하게 보이기)와 docs/porting/drag.md C2d(끄는 동안), C2e(놓은 뒤 글 상자 자리). 놓기는
 * C2의 다른 몫이다.
 */
public final class TimetablePanel extends JComponent {
    /** 한 시간의 높이. */
    public static final int HOUR = 44;
    /** 왼쪽 시각 글 칸의 폭. */
    public static final int GUTTER = 52;
    /** 그리는 시간 수(D-77): 0시부터 다음 날 4시까지. */
    public static final int HOURS = Task.DAY_END / 60;
    /** 자정 아래 "다음 날" 칸의 바탕(D-77). */
    private static final Color NIGHT = Theme.NIGHT_TINT;
    /** 놓인 블록을 진하게 그리는 시간(D-89). */
    public static final int FLASH_MILLIS = 2000;
    /** 끄는 동안 굴리는 보이는 칸 위, 아래 끝 띠의 폭(px). */
    static final int EDGE = 30;
    private final AppData data;
    /** 보이는 주의 첫날(D-91). 일정관리 화면(S5c)이 주를 옮길 때 정한다. */
    LocalDate monday;
    /** 현재 시각(앱 하루 기준 분, -1이면 표시 안 함). 바쁜 2030 사용자를 위한 현재 시각선. */
    int nowMinute = -1;
    /** 마지막으로 그린 블록과 체크 칸의 자리. 누르기와 툴팁이 쓴다. */
    private final Map<Rectangle, Task> blocks = new LinkedHashMap<>();
    private final Map<Rectangle, Task> boxes = new LinkedHashMap<>();
    /** 열을 나눴거나 제목이 잘린 블록(D-87). 마지막으로 그린 모양이다. */
    private final Set<Task> narrow = new HashSet<>();
    /** 지금 진하게 그리는 블록과 그것을 끝내는 타이머(아직 없으면 null). */
    private final Set<Task> flashing = new HashSet<>();
    private Timer flashTimer;
    /** 놓은 자리 옆 글 상자(D-99, docs/porting/drag.md C2c). */
    final DropNote note = new DropNote();
    /** D-99: 끄는 중인 일(끌지 않으면 null)과 따라오는 상자의 자리(시간표 밖이면 null). */
    private Task dragging;
    private Spot dragSpot;
    /** 굴리다 남은 1px 아래 양. */
    private double rollRest;

    /** 시간표의 한 자리: 날짜와 앱 하루의 분(D-77). */
    record Spot(LocalDate day, int minute) {
    }

    /**
     * 체크 칸은 reward의 complete와 uncomplete를 부르고, 두 번 누르기와 오른쪽 버튼 메뉴는 onEdit, onDelete에 알린다. 여는 창은
     * S4와 삭제 확인이 잇는다(docs/porting/schedule.md S5c2).
     */
    public TimetablePanel(AppData data, RewardController reward, BiConsumer<Task, By> onEdit, Consumer<Task> onDelete) {
        this.data = data;
        add(note);
        setPreferredSize(new Dimension(300, HOUR * HOURS));
        setToolTipText("");
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                // 체크 칸은 왼쪽 버튼 한 번으로만 바뀐다. 나중에 그린(위에 있는) 블록의 것을 먼저 본다.
                Task boxed = null;
                for (Map.Entry<Rectangle, Task> b : boxes.entrySet()) {
                    if (b.getKey().contains(e.getPoint())) {
                        boxed = b.getValue();
                    }
                }
                if (boxed != null && e.getClickCount() == 1) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        // UC-07, UC-08: 끝내지 않은 일은 끝내고 끝낸 일은 체크를 푼다.
                        if (boxed.isDone()) {
                            reward.uncomplete(boxed, ListPlace.TIMETABLE);
                        } else {
                            reward.complete(boxed, ListPlace.TIMETABLE, null);
                        }
                    }
                    return;
                }
                Task t = at(e);
                if (t != null && e.getClickCount() == 2) {
                    onEdit.accept(t, new By(From.DOUBLE_CLICK, ListPlace.TIMETABLE));
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                // 운영체제마다 누를 때나 뗄 때 팝업 깃발이 서서 둘 다 본다(목록 줄과 같다).
                Task t = at(e);
                if (t != null && e.isPopupTrigger()) {
                    TaskMenu.of(data, ListPlace.TIMETABLE, onEdit, onDelete, t).show(TimetablePanel.this, e.getX(), e.getY());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                mousePressed(e);
            }
        });
    }

    /** h번째 시각 줄의 글. 자정 아래는 00:00부터 다시 적는다(D-77). */
    static String hourText(int h) {
        return String.format("%02d:00", h % 24);
    }

    /** 놓인 블록을 2초 동안 진하게 그린다(D-89). 다시 부르면 앞의 타이머를 멈추고 그때부터 2초다. */
    public void flash(Collection<Task> placed) {
        flashing.clear();
        flashing.addAll(placed);
        if (flashTimer != null) {
            flashTimer.stop();
        }
        flashTimer = new Timer(FLASH_MILLIS, e -> {
            flashing.clear();
            repaint();
        });
        flashTimer.setRepeats(false);
        flashTimer.start();
        repaint();
    }

    Timer flashTimer() {
        return flashTimer;
    }

    Set<Task> flashing() {
        return Collections.unmodifiableSet(flashing);
    }

    /** 마지막으로 그린 블록의 자리와 일정. 그린 차례다. */
    Map<Rectangle, Task> blockAreas() {
        return blocks;
    }

    /** 마지막으로 그린 체크 칸의 자리와 일정. 그린 차례다. */
    Map<Rectangle, Task> boxAreas() {
        return boxes;
    }

    /** 시간표 좌표 p의 날짜와 분. 날 칸 밖이면 null. */
    Spot spotAt(Point p) {
        int w = (getWidth() - GUTTER) / 7;
        boolean out = w <= 0 || p.x < GUTTER || p.x >= GUTTER + 7 * w || p.y < 0 || p.y >= getHeight();
        return out ? null : new Spot(monday.plusDays((p.x - GUTTER) / w), p.y * 60 / HOUR);
    }

    /** D-99: 끌기를 시작하거나(t) 끝낸다(null). 끄는 동안 놓을 수 없는 날을 흐린다. 끌기를 시작하면 글 상자를 닫는다. */
    void drag(Task t) {
        dragging = t;
        dragSpot = null;
        if (t != null) {
            note.close();
        }
        repaint();
    }

    /** D-99: 상자를 시간표 좌표 p로 옮긴다(p가 null이거나 시간표 밖이면 상자가 없다). 그 자리에 놓을 수 없으면 true. */
    boolean dragTo(Point p) {
        dragSpot = p == null ? null : spotAt(p);
        repaint();
        return dragSpot != null && blocked(dragging, dragSpot.day()) != null;
    }

    /** 따라오는 상자의 글: 놓을 시각("14:00~14:30")이나 까닭("지난 날"). 상자가 없으면 null. */
    String dragText() {
        if (dragging == null || dragSpot == null) {
            return null;
        }
        String why = blocked(dragging, dragSpot.day());
        int start = data.getBook().dropStart(dragSpot.minute(), dragging.getDurationMinutes());
        return why != null ? why : TaskBook.span(start, start + dragging.getDurationMinutes());
    }

    /**
     * 끄는 동안 상자에 보이는 까닭(05 일정관리 "끌어 놓기"). 놓을 수 있는 날이면 null. 07에 없어 앱의 오늘과 dropRange로 만든다
     * (drag.md 머리). 프로토타입은 TaskController.blocked였다. 목록 줄이 놓기 전에도 본다(C2f).
     */
    String blocked(Task t, LocalDate day) {
        LocalDate today = data.today();
        if (day.isBefore(today)) {
            return "지난 날";
        }
        List<LocalDate> range = data.getBook().dropRange(t, today);
        LocalDate last = range.size() > 1 ? range.get(1) : null;
        return day.isBefore(range.get(0)) || last != null && day.isAfter(last) ? md(range.get(0)) + "~" + md(last) + "만 돼요"
                : null;
    }

    private static String md(LocalDate d) {
        return d.getMonthValue() + "/" + d.getDayOfMonth();
    }

    /** 끄는 동안 흐리게 그리는 날(놓을 수 없는 날). 보이는 주의 차례다. */
    List<LocalDate> dimmed() {
        return dragging == null ? List.of()
                : IntStream.range(0, 7).mapToObj(monday::plusDays).filter(d -> blocked(dragging, d) != null).toList();
    }

    /**
     * D-99: 끄는 동안 보이는 칸 높이 height에서 마우스 높이 y일 때 굴리는 빠르기(1초에 몇 분, 아래로 +, 위로 -). 끝 띠 안쪽 경계에서
     * 60분, 끝에서 240분이고 그 사이는 끝에 가까울수록 빠르다. 끝 밖(머리줄 위, 시간표 아래 밖)은 240분이다.
     */
    static double rollSpeed(int y, int height) {
        int d = y < EDGE ? EDGE - y : y > height - EDGE ? y - (height - EDGE) : 0;
        return d == 0 ? 0 : (y < EDGE ? -1 : 1) * (60 + 180.0 * Math.min(d, EDGE) / EDGE);
    }

    /**
     * 끄는 동안 마우스가 보이는 칸 좌표 inView에 millis 동안 있었으면 굴리고, 그 자리의 시간표 좌표(보이는 칸 밖이면 null)를 돌려준다.
     * 마우스가 시간표(시각 글 칸 포함)의 가로 범위 밖(목록 위)이면 굴리지 않는다.
     */
    Point roll(Point inView, int millis) {
        JViewport view = (JViewport) getParent();
        if (inView.x >= 0 && inView.x < view.getWidth()) {
            rollRest += rollSpeed(inView.y, view.getHeight()) * HOUR / 60 * millis / 1000;
        } else {
            rollRest = 0;
        }
        int step = (int) rollRest;
        rollRest -= step;
        int y = view.getViewPosition().y + step;
        view.setViewPosition(new Point(0, Math.max(0, Math.min(getHeight() - view.getHeight(), y))));
        Point p = new Point(inView.x + view.getViewPosition().x, inView.y + view.getViewPosition().y);
        return getVisibleRect().contains(p) ? p : null;
    }

    /** 따라오는 상자의 크기: 날 칸 폭과 걸리는 시간만 한 높이. */
    Dimension boxSize(Task t) {
        return new Dimension((getWidth() - GUTTER) / 7 - 2, Math.max(t.getDurationMinutes() * HOUR / 60, 16));
    }

    /**
     * D-99: 놓은 결과 글 text를 놓인 블록 t의 날 칸 옆에, 놓지 못했거나(undo가 null) 블록이 없으면(t가 null, S344) 손을 놓은 시간표 좌표 at 옆에 보인다. text가
     * null이면(물음에서 취소) 없다. 결과는 C2b의 놓기가 내고 C2f의 목록 줄이 넘긴다(docs/porting/drag.md C2e).
     */
    void dropped(String text, Runnable undo, Task t, Point at) {
        int day = (getWidth() - GUTTER) / 7;
        if (text != null && (undo == null || t == null)) {
            note.open(text, undo, at.x + 12, at.y + 12, at.x - 12, null);
        } else if (text != null) {
            int x = GUTTER + (int) (t.getDate().toEpochDay() - monday.toEpochDay()) * day;
            int top = t.startMinute() * HOUR / 60;
            // 당겨진 블록의 위 끝이 보이는 칸 위면 시간표를 굴려 블록 위 끝과 글 상자를 함께 보인다.
            Rectangle seen = getVisibleRect();
            if (top < seen.y) {
                scrollRectToVisible(new Rectangle(0, top, 1, seen.height));
            }
            Slot s = TimetableLayout.of(timedOn(t.getDate())).stream().filter(o -> o.task() == t).findFirst()
                    .orElse(new Slot(t, 0, 1));
            note.open(text, undo, x + day + 2, top, x - 2, blockRect(x, t, s, day));
            // 블록 위에 뜬 글 상자도 보이게 굴린다.
            if (note.getY() < getVisibleRect().y) {
                scrollRectToVisible(note.getBounds());
            }
        }
    }

    /** 자리 e의 블록. 겹치면 나중에 그린(위에 있는) 것이다. 없으면 null. */
    private Task at(MouseEvent e) {
        Task hit = null;
        for (Map.Entry<Rectangle, Task> b : blocks.entrySet()) {
            if (b.getKey().contains(e.getPoint())) {
                hit = b.getValue();
            }
        }
        return hit;
    }

    /** 메모가 있는 블록에 마우스를 올리면 메모를 보인다(D-33). 좁은 블록은 전체 제목과 시각을 먼저 보인다(D-87). */
    @Override
    public String getToolTipText(MouseEvent e) {
        Task t = at(e);
        return t == null ? null : tip(t);
    }

    /** 블록의 툴팁. 마지막으로 그린 모양을 따른다. 좁지 않으면 목록 줄과 같은 메모 툴팁이다. 글자 수는 코드 포인트로 센다(06 읽는 법). */
    String tip(Task t) {
        String memo = TaskRows.memoTip(t);
        if (!narrow.contains(t)) {
            return memo;
        }
        String head = "<b>" + Ui.esc(t.getTitle()) + "</b> " + data.getBook().timeText(t);
        String m = t.getMemo();
        // 프로토타입과 일부러 다름: 프로토타입은 UTF-16 단위로 잘라 200번째 자리의 이모지를 반쪽으로 남겼다(porting/README.md 4절).
        String cut = m.codePointCount(0, m.length()) > 200 ? m.substring(0, m.offsetByCodePoints(0, 200)) + "…" : m;
        String body = m.isBlank() ? "" : "<br>" + Ui.esc(cut).replace("\n", "<br>");
        return "<html><div style='width:280px'>" + head + body + "</div></html>";
    }

    /** 07 seq-uc10: 그날 시간표에 놓이는 일정(끝낸 일 포함). 일정 목록의 차례라 뒤의 일이 위에 그려진다. */
    private List<Task> timedOn(LocalDate date) {
        LocalDate today = data.today();
        return data.getBook().getTasks().stream().filter(t -> t.onTimetable(today) && t.getDate().equals(date)).toList();
    }

    /** 왼쪽 끝이 x인 날 칸(폭 day)에서 열 s에 그리는 일정 t의 블록 자리. 높이는 16보다 작지 않다. */
    private static Rectangle blockRect(int x, Task t, Slot s, int day) {
        int w = day / s.columns();
        return new Rectangle(x + s.column() * w + 1, t.startMinute() * HOUR / 60, w - 2,
                Math.max(t.getDurationMinutes() * HOUR / 60, 16));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        int day = (getWidth() - GUTTER) / 7;
        g.setColor(Theme.CARD_TOP);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int today = (int) (data.today().toEpochDay() - monday.toEpochDay());
        if (today >= 0 && today < 7) {
            g.setColor(Theme.DAY);
            g.fillRect(GUTTER + today * day, 0, day, getHeight());
        }
        // D-77: 자정 아래 네 시간은 그날 밤에 이어진 "다음 날" 칸이다. 옅게 칠하고 시각을 00:00부터 다시 적는다.
        g.setColor(NIGHT);
        g.fillRect(GUTTER, 24 * HOUR, getWidth() - GUTTER, (HOURS - 24) * HOUR);
        for (int i = 0; i <= 7; i++) {
            g.setColor(Theme.GRID_LINE);
            g.drawLine(GUTTER + i * day, 0, GUTTER + i * day, getHeight());
        }
        g.setFont(Theme.font(11));
        for (int h = 0; h < HOURS; h++) {
            g.setColor(Theme.GRID_LINE);
            g.drawLine(GUTTER, h * HOUR, getWidth(), h * HOUR);
            g.setColor(Theme.INK_DIM);
            g.drawString(hourText(h), 8, h * HOUR + 13);
        }
        Graphics2D mid = (Graphics2D) g.create();
        mid.setColor(Theme.INK_SUB);
        mid.drawLine(GUTTER, 24 * HOUR, getWidth(), 24 * HOUR);
        mid.setFont(Theme.font(11));
        mid.drawString("자정", 6, 24 * HOUR - 4);
        mid.drawString("다음 날", 6, 24 * HOUR + 28);
        mid.dispose();
        blocks.clear();
        boxes.clear();
        narrow.clear();
        for (int i = 0; i < 7; i++) {
            List<Task> tasks = timedOn(monday.plusDays(i));
            Map<Task, Slot> slots = new HashMap<>();
            TimetableLayout.of(tasks).forEach(s -> slots.put(s.task(), s));
            for (Task t : tasks) {
                Rectangle r = blockRect(GUTTER + i * day, t, slots.get(t), day);
                blocks.put(r, t);
                block(g, r, t, slots.get(t));
            }
        }
        // 오늘 열에 현재 시각 표시선(Notion Calendar 스타일)
        if (today >= 0 && today < 7 && nowMinute >= 0 && nowMinute <= HOURS * 60) {
            int ny = nowMinute * HOUR / 60;
            int tx = GUTTER + today * day;
            g.setColor(Theme.DANGER);
            g.setStroke(new BasicStroke(1.6f));
            g.drawLine(tx, ny, tx + day, ny);
            g.fillOval(tx - 3, ny - 3, 7, 7);
            g.setStroke(new BasicStroke(1f));
        }
        paintDrag(g, day);
        g.dispose();
    }

    /** D-99: 놓을 수 없는 날을 회색으로 흐리고, 놓일 자리에 반투명 상자와 글을 그린다(놓을 수 없으면 회색 상자와 까닭). */
    private void paintDrag(Graphics2D g, int day) {
        if (dragging == null) {
            return;
        }
        g.setColor(new Color(0x8A, 0x96, 0xA0, 70));
        for (LocalDate d : dimmed()) {
            g.fillRect(GUTTER + (int) (d.toEpochDay() - monday.toEpochDay()) * day, 0, day, getHeight());
        }
        String text = dragText();
        if (text == null) {
            return;
        }
        boolean blocked = blocked(dragging, dragSpot.day()) != null;
        int start = data.getBook().dropStart(dragSpot.minute(), dragging.getDurationMinutes());
        Rectangle r = new Rectangle(GUTTER + (int) (dragSpot.day().toEpochDay() - monday.toEpochDay()) * day + 1,
                start * HOUR / 60, day - 2, Math.max(dragging.getDurationMinutes() * HOUR / 60, 16));
        g.setColor(blocked ? new Color(0xB0, 0xB8, 0xC0, 150) : new Color(0xC7, 0xF0, 0xE4, 170));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(blocked ? Theme.INK_DIM : Theme.MINT_DEEP);
        g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 10, 10);
        g.setColor(blocked ? Theme.INK_SUB : Theme.INK);
        g.setFont(Theme.font(11));
        g.drawString(text, r.x + 4, r.y + 13);
    }

    /** 블록 하나: Notion Calendar / Linear 스타일의 좌측 3px 액센트 바 + 둥근 모서리 블록. */
    private void block(Graphics2D g, Rectangle r, Task t, Slot s) {
        boolean plain = t.isDone() || t.getKind() == Kind.FIXED;
        boolean lit = flashing.contains(t);
        g.setColor(lit ? Theme.MINT_SELECTED : t.isDone() ? Theme.DAY : plain ? Theme.TRACK : Theme.MINT_SOFT);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        // 좌측 3px 액센트 바
        g.setColor(lit ? Theme.MINT_DEEP : t.isDone() ? Theme.INK_DIM : plain ? Theme.INK_SUB : Theme.MINT_DEEP);
        g.fillRoundRect(r.x, r.y, Math.min(3, r.width), r.height, 3, 3);
        g.setColor(lit ? Theme.MINT_DEEP : plain ? Theme.CARD_LINE : Theme.MINT_LINE);
        g.setStroke(new BasicStroke(lit ? 2f : 1f));
        g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 8, 8);
        g.setStroke(new BasicStroke(1f));
        Graphics2D text = (Graphics2D) g.create();
        text.clipRect(r.x, r.y, r.width, r.height);
        // D-35: 고정 일정 블록에도 체크 칸을 둔다. 좁은 블록에서는 블록 안으로 잘린다.
        Rectangle box = new Rectangle(r.x + 6, r.y + 4, 12, 12).intersection(r);
        boxes.put(box, t);
        text.setColor(Theme.CARD_TOP);
        text.fill(box);
        text.setColor(Theme.MINT_LINE);
        text.draw(box);
        if (t.isDone()) {
            text.setColor(Theme.MINT);
            text.drawPolyline(new int[] {box.x + 2, box.x + 5, box.x + 10}, new int[] {box.y + 6, box.y + 9, box.y + 3}, 3);
        }
        text.setFont(Theme.bold(12));
        text.setColor(t.isDone() ? Theme.INK_DIM : Theme.INK);
        int tx = r.x + 22;
        if (s.columns() > 1 || text.getFontMetrics().stringWidth(t.getTitle()) > r.x + r.width - tx - 2) {
            narrow.add(t);
        }
        text.drawString(t.getTitle(), tx, r.y + 14);
        if (t.isDone()) {
            text.drawLine(tx, r.y + 10, tx + text.getFontMetrics().stringWidth(t.getTitle()), r.y + 10);
        }
        text.dispose();
    }
}
