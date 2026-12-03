package planningpet.settings.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.GridBagLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.app.view.AppWindow;
import planningpet.common.view.Card;
import planningpet.common.view.Motion;
import planningpet.common.view.Theme;
import planningpet.common.view.ThemeOn;
import planningpet.settings.controller.SettingsController;
import planningpet.settings.model.Autostart;
import planningpet.usage.MemoryUsageLog;

/** 설정 화면. 번호는 docs/porting/settings.md S10b 2절. 창과 파일 탐색기는 띄우지 않고 받은 것을 적는다. */
@ExtendWith(ThemeOn.class)
class SettingsScreenTest {
    /** "목록 누르기" 아래 흐린 글(05 설정 5번). */
    private static final String LIST_HINT = "켜면 홈과 일정관리 목록에서 줄을 한 번 누를 때 시각 고치기 창이 떠요."
            + " 끄면 두 번 누를 때 수정 창이 떠요.";
    /** "움직임 줄이기" 아래 흐린 글(05 설정 7번, 잠정). */
    private static final String MOTION_HINT = "켜면 메뉴와 단추의 움직임, 펫의 숨쉬기, 자동 배치 전 펫의 고민이 멈추고 바뀐 모습이 바로 보여요";
    private final AppData data = Apps.data("2026-11-18T10:00");
    private final MemoryStore store = new MemoryStore();
    private final List<String> errors = new ArrayList<>();
    private final Os os = new Os();
    /** 띄우려던 창의 제목과 내용. 내용이 여럿이면 글과 칸의 글을 " / "로 잇는다. */
    private final List<String> alerts = new ArrayList<>();
    @TempDir
    Path folder;

    /** 등록을 기억하는 운영체제 대역. installed가 아니면 쓸 수 없고, refuse면 거절한다. */
    private static final class Os implements Autostart {
        boolean installed = true;
        boolean on;
        IOException refuse;
        /** registered()를 부른 수. */
        int reads;

        public boolean available() { return installed; }
        public boolean registered() {
            reads++;
            return on;
        }
        public void set(boolean on) throws IOException {
            if (refuse != null) {
                throw refuse;
            }
            this.on = on;
        }
    }

    /** Main처럼 변경 알림에 refresh를 건 화면. */
    private SettingsScreen screen() {
        SettingsScreen s = new SettingsScreen(data, new SettingsController(data, new AppController(data, store, errors::add), os), os, folder);
        s.alert = (title, message) -> alerts.add(title + " " + (message instanceof Object[] parts ? text(parts) : message));
        data.onChange(s::refresh);
        return s;
    }

    private static String text(Object[] parts) {
        List<String> out = new ArrayList<>();
        for (Object p : parts) {
            out.add(p instanceof JTextField f ? f.getText() + (f.isEditable() ? " 고칠 수 있음" : " 읽기만") : p.toString());
        }
        return String.join(" / ", out);
    }

    @Test
    void tWin4CheckRegistersAndStays() {
        SettingsScreen s = screen();
        assertTrue(s.autostart.isEnabled());
        s.autostart.doClick();
        assertTrue(os.on);
        s.refresh();
        assertTrue(s.autostart.isSelected());
        assertEquals(List.of(0, 0), List.of(store.saves, alerts.size()));
    }

    @Test
    void tWin5ReadsOsAgain() {
        os.on = true;
        SettingsScreen s = screen();
        assertTrue(s.autostart.isSelected());
        os.on = false;
        s.refresh();
        assertFalse(s.autostart.isSelected());
    }

    @Test
    void tWin6UnavailableIsDisabledWithText() {
        os.installed = false;
        SettingsScreen s = screen();
        assertFalse(s.autostart.isEnabled());
        assertTrue(s.autostartHint.isVisible());
        assertEquals("설치 파일로 설치했을 때만 쓸 수 있어요", s.autostartHint.getText());
    }

    @Test
    void eSet6InstalledHasNoText() {
        assertFalse(screen().autostartHint.isVisible());
    }

    @Test
    void eSet7RefusedGoesBackAndTells() {
        os.refuse = new IOException("액세스가 거부되었습니다.");
        SettingsScreen s = screen();
        s.autostart.doClick();
        assertFalse(s.autostart.isSelected());
        os.on = true;
        s.refresh();
        s.autostart.doClick();
        assertTrue(s.autostart.isSelected());
        assertEquals(List.of("컴퓨터 켤 때 실행을 바꾸지 못했어요 액세스가 거부되었습니다.", "컴퓨터 켤 때 실행을 바꾸지 못했어요 액세스가 거부되었습니다."),
                alerts);
    }

    @Test
    void eSet8OpensFullDataFolder() {
        SettingsScreen s = screen();
        List<Path> opened = new ArrayList<>();
        s.opener = opened::add;
        s.open.doClick();
        assertEquals(List.of(folder.toAbsolutePath()), opened);
        assertEquals(folder.toAbsolutePath().toString(), ((JLabel) s.open.getParent().getComponent(0)).getText());
    }

