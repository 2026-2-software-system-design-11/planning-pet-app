package planningpet.schedule.view;

import static java.awt.event.MouseEvent.MOUSE_DRAGGED;
import static java.awt.event.MouseEvent.MOUSE_PRESSED;
import static java.awt.event.MouseEvent.MOUSE_RELEASED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.Press;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.ThemeOn;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.EditScope;
import planningpet.schedule.model.Repeat;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDiff;
import planningpet.usage.MemoryUsageLog;
import planningpet.usage.model.Ref;

/**
 * 목록 줄 끌기. 번호는 docs/porting/drag.md C2f 2절. 앱 창 1000x680의 일정관리(804 x 564)를 뿌리 판에 넣어 배치하고 시간표 맨 위는
 * 13:00이다. 굴림 타이머가 끼어들지 않게 이벤트 스레드에서 한 번에 본다. 놓기는 C2b라 받은 값을 적는 가짜 놓기 함수를 넣는다.
 */
@ExtendWith(ThemeOn.class)
class TaskRowDragTest {
    private AppData data;
    private ScheduleScreen screen;
    private JRootPane root;
    /** 놓기 함수가 받은 "제목 날 분"과 되돌리기 함수가 불린 "되돌리기". */
    private final List<String> got = new ArrayList<>();

    /** 앱 시각 now의 일정관리를 뿌리 판에 넣어 804 x 564로 배치하고 시간표 맨 위를 13:00에 둔다. */
    private void open(String now, Task... tasks) {
        data = Apps.data(now, tasks);
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        screen = new ScheduleScreen(data, app, new RewardController(data, app), Apps.clock(now));
        root = new JRootPane();
        root.setContentPane(screen);
        Snap.layOut(root, 804, 564);
        screen.refresh();
        Snap.layOut(root, 804, 564);
        screen.scroll.getViewport().setViewPosition(new Point(0, 572));
    }

    /** 글이 text인 놓기의 결과. */
    private static TaskSave said(String text) {
        return new TaskSave(TaskSave.How.SAVED, TaskDiff.NONE, text);
    }

    /** 놓기 함수 자리에 받은 값을 적는 가짜를 넣는다. reason이 null이면 그 자리에 놓고 "놓았어요", 아니면 reason을 돌려준다. */
    private void fake(String reason) {
        screen.onPlace = (t, day, minute) -> {
            got.add(t.getTitle() + " " + day + " " + minute);
            if (reason == null) {
                data.getBook().placeAt(t, day, data.getBook().dropStart(minute, t.getDurationMinutes()), EditScope.ONLY_THIS);
            }
            return said(reason == null ? "놓았어요" : reason);
        };
        screen.onUndo = () -> {
            got.add("되돌리기");
            return null;
        };
    }

    private JComponent row(int i) {
        return (JComponent) screen.untimed.getComponent(i);
    }

    /** i번째 줄의 where 자리 부품(제목 칸은 CENTER, 체크박스 칸은 WEST). */
    private JComponent part(int i, String where) {
        return (JComponent) ((BorderLayout) row(i).getLayout()).getLayoutComponent(where);
    }

    private JComponent title(int i) {
        return part(i, BorderLayout.CENTER);
    }

    /** day일 칸의 가운데, 14:08 자리(시간표 좌표, 앱 하루의 분 848). */
    private static Point at(int day) {
        return new Point(52 + (day - 16) * 62 + 31, 622);
    }

    /** c를 (10, 10)에서 누르고 시간표 좌표 to로 끈다. */
    private void drag(Component c, Point... to) {
        Input.mouse(c, MOUSE_PRESSED, 10, 10);
        for (Point p : to) {
            move(c, MOUSE_DRAGGED, p);
        }
    }

    /** 시간표 좌표 p를 c의 좌표로 바꿔 마우스 사건 하나를 보낸다. */
    private void move(Component c, int id, Point p) {
        Point q = SwingUtilities.convertPoint(screen.table, p, c);
        Input.mouse(c, id, q.x, q.y);
    }

    private int returning() {
        return root.getLayeredPane().getComponentsInLayer(JLayeredPane.DRAG_LAYER).length;
    }

    /** 진한(알파 255) 화소가 있는가. 흐린 줄은 겹쳐 그린 칸마다 알파 0.4라 255에 닿지 않는다. */
    private static boolean dark(JComponent c) {
        return Arrays.stream(Snap.pixels(Snap.paint(c))).anyMatch(p -> p >>> 24 == 255);
    }

