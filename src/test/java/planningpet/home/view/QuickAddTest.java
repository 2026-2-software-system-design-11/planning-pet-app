package planningpet.home.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static planningpet.schedule.model.Tasks.d;
import static planningpet.schedule.model.Tasks.task;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.Examples;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.home.controller.HomeController;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.controller.TaskSave;
import planningpet.schedule.model.Category;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.Kind;
import planningpet.schedule.model.Task;
import planningpet.schedule.model.TaskDiff;
import planningpet.schedule.model.TaskDraft;

/** 홈 빠른 추가 줄의 Enter와 "추가". 번호는 docs/porting/quick-add.md C4a 2절. */
@ExtendWith(ThemeOn.class)
class QuickAddTest {
    private final List<TaskDraft> sent = new ArrayList<>();
    private final MemoryStore store = new MemoryStore();
    /** 저장 실패 창에 넘긴 글. */
    private final List<String> errors = new ArrayList<>();
    private AppData data;
    private AppController app;
    private TaskController tasks;
    private int heard;
    /** 겹침 물음 함수가 불린 수. */
    private int asked;

    /** 오늘 11-14 15:23, 보고서 10:00 60분과 시각 없는 토익 공부가 있는 홈. */
    private MainScreen screen() {
        return screen("2026-11-14T15:23", task("보고서", d(14)).at("10:00").minutes(60).task(),
                task("토익 공부", d(14)).seq(2).task());
    }

    /** now에 일정 list가 있는 홈. 빠른 추가는 받은 초안을 적고 TaskController.add로 넣는다(겹치면 넣기). */
    private MainScreen screen(String now, Task... list) {
        data = Apps.data(now, list);
        data.setNextSeq(list.length + 1);
        app = new AppController(data, store, errors::add);
        MainScreen m = new MainScreen(data, app, new HomeController(data, app), new RewardController(data, app));
        tasks = new TaskController(data, app);
        m.onQuickAdd = d -> {
            sent.add(d);
            return tasks.add(d, o -> ++asked > 0);
        };
        data.onChange(m::refresh);
        data.onChange(() -> heard++);
        m.refresh();
        return m;
    }

    /** 칸에 text를 쓰고 Enter를 누른 뒤의 말풍선 글. */
    private String put(MainScreen m, String text) {
        m.quick.setText(text);
        m.quick.postActionEvent();
        return app.getBubble().getLine();
    }

    /** 일정의 제목을 넣은 차례로. */
    private List<String> titles() {
        return data.getBook().getTasks().stream().map(Task::getTitle).toList();
    }

    /** 목록의 묶음 글과 줄의 제목. */
    private static String rows(MainScreen m) {
        List<String> out = new ArrayList<>();
        for (Component c : m.rows.getComponents()) {
            if (c instanceof JLabel l) {
                out.add(l.getText());
            } else if (c instanceof AbstractButton b) {
                out.add(b.getText());
            } else {
                JComponent check = (JComponent) ((JPanel) ((JPanel) c).getComponent(0)).getComponent(0);
                out.add(((Task) check.getClientProperty(Task.class)).getTitle());
            }
        }
        return String.join(" / ", out);
    }

    @Test
    void T_VAL_1_quickStrips() {
        MainScreen m = screen();
        m.quick.setText("  과제  ");
        m.quick.postActionEvent();
        Task made = data.getBook().getTasks().get(2);
        assertEquals(List.of("과제", d(14), 30, false, ""), List.of(made.getTitle(), made.getDate(), made.getDurationMinutes(),
                made.timed(), m.quick.getText()));
    }

    @Test
    void T_DEF_1_quickSelectedDay() {
        MainScreen m = screen();
        m.showDay(d(20));
        m.quick.setText("과제");
        m.quick.postActionEvent();
        assertEquals(d(20), data.getBook().getTasks().get(2).getDate());
    }

    @Test
    void eQuick1Blank() {
        MainScreen m = screen();
        m.quick.postActionEvent();
        m.quick.setText("   ");
        m.quick.postActionEvent();
        assertEquals(List.of("", "   "), sent.stream().map(TaskDraft::title).toList());
        assertEquals(List.of("   ", 2, 0, 0, false), List.of(m.quick.getText(), titles().size(), store.saves, heard,
                m.quickButton.isEnabled()));
    }