    /** 오류 창은 alerting으로 띄운다(D-153, S579). */
    @Test
    void eSet7AlertGoesThroughAlerting() {
        os.refuse = new IOException("액세스가 거부되었습니다.");
        SettingsScreen s = new SettingsScreen(data, new SettingsController(data, new AppController(data, store, errors::add), os), os, folder);
        s.alerting = dialog -> alerts.add("띄움");
        s.autostart.doClick();
        assertEquals(List.of("띄움"), alerts);
    }

    /** 사용 기록(docs/data/events-f.md). 열지 못해도 누름마다 하나다. */
    @Test
    void openFolderIsRecorded() {
        MemoryUsageLog log = MemoryUsageLog.on(data, new Apps.Moving("2026-11-18T10:00"));
        SettingsScreen s = screen();
        s.opener = f -> { };
        s.open.doClick();
        s.opener = f -> {
            throw new IOException("열 수 없다");
        };
        s.open.doClick();
        assertEquals(List.of("data_folder_opened", "data_folder_opened"), log.names());
        assertEquals(List.of(Map.of(), Map.of()), log.all("data_folder_opened"));
    }

    @Test
    void eSet9OpenFailsShowsCopyablePath() {
        SettingsScreen s = screen();
        s.opener = f -> {
            throw new IOException("열 수 없다");
        };
        s.open.doClick();
        s.opener = f -> {
            throw new IllegalArgumentException("폴더가 없다");
        };
        s.open.doClick();
        String shown = "폴더를 열지 못했어요 아래 경로를 복사해 파일 탐색기에서 열어 주세요. / " + folder.toAbsolutePath() + " 읽기만";
        assertEquals(List.of(shown, shown), alerts);
    }