    private static void edt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    @Test
    void tEdit17PlaceGetsDayAndMinute() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            fake(null);
            drag(title(0), at(19));
            move(title(0), MOUSE_RELEASED, at(19));
            assertEquals(List.of("과제 2026-11-19 848"), got);
            assertEquals(List.of("놓았어요", true, true), List.of(screen.table.note.text.getText(), screen.table.note.isVisible(),
                    screen.table.note.undo.isVisible()));
        });
    }

    /** 놓을 수 없는 11-16, 11-21은 되돌리기 없는 3초 글, 11-18은 되돌리기와 5초다. */
    @Test
    void tEdit19PeriodDays() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("P", d(16)).period(d(16), d(20)).task());
            List<Object> notes = new ArrayList<>();
            for (int day : new int[] {16, 21, 18}) {
                fake(day == 18 ? null : "까닭");
                drag(title(0), at(day));
                move(title(0), MOUSE_RELEASED, at(day));
                notes.add(screen.table.note.undo.isVisible() + " " + screen.table.note.timer.getInitialDelay());
            }
            assertEquals(List.of("P 2026-11-16 848", "P 2026-11-21 848", "P 2026-11-18 848"), got);
            assertEquals(List.of("false 3000", "false 3000", "true 5000"), notes);
        });
    }

    /** 놓는 사이 그 일이 끝나 뒤 사본만 놓였으면 손을 놓은 자리 옆에 되돌리기가 있는 글 상자다(06 22번, S344). */
    @Test
    void eDrag5LeftOutDay() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            screen.onPlace = (t, day, minute) -> {
                data.getBook().delete(t, DeleteScope.ONLY_THIS);
                return said("11/20 14:00~14:30에 놓았어요");
            };
            drag(title(0), at(19));
            move(title(0), MOUSE_RELEASED, at(19));
            assertEquals(List.of(true, true, at(19).y + 12), List.of(screen.table.note.isVisible(), screen.table.note.undo.isVisible(),
                    screen.table.note.getY()));
        });
    }

    /** 놓는 사이 다른 앱이 시각을 정해 끝낸 일의 블록으로 굴러가지 않고 손을 놓은 자리 옆에 글 상자가 뜬다(S340). */
    @Test
    void eDrag7DoneDay() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            screen.onPlace = (t, day, minute) -> {
                data.getBook().placeAt(t, d(17), 540, EditScope.ONLY_THIS);
                new RewardController(data, new AppController(data, new MemoryStore(), e -> { })).complete(t);
                screen.refresh();
                return said("11/20 14:00~14:30에 놓았어요");
            };
            JComponent held = title(0);
            drag(held, at(19));
            move(held, MOUSE_RELEASED, at(19));
            assertEquals(List.of(at(19).y + 12, 572), List.of(screen.table.note.getY(), screen.scroll.getViewport().getViewPosition().y));
        });
    }

    /** 놓는 사이 다른 앱 때문에 놓을 수 없는 날이 되어 목록이 다시 그려져도 되돌리기 없는 까닭 글이고, 상자는 새 줄 자리로 돌아간다. */
    @Test
    void eDrag6ReturnsToNewRow() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(18)).task(), task("빨래", d(19)).task());
            screen.onPlace = (t, day, minute) -> {
                data.getBook().update(t, task("과제", d(20)).period(d(20), d(22)).draft(), EditScope.ONLY_THIS);
                screen.refresh();
                return said("까닭");
            };
            JComponent held = title(0);
            drag(held, at(18));
            move(held, MOUSE_RELEASED, at(18));
            assertEquals(List.of(true, false, 1), List.of(screen.table.note.isVisible(), screen.table.note.undo.isVisible(), returning()));
            DragReturn r = (DragReturn) root.getLayeredPane().getComponentsInLayer(JLayeredPane.DRAG_LAYER)[0];
            Point p = SwingUtilities.convertPoint(screen.table, at(18), root.getLayeredPane());
            assertEquals(SwingUtilities.convertRectangle(screen.untimed, row(1).getBounds(), root.getLayeredPane()), r.to);
            assertEquals(List.of(p.x, p.y), List.of((int) r.from.getCenterX(), (int) r.from.getCenterY()));
        });
    }

    /** 놓기를 진짜 controller에 잇고 데이터 변경 알림에 화면을 건다. 화면과 같은 데이터를 쓰는 controller를 돌려준다. */
    private AppController wire() {
        AppController app = new AppController(data, new MemoryStore(), e -> { });
        TaskController tasks = new TaskController(data, app);
        screen.onPlace = (t, day, minute) -> tasks.placeAt(t, day, minute, o -> true, () -> EditScope.THIS_AND_AFTER);
        screen.onUndo = () -> tasks.undoPlace().text();
        data.onChange(screen::refresh);
        return app;
    }

    /** 첫 줄을 11-19에 놓는다. */
    private void dropFirst() {
        JComponent held = title(0);
        drag(held, at(19));
        move(held, MOUSE_RELEASED, at(19));
    }

    /** 이 앱이 놓은 일의 시각을 바꾸거나 지우면 글 상자가 사라지고, 걸리는 시간만 바꾸거나 다른 앱이 바꾸면 남는다(D-138). */
    @Test
    void eDrag8NoteCloses() throws Exception {
        edt(() -> {
            List<Boolean> seen = new ArrayList<>();
            for (int n = 0; n < 4; n++) {
                Task t = task("과제", d(17)).task();
                open("2026-11-17T10:00", t);
                AppController app = wire();
                dropFirst();
                Runnable late = () -> data.getBook().update(t, task("과제", d(19)).at("16:00").draft(), EditScope.ONLY_THIS);
                if (n == 3) {
                    late.run();
                    screen.refresh();
                }
                app.change("변경", List.<Runnable>of(() -> data.getBook().delete(t, DeleteScope.ONLY_THIS), late,
                        () -> data.getBook().update(t, task("과제", d(19)).at("14:00").minutes(90).draft(), EditScope.ONLY_THIS), () -> { }).get(n));
                seen.add(screen.table.note.isVisible());
            }
            assertEquals(List.of(false, false, true, true), seen);
        });
    }

    /** 되돌리면 같은 자리의 글 상자가 남은 날을 알리는 글을 되돌리기 없이 3초 보이고, 글이 없으면 사라진다. */
    @Test
    void eDrag9UndoText() throws Exception {
        edt(() -> {
            for (boolean edited : new boolean[] {true, false}) {
                Task t = task("운동", d(18)).id("w18").series("S", Repeat.DAILY).task();
                Task next = task("운동", d(20)).id("w20").series("S", Repeat.DAILY).task();
                open("2026-11-17T10:00", t, next);
                AppController app = wire();
                dropFirst();
                Point at = screen.table.note.getLocation();
                app.change("변경", () -> {
                    if (edited) {
                        data.getBook().update(next, task("운동", d(20)).at("08:00").draft(), EditScope.ONLY_THIS);
                    }
                });
                screen.table.note.undo.doClick(0);
                assertEquals(edited, screen.table.note.isVisible());
                if (edited) {
                    assertEquals(List.of("바꾼 날은 그대로 두고 되돌렸어요", false, 3000, at.y), List.of(screen.table.note.text.getText(),
                            screen.table.note.undo.isVisible(), screen.table.note.timer.getInitialDelay(), screen.table.note.getY()));
                }
            }
        });
    }

    /** 놓는 사이 다른 앱이 지운 일은 줄이 없어 상자가 돌아가지 않는다. 다른 줄로도 가지 않는다(D-137). */
    @Test
    void eDrag10GoneRowDoesNotReturn() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(18)).task(), task("빨래", d(19)).task());
            screen.onPlace = (t, day, minute) -> {
                data.getBook().delete(t, DeleteScope.ONLY_THIS);
                screen.refresh();
                return said("까닭");
            };
            JComponent held = title(0);
            drag(held, at(16));
            move(held, MOUSE_RELEASED, at(16));
            assertEquals(List.of(true, false, 0), List.of(screen.table.note.isVisible(), screen.table.note.undo.isVisible(), returning()));
        });
    }

    /** 다시 그려진 목록에 줄이 남아도, 되돌리기가 있는 글이거나 물음에서 취소해 글이 없으면 상자가 돌아가지 않는다(S344, O7). */
    @Test
    void eDrag11NoReturnWithUndoOrNoText() throws Exception {
        edt(() -> {
            List<Object> seen = new ArrayList<>();
            for (String text : new String[] {"놓았어요", null}) {
                for (int day : new int[] {19, 16}) {
                    if (text == null || day == 19) {
                        open("2026-11-17T10:00", task("과제", d(18)).task());
                        screen.onPlace = (t, to, minute) -> {
                            screen.refresh();
                            return said(text);
                        };
                        JComponent held = title(0);
                        drag(held, at(day));
                        move(held, MOUSE_RELEASED, at(day));
                        seen.add((screen.table.note.isVisible() && screen.table.note.undo.isVisible()) + " " + returning());
                    }
                }
            }
            assertEquals(List.of("true 0", "false 0", "false 0"), seen);
        });
    }

    @Test
    void tEdit21PastDueNotDraggable() throws Exception {
        edt(() -> {
            open("2026-11-18T10:00", task("Q", d(10)).period(d(10), d(16)).task());
            fake(null);
            assertFalse(row(0).getCursor() == DragCursors.OPEN);
            drag(title(0), new Point(30, 10));
            move(title(0), MOUSE_RELEASED, at(18));
            assertEquals(List.of(), screen.table.dimmed());
            assertEquals(List.of(), got);
        });
    }

    /** 체크박스, 5px와 6px, 머리줄 위에 놓기, 마우스 모양, 11-18에 놓기. */
    @Test
    void tEdit24GrabRow() throws Exception {
        edt(() -> {
            Task t = task("과제", d(17)).task();
            open("2026-11-17T10:00", t);
            fake(null);
            Component box = part(0, BorderLayout.WEST).getComponent(0);
            drag(box, at(18));
            // 창에서는 체크박스 밖으로 나가면 나감 사건이 온다(drag.md C2f 알게 된 것).
            Input.mouse(box, java.awt.event.MouseEvent.MOUSE_EXITED);
            move(box, MOUSE_RELEASED, at(18));
            assertEquals(List.of(false, List.of()), List.of(t.isDone(), screen.table.dimmed()));
            assertSame(DragCursors.OPEN, row(0).getCursor());
            Input.mouse(title(0), MOUSE_PRESSED, 10, 10);
            Input.mouse(title(0), MOUSE_DRAGGED, 15, 10);
            assertEquals(List.of(), screen.table.dimmed());
            Input.mouse(title(0), MOUSE_DRAGGED, 16, 10);
            assertEquals(List.of(d(16)), screen.table.dimmed());
            move(title(0), MOUSE_RELEASED, new Point(100, 562));
            assertEquals(List.of(), got);
            drag(title(0), at(16));
            assertSame(DragCursors.NO, title(0).getCursor());
            move(title(0), MOUSE_DRAGGED, at(18));
            assertSame(DragCursors.GRAB, title(0).getCursor());
            move(title(0), MOUSE_RELEASED, at(18));
            assertEquals(List.of("과제 2026-11-18 848"), got);
        });
    }

    /** 놓은 글과 되돌리기, 까닭 글, 다시 끌기 시작. */
    @Test
    void tEdit25NoteAndUndo() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            fake(null);
            drag(title(0), at(18));
            move(title(0), MOUSE_RELEASED, at(18));
            DropNote note = screen.table.note;
            assertEquals(List.of(true, 5000), List.of(note.undo.isVisible(), note.timer.getInitialDelay()));
            note.undo.doClick(0);
            assertEquals(List.of("과제 2026-11-18 848", "되돌리기"), got);
            assertFalse(note.isVisible());
            fake("지난 날에는 놓을 수 없어요");
            drag(title(0), at(16));
            move(title(0), MOUSE_RELEASED, at(16));
            assertEquals(List.of("지난 날에는 놓을 수 없어요", false, 3000), List.of(note.text.getText(), note.undo.isVisible(),
                    note.timer.getInitialDelay()));
            drag(title(0), at(18));
            assertFalse(note.isVisible());
            move(title(0), MOUSE_RELEASED, new Point(100, 562));
        });
    }

    /** 끄는 동안 흐린 줄과 굴림 타이머, Esc, 이어서 놓기. */
    @Test
    void tEdit26DimRowAndEsc() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            fake(null);
            drag(title(0), at(18));
            assertTrue(!dark(row(0)) && screen.untimed.rolling.isRunning());
            javax.swing.Timer roll = screen.untimed.rolling;
            for (AWTEventListener l : Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.KEY_EVENT_MASK)) {
                l.eventDispatched(new KeyEvent(row(0), KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
            }
            assertEquals(List.of(List.of(), true, false, 1), List.of(screen.table.dimmed(), dark(row(0)), roll.isRunning(), returning()));
            assertNull(screen.untimed.rolling);
            move(title(0), MOUSE_RELEASED, at(18));
            assertEquals(List.of(), got);
        });
    }

    @Test
    void tEdit28DropOutsideTable() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            fake("지난 날에는 놓을 수 없어요");
            drag(title(0), at(18));
            Input.mouse(title(0), MOUSE_RELEASED, 10, 10);
            assertEquals(List.of(List.of(), false, 1), List.of(got, screen.table.note.isVisible(), returning()));
            drag(title(0), at(16));
            move(title(0), MOUSE_RELEASED, at(16));
            assertEquals(List.of("지난 날에는 놓을 수 없어요", true, 2), List.of(screen.table.note.text.getText(),
                    screen.table.note.isVisible(), returning()));
        });
    }

    /** 기간 할 일의 첫날 줄을 끌면 마감 날 줄도 흐리다. */
    @Test
    void eDrag1BothPeriodRows() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("P", d(17)).period(d(17), d(20)).task());
            drag(title(0), at(18));
            assertEquals(List.of(false, false), List.of(dark(row(0)), dark(row(1))));
            move(title(0), MOUSE_RELEASED, new Point(100, 562));
        });
    }

    @Test
    void eDrag2RightButton() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            JComponent c = title(0);
            c.dispatchEvent(new java.awt.event.MouseEvent(c, MOUSE_PRESSED, 0, java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 10, 10, 1,
                    false, java.awt.event.MouseEvent.BUTTON3));
            Input.mouse(c, MOUSE_DRAGGED, 30, 10);
            assertEquals(List.of(), screen.table.dimmed());
            assertNull(screen.untimed.lifted);
        });
    }

    /** 끌기를 시작하고 멈출 때 마감 날 줄까지 다시 그리라고 한다(프로토타입과 일부러 다름). */
    @Test
    void eDrag4RepaintBothRows() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("P", d(17)).period(d(17), d(20)).task());
            for (int step = 0; step < 2; step++) {
                try (Input.Dirty dirty = Input.dirty()) {
                    if (step == 0) {
                        drag(title(0), at(18));
                    } else {
                        move(title(0), MOUSE_RELEASED, new Point(100, 562));
                    }
                    assertTrue(dirty.who().contains(screen.untimed), "걸음 " + step);
                }
            }
        });
    }

    /** 처음 놓기 함수는 글 없이 null이라 물음에서 취소한 때와 같다(열린 선택 O7 잠정). */
    @Test
    void eDrag3CancelledQuestion() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            drag(title(0), at(18));
            move(title(0), MOUSE_RELEASED, at(18));
            assertEquals(List.of(false, 0, List.of()), List.of(screen.table.note.isVisible(), returning(), screen.table.dimmed()));
        });
    }

    /** design-system.md 11절: 줄 바탕을 누르면 줄이, 줄 안 체크를 누르면 체크만 눌린다(PR-10). 끌기가 시작되면 줄의 눌림은 바로 0이다(PR-11). */
    @Test
    void rowPressGivesWayToPartsAndToDrag() throws Exception {
        edt(() -> {
            try (PressClock clock = new PressClock()) {
                open("2026-11-17T10:00", task("과제", d(17)).task(), task("빨래", d(17)).task());
                fake(null);
                Component box = part(1, BorderLayout.WEST).getComponent(0);
                Input.mouse(box, MOUSE_PRESSED);
                Input.mouse(row(0), MOUSE_PRESSED);
                clock.at(80);
                assertEquals(List.of(1.0, 0.0, 1.0), List.of(Press.of(row(0)).value(), Press.of(row(1)).value(),
                        Press.of((JComponent) box).value()));
                Input.mouse(row(0), MOUSE_RELEASED);
                Input.mouse(title(0), MOUSE_PRESSED, 10, 10);
                clock.at(400);
                assertEquals(1, Press.of(row(0)).value(), 1e-9);
                Input.mouse(title(0), MOUSE_DRAGGED, 17, 10);
                assertEquals(0, Press.of(row(0)).value(), 1e-9);
                move(title(0), MOUSE_RELEASED, at(19));
            }
        });
    }

    /** 끌기마다 기록 하나다. 5px 안에서 놓으면 없다(docs/data/events-d.md). */
    @Test
    void dragEnded() throws Exception {
        edt(() -> {
            open("2026-11-17T10:00", task("과제", d(17)).task());
            MemoryUsageLog log = MemoryUsageLog.on(data, Apps.clock("2026-11-17T10:00"));
            wire();
            Input.mouse(title(0), MOUSE_PRESSED, 10, 10);
            Input.mouse(title(0), MOUSE_RELEASED, 10, 10);
            for (Point to : new Point[] {new Point(-200, 622), at(16)}) {
                drag(title(0), to);
                move(title(0), MOUSE_RELEASED, to);
            }
            drag(title(0), at(18));
            for (AWTEventListener l : Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.KEY_EVENT_MASK)) {
                l.eventDispatched(new KeyEvent(row(0), KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
            }
            move(title(0), MOUSE_RELEASED, at(18));
            dropFirst();
            assertEquals(List.of("outside", "past_day", "escaped", "placed"), log.all("task_drag_ended").stream().map(m -> m.get("outcome")).toList());
            Map<String, Object> want = Map.of("task_ref", Ref.task("과제"), "is_sample", false, "outcome", "outside", "is_period", false, "is_series", false);
            assertEquals(want, log.without("drag_seconds", "task_drag_ended").get(0));
        });
    }
}