    @Test
    void eQuick2Draft() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of(new TaskDraft(Kind.TASK, "새 일", Category.OTHER, d(14), null, null, 30, "", null, null, false, null,
                d(14), false)), sent);
    }

    @Test
    void eQuick3ButtonIsEnter() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quickButton.doClick();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of(2, sent.get(0)), List.of(sent.size(), sent.get(1)));
        assertEquals(List.of("보고서", "토익 공부", "새 일", "새 일"), titles());
    }

    @Test
    void eQuick4AfterAdd() {
        MainScreen m = screen();
        m.quick.setText("새 일");
        m.quick.postActionEvent();
        assertEquals(List.of("", false, 1, 1, "보고서 / 시각 없는 할 일 / 토익 공부 / 새 일"),
                List.of(m.quick.getText(), m.quickButton.isEnabled(), store.saves, heard, rows(m)));
    }

    /** c 안의 거르기 단추(글이 name으로 시작). */
    private static JToggleButton pill(Container c, String name) {
        for (Component k : c.getComponents()) {
            JToggleButton b = k instanceof JToggleButton t && t.getText().startsWith(name) ? t : k instanceof Container in ? pill(in, name) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    /** 거르기 name을 누르고 text를 빠른 추가한 뒤 골라진 거르기와 목록. */
    private String addUnder(String name, String text) {
        MainScreen m = screen("2026-11-14T15:23", task("보고서", d(14)).at("10:00").minutes(60).task());
        pill(m, name).doClick(0);
        put(m, text);
        String on = List.of("전체", "미완료", "마감 임박").stream().filter(n -> pill(m, n).isSelected()).toList().toString();
        return on + " " + rows(m);
    }

    @Test
    void tList15QuickAddUnderFilter() {
        assertEquals("[전체] 보고서 / 시각 없는 할 일 / 새 일", addUnder("마감 임박", "새 일"));
        assertEquals("[마감 임박] 레포트", addUnder("마감 임박", "11월 16일까지 레포트"));
        assertEquals("[전체] 보고서 / 기간 안에 할 일 / 레포트", addUnder("마감 임박", "11월 25일까지 레포트"));
        assertEquals("[마감 임박] 마감이 가까운 할 일이 없어요", addUnder("마감 임박", "내일 오후 3시 팀 회의"));
        assertEquals("[전체] 보고서 / 시각 없는 할 일 / 운동", addUnder("마감 임박", "매일 운동"));
        assertEquals("[미완료] 보고서 / 시각 없는 할 일 / 새 일", addUnder("미완료", "새 일"));
        store.failing = true;
        assertEquals("[마감 임박] 마감이 가까운 할 일이 없어요", addUnder("마감 임박", "새 일"));
    }

    @Test
    void eQuick5Refused() {
        MainScreen m = screen();
        m.onQuickAdd = d -> new TaskSave(TaskSave.How.CANCELED, TaskDiff.NONE, null);
        m.quick.setText("새 일");
        m.quickButton.doClick();
        assertEquals(List.of("새 일", true, "보고서 / 시각 없는 할 일 / 토익 공부"), List.of(m.quick.getText(),
                m.quickButton.isEnabled(), rows(m)));
    }

    /** T-TALK-23의 빠른 추가 몫: 오늘 넣으면 이름과 남은 수, 다른 날이면 날짜(D-90). */
    @Test
    void T_TALK_23_quickAdded() {
        MainScreen m = screen("2026-11-16T10:00", task("과제", d(16)).task());
        String said = put(m, "통계 레포트");
        m.showDay(d(20));
        assertEquals("'통계 레포트' 넣었구나! 오늘 남은 일 2개야.|'은행 서류' 11/20에 넣었어.", said + "|" + put(m, "은행 서류"));
    }

    /** T-TALK-30의 빠른 추가 몫: "청소"를 지운 뒤 "영어 단어"를 넣고 지우면 오늘 수를 다시 센다(D-106). */
    @Test
    void T_TALK_30_quickRecount() {
        MainScreen m = screen("2026-11-14T15:23", task("빨래", d(14)).task(), task("청소", d(14)).seq(2).task());
        tasks.delete(data.getBook().getTasks().get(1), DeleteScope.ONLY_THIS);
        String said = app.getBubble().getLine() + "|" + put(m, "영어 단어");
        tasks.delete(data.getBook().getTasks().get(1), DeleteScope.ONLY_THIS);
        assertEquals("오늘 할 일 1개 남았어.|'영어 단어' 넣었구나! 오늘 남은 일 2개야.|오늘 할 일 1개 남았어.",
                said + "|" + app.getBubble().getLine());
    }

    /** 앱 하루는 04:00에 바뀌어 11-15 03:59의 오늘은 11-14다. 고른 11-14에 넣으면 오늘 넣은 말이다(06 1번, D-90). */
    @Test
    void eQuick10AppDayEnd() {
        MainScreen m = screen("2026-11-15T03:59", task("토익 공부", d(14)).task());
        assertEquals("'새 일' 넣었구나! 오늘 남은 일 2개야. " + d(14), put(m, "새 일") + " " + data.getBook().getTasks().get(1).getDate());
    }

    /** 지난 날을 고른 채여도 그날에 넣는다(06 2번 "날짜는 제한이 없다"). */
    @Test
    void eQuick6PastDay() {
        MainScreen m = screen();
        m.showDay(d(10));
        assertEquals("'새 일' 11/10에 넣었어. " + d(10), put(m, "새 일") + " " + data.getBook().getTasks().get(2).getDate());
    }

    /** UC-04 3a, 06 22번: 저장에 실패하면 일정과 순번과 말풍선이 그대로이고 칸에 제목이 남는다(O1 잠정 "일정 추가"). */
    @Test
    void eQuick7SaveFails() {
        MainScreen m = screen();
        store.failing = true;
        String before = app.getBubble().getLine();
        assertEquals(before, put(m, "새 일"));
        assertEquals(List.of(List.of("보고서", "토익 공부"), 3L, "새 일", true, List.of("일정 추가 저장에 실패해서 바꾸기 전으로 돌렸어요.")),
                List.of(titles(), data.getNextSeq(), m.quick.getText(), m.quickButton.isEnabled(), errors));
    }

    /** 칸이 받는 100자(한글, 이모지는 코드 포인트, E-SCREEN-11)는 다 들고 말풍선은 앞 14자와 "…"다(06 16번). */
    @Test
    void eQuick8HundredChars() {
        MainScreen m = screen();
        String said = put(m, "가".repeat(100));
        put(m, "😀".repeat(100));
        assertEquals("'" + "가".repeat(14) + "…' 넣었구나! 오늘 남은 일 3개야.", said);
        assertEquals(List.of("가".repeat(100), "😀".repeat(100)), titles().subList(2, 4));
    }

    /** 시작 시각이 없어 10:00 "보고서"가 있어도 겹침을 묻지 않는다(04 UC-04). */
    @Test
    void eQuick9NoOverlapAsk() {
        MainScreen m = screen();
        put(m, "새 일");
        assertEquals(List.of(3, 0), List.of(titles().size(), asked));
    }

    /** 같은 제목을 두 번 넣으면 둘이 생기고 순번이 하나씩 는다(06 3번). */
    @Test
    void eQuick11SameTitleTwice() {
        MainScreen m = screen();
        put(m, "새 일");
        put(m, "새 일");
        List<Task> all = data.getBook().getTasks();
        assertEquals(List.of("새 일", "새 일", 3L, 4L, 5L, false), List.of(all.get(2).getTitle(), all.get(3).getTitle(),
                all.get(2).getSeq(), all.get(3).getSeq(), data.getNextSeq(), all.get(2).getId().equals(all.get(3).getId())));
    }

    /** 예시가 든 데이터에서 넣은 일은 예시가 아니라 남은 예시 수와 예시 띠가 그대로다(06 31번, D-74). */
    @Test
    void eQuick12NotSample() {
        MainScreen m = screen();
        Examples.fill(data);
        m.samples = () -> !Examples.samples(data).isEmpty();
        int samples = Examples.samples(data).size();
        put(m, "새 일");
        Task made = data.getBook().getTasks().get(data.getBook().getTasks().size() - 1);
        assertEquals(List.of("새 일", false, samples, true), List.of(made.getTitle(), data.getSampleIds().contains(made.getId()),
                Examples.samples(data).size(), m.sampleBar.isVisible()));
    }

    /** O2 잠정(프로토타입과 일부러 다름): 시각 없는 할 일 22줄을 맨 위에서 본 채 넣으면 새 줄이 보이게 목록을 굴린다(05 메인). */
    @Test
    void eQuick13RevealsNewRow() {
        Task[] many = new Task[22];
        for (int i = 0; i < many.length; i++) {
            many[i] = task("할 일 " + (i + 1), d(14)).seq(i + 1).task();
        }
        MainScreen m = screen("2026-11-14T15:23", many);
        Snap.layOut(m, 804, 554);
        JViewport port = (JViewport) m.rows.getParent();
        int top = port.getViewPosition().y;
        put(m, "새 일");
        Component row = m.rows.getComponent(m.rows.getComponentCount() - 1);
        assertEquals(List.of(0, true, true, true), List.of(top, port.getViewPosition().y > 0,
                port.getViewRect().contains(row.getBounds()), rows(m).endsWith(" / 새 일")));
    }

    @Test
    void eQuick14ReadsDateAndTime() {
        MainScreen m = screen();
        put(m, "내일 오후 3시 팀 회의");
        put(m, "팀 회의");
        List<Task> all = data.getBook().getTasks();
        assertEquals(List.of("팀 회의", d(15), "15:00", 30, "팀 회의", d(14), false, 2),
                List.of(all.get(2).getTitle(), all.get(2).getDate(), Task.hhmm(all.get(2).startMinute()),
                        all.get(2).getDurationMinutes(), all.get(3).getTitle(), all.get(3).getDate(), all.get(3).timed(),
                        store.saves));
    }

    @Test
    void eQuick16CheckedValuesStay() {
        MainScreen m = screen();
        put(m, "어제까지 보고서");
        assertEquals(List.of(0, 0, "어제까지 보고서", "마감일이 오늘보다 전이에요", Theme.SUNDAY),
                List.of(sent.size(), store.saves, m.quick.getText(), m.quickNote.getText(), m.quickNote.getForeground()));
        m.quick.setText("어제까지 보고서 준비");
        assertEquals(List.of("11월 13일(금)부터 11월 13일(금)까지 기간 할 일로 넣어요. 지금보다 전이에요", Theme.INK_SUB),
                List.of(m.quickNote.getText(), m.quickNote.getForeground()));
    }

    @Test
    void eQuick17TimeOnlyGoesToPickedDay() {
        MainScreen m = screen();
        m.showDay(d(20));
        m.quick.setText("3시 과제");
        String first = m.quickNote.getText();
        m.showDay(d(21));
        String second = m.quickNote.getText();
        m.quick.postActionEvent();
        Task made = data.getBook().getTasks().get(2);
        assertEquals(List.of("11월 20일(금) 15:00으로 넣어요", "11월 21일(토) 15:00으로 넣어요", "과제", d(21), "15:00"),
                List.of(first, second, made.getTitle(), made.getDate(), Task.hhmm(made.startMinute())));
    }

    @Test
    void eQuick18TimeBringsOverlapQuestion() {
        MainScreen m = screen();
        put(m, "10시 회의");
        Task made = data.getBook().getTasks().get(2);
        assertEquals(List.of(1, "회의", d(14), "10:00"), List.of(asked, made.getTitle(), made.getDate(), Task.hhmm(made.startMinute())));
    }

    @Test
    void eQuick15PreviewAndHint() {
        MainScreen m = screen();
        String hint = m.quickNote.getText();
        m.quick.setText("내일 오후 3시 팀 회의");
        String read = m.quickNote.getText();
        m.quick.setText("팀 회의");
        String plain = m.quickNote.getText();
        m.quick.setText("");
        assertEquals(List.of("11월 15일(일) 15:00으로 넣어요", hint, hint, true, Theme.INK_SUB),
                List.of(read, plain, m.quickNote.getText(), hint.endsWith(". 예: 내일 오후 3시 팀 회의"), m.quickNote.getForeground()));
    }
}