    @Test
    void eSet10CalendarFixed() {
        SettingsScreen s = screen();
        s.calendarFixed.doClick();
        assertEquals(List.of(true, 1), List.of(data.isCalendarFixed(), store.saves));
        store.failing = true;
        s.calendarFixed.doClick();
        assertTrue(s.calendarFixed.isSelected());
        assertEquals(List.of("달력에 고정 일정 보이기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void eSet11WeekStart() {
        SettingsScreen s = screen();
        s.sunday.doClick();
        assertEquals(List.of(DayOfWeek.SUNDAY, 1), List.of(data.getWeekStart(), store.saves));
        data.setWeekStart(DayOfWeek.MONDAY);
        data.changed();
        assertTrue(s.monday.isSelected());
        store.failing = true;
        s.sunday.doClick();
        assertEquals(List.of(DayOfWeek.MONDAY, true, false), List.of(data.getWeekStart(), s.monday.isSelected(), s.sunday.isSelected()));
        assertEquals(List.of("한 주 시작 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void eSet12Samples() {
        SettingsScreen s = screen();
        assertEquals(List.of(false, "예시 일정이 없어요"), List.of(s.sampleButton.isEnabled(), s.sampleCount.getText()));
        int[] pressed = {0};
        s.samples = () -> 3;
        s.clearSamples = () -> pressed[0]++;
        s.refresh();
        s.sampleButton.doClick();
        assertEquals(List.of(true, "예시 일정 3개가 남아 있어요", 1), List.of(s.sampleButton.isEnabled(), s.sampleCount.getText(), pressed[0]));
    }

    @Test
    void eSet13RowsAndVersion() {
        SettingsScreen s = screen();
        JScrollPane scroll = (JScrollPane) ((BorderLayout) s.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        Container stack = (Container) scroll.getViewport().getView();
        List<String> sections = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Component c : stack.getComponents()) {
            if (c instanceof Card card) {
                BorderLayout bl = (BorderLayout) card.getLayout();
                Container head = (Container) bl.getLayoutComponent(BorderLayout.NORTH);
                sections.add(((JLabel) ((BorderLayout) head.getLayout()).getLayoutComponent(BorderLayout.NORTH)).getText());
                Container body = (Container) bl.getLayoutComponent(BorderLayout.CENTER);
                for (Component k : body.getComponents()) {
                    if (k instanceof JLabel l && l.isVisible() && !l.getText().isEmpty()) {
                        labels.add(l.getText().replaceAll("<[^>]+>", ""));
                    }
                }
            }
        }
        assertEquals(List.of("실행 및 데이터", "일정 및 달력 환경", "데이터 정리 및 앱 정보"), sections);
        assertEquals(List.of("시작", "데이터 위치", "달력 표시", "켜면 수업, 회의 같은 고정 일정도 홈 달력 칸의 수에 들어가요",
                "한 주 시작", "달력, 일정관리, 통계의 한 주가 이 요일부터 시작해요", "목록 누르기", LIST_HINT, "예시 일정", "움직임", MOTION_HINT, "버전", "v" + SettingsScreen.VERSION),
                labels);
    }

    /** docs/porting/release.md E-REL-6. Gradle이 테스트 JVM에 넘긴 build.gradle의 version이다. */
    @Test
    void eRel6VersionIsGradleVersion() {
        assertEquals(System.getProperty("planningpet.version"), SettingsScreen.VERSION);
    }

    /** 아래 셋의 번호는 docs/porting/list-click.md C3a 2절. */
    @Test
    void tEdit44ListClick() {
        SettingsScreen s = screen();
        assertEquals("줄을 한 번 누르면 시각 고치기 창 열기", s.listClickTime.getText());
        assertEquals(List.of(false, false), List.of(s.listClickTime.isSelected(), data.isListClickTime()));
        s.listClickTime.doClick();
        assertEquals(List.of(true, true, 1), List.of(s.listClickTime.isSelected(), data.isListClickTime(), store.saves));
        data.setListClickTime(false);
        data.changed();
        assertFalse(s.listClickTime.isSelected());
    }

    @Test
    void eSet16ListClickSaveFails() {
        SettingsScreen s = screen();
        store.failing = true;
        s.listClickTime.doClick();
        assertEquals(List.of(false, false), List.of(s.listClickTime.isSelected(), data.isListClickTime()));
        assertEquals(List.of("목록 누르기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void eSet17ListClickHint() {
        SettingsScreen s = screen();
        Container body = s.listClickTime.getParent();
        GridBagLayout grid = (GridBagLayout) body.getLayout();
        int at = grid.getConstraints(s.listClickTime).gridy;
        JLabel hint = null;
        for (Component c : body.getComponents()) {
            if (grid.getConstraints(c).gridy == at + 1 && grid.getConstraints(c).gridx == 1) {
                hint = (JLabel) c;
            }
        }
        assertEquals(List.of(LIST_HINT, Theme.INK_DIM), List.of(hint.getText(), hint.getForeground()));
        s.listClickTime.doClick();
        assertTrue(hint.isVisible());
    }

    /** 번호는 docs/porting/settings.md S10c 2절. */
    @Test
    void eSet15ReadsOsOnlyWhenShown() {
        AppWindow window = new AppWindow(data, new AppController(data, store, errors::add));
        window.addScreen("홈", "", new JLabel());
        SettingsScreen s = screen();
        s.shown = () -> window.current().equals("설정");
        window.addScreen("설정", "", s);
        window.watch(s::refresh);
        os.reads = 0;
        os.on = true;
        data.changed();
        assertEquals(List.of(0, false), List.of(os.reads, s.autostart.isSelected()));
        window.show("설정");
        assertEquals(List.of(1, true), List.of(os.reads, s.autostart.isSelected()));
        s.autostart.doClick();
        assertEquals(List.of(2, false), List.of(os.reads, s.autostart.isSelected()));
        window.show("홈");
        int before = os.reads;
        data.changed();
        assertEquals(before, os.reads);
    }

    /** 아래 넷의 번호는 docs/porting/settings.md "움직임 줄이기(#719)". SET-5(안내 글)는 eSet13이 본다. */
    @Test
    void set1StartsOff() {
        SettingsScreen s = screen();
        Motion m = new AppWindow(data, new AppController(data, store, errors::add)).motion();
        assertEquals(List.of("움직임 줄이기", false, false), List.of(s.reduceMotion.getText(), s.reduceMotion.isSelected(), m.reduced()));
    }

    @Test
    void set2OnSavesAndApplies() {
        SettingsScreen s = screen();
        Motion m = new AppWindow(data, new AppController(data, store, errors::add)).motion();
        s.reduceMotion.doClick();
        assertEquals(List.of(true, 1, true, true, 0.0),
                List.of(data.isReduceMotion(), store.saves, s.reduceMotion.isSelected(), m.reduced(), m.petSeconds()));
    }

    @Test
    void set3SaveFailsKeepsMotion() {
        SettingsScreen s = screen();
        Motion m = new AppWindow(data, new AppController(data, store, errors::add)).motion();
        store.failing = true;
        s.reduceMotion.doClick();
        assertEquals(List.of(false, false, false), List.of(s.reduceMotion.isSelected(), data.isReduceMotion(), m.reduced()));
        assertEquals(List.of("움직임 줄이기 저장에 실패해서 바꾸기 전으로 돌렸어요."), errors);
    }

    @Test
    void set4StartsReducedFromSavedValue() {
        data.setReduceMotion(true);
        Motion m = new AppWindow(data, new AppController(data, store, errors::add)).motion();
        assertEquals(List.of(true, true), List.of(screen().reduceMotion.isSelected(), m.reduced()));
    }

    /** 둘러보는 중에는 "예시 일정" 줄이 없고 카드의 부제가 다르다(S497, S522). */
    @Test
    void E_TOUR_7_touringHidesSampleRow() {
        SettingsScreen s = screen();
        s.samples = () -> 3;
        s.touring = () -> true;
        s.refresh();
        assertEquals(List.of(false, false, "현재 설치된 버전을 확인해요"),
                List.of(s.sampleLabel.isVisible(), s.sampleRow.isVisible(), s.infoSubtitle.getText()));
        s.touring = () -> false;
        s.refresh();
        assertEquals(List.of(true, true, "예시 일정 정리와 현재 설치된 버전을 확인해요"),
                List.of(s.sampleLabel.isVisible(), s.sampleRow.isVisible(), s.infoSubtitle.getText()));
    }
}
