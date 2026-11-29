package planningpet.settings.view;

import java.awt.Desktop;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import planningpet.app.model.AppData;
import planningpet.common.view.Ui;
import planningpet.settings.controller.SettingsController;
import planningpet.settings.model.Autostart;

/** 설정(05 설정, UC-18). 값은 프로토타입 settings/view/SettingsScreen이다(docs/porting/settings.md S10b). */
public final class SettingsScreen extends JPanel {
    /** 05 설정 그림의 버전. build.gradle의 version과 같다(docs/porting/release.md E-REL-6). */
    static final String VERSION = "1.0.0";
    /** 05 설정 1번. 실행 JAR와 Linux에서 체크박스 아래에 보인다(Linux 글은 잠정, S10b). */
    static final String UNAVAILABLE = "설치 파일로 설치했을 때만 쓸 수 있어요";
    /** 등록이나 빼기에 실패한 창의 제목(잠정, S10b). 내용은 운영체제가 준 이유다. */
    static final String AUTOSTART_FAILED = "컴퓨터 켤 때 실행을 바꾸지 못했어요";
    /** 폴더를 열지 못한 창의 제목과 안내(잠정, S10b). 안내 아래에 경로를 복사할 수 있는 칸을 둔다. */
    static final String FOLDER_FAILED = "폴더를 열지 못했어요";
    static final String FOLDER_HELP = "아래 경로를 복사해 파일 탐색기에서 열어 주세요.";
    private final AppData data;
    private final Autostart os;
    private int row;
    final JCheckBox autostart = new JCheckBox("컴퓨터 켤 때 같이 실행");
    final JLabel autostartHint = Ui.hint(UNAVAILABLE);
    final JButton open = new JButton("폴더 열기");
    /** D-86. 켜면 홈 달력 칸의 수에 고정 일정도 센다. */
    final JCheckBox calendarFixed = new JCheckBox("달력에 고정 일정 보이기");
    /** D-91. 한 주 시작. 기본은 월요일. */
    final JRadioButton monday = new JRadioButton("월요일", true);
    final JRadioButton sunday = new JRadioButton("일요일");
    /** D-102. 켜면 목록 줄을 한 번 누를 때 시각 고치기 창이 뜬다(docs/porting/list-click.md C3a). */
    final JCheckBox listClickTime = new JCheckBox("줄을 한 번 누르면 시각 고치기 창 열기");
    /** D-74. 예시 일정을 한 번에 지운다. 예시가 없으면 흐리다. */
    final JButton sampleButton = new JButton("예시 지우기");
    final JLabel sampleCount = Ui.hint("");
    /** 남은 예시 일정의 수(D-74). Main.open이 Examples.samples로 넣는다(C5b). */
    public IntSupplier samples = () -> 0;
    /** "예시 지우기"를 누르면 부른다(D-74). Main.open이 확인 창과 TaskController.clearSamples로 넣는다(C5c). */
    public Runnable clearSamples = () -> { };
    /** 앱 창이 이 화면을 고른 채인지. 아니면 refresh가 운영체제 등록을 읽지 않는다(docs/porting/settings.md S10c). Main이 넣는다. */
    public BooleanSupplier shown = () -> true;
    /** 데이터 폴더를 파일 탐색기로 연다(05 설정 2번). 검사가 바꿔 끼운다. */
    Opener opener = folder -> Desktop.getDesktop().open(folder.toFile());
    /** 제목과 내용으로 오류 창을 띄우고 확인을 기다린다. 검사가 바꿔 끼운다. */
    BiConsumer<String, Object> alert = (title, message) -> new JOptionPane(message, JOptionPane.ERROR_MESSAGE,
            JOptionPane.DEFAULT_OPTION, null, new Object[] {"확인"}, "확인").createDialog(this, title).setVisible(true);

    /** 폴더 열기. 열지 못하면 IOException이나 RuntimeException이다(Desktop.open). */
    interface Opener {
        void open(Path folder) throws IOException;
    }

    /** folder는 데이터 폴더(06 21번)다. 데이터 변경 알림에 refresh를 거는 일은 화면을 넣는 쪽(Main)이 한다. */
    public SettingsScreen(AppData data, SettingsController settings, Autostart os, Path folder) {
        super(new GridBagLayout());
        this.data = data;
        this.os = os;
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        autostart.setEnabled(os.available());
        autostartHint.setVisible(!os.available());
        autostart.addActionListener(e -> setAutostart(settings));
        Path full = folder.toAbsolutePath();
        open.addActionListener(e -> openFolder(full));
        line(new JLabel("<html><b>시작</b></html>"), autostart);
        line(new JLabel(), autostartHint);
        line(new JLabel("<html><b>데이터 위치</b></html>"), Ui.flow(new JLabel(full.toString()), open));
        line(new JLabel("<html><b>달력</b></html>"), calendarFixed);
        line(new JLabel(), Ui.hint("켜면 수업 같은 고정 일정도 홈 달력 칸의 수에 들어가요"));
        calendarFixed.addActionListener(e -> settings.setCalendarFixed(calendarFixed.isSelected()));
        ButtonGroup week = new ButtonGroup();
        week.add(monday);
        week.add(sunday);
        line(new JLabel("<html><b>한 주 시작</b></html>"), Ui.flow(monday, sunday));
        line(new JLabel(), Ui.hint("달력, 일정관리, 통계의 한 주가 이 요일부터 시작해요"));
        monday.addActionListener(e -> settings.setWeekStart(DayOfWeek.MONDAY));
        sunday.addActionListener(e -> settings.setWeekStart(DayOfWeek.SUNDAY));
        line(new JLabel("<html><b>목록 누르기</b></html>"), listClickTime);
        line(new JLabel(), Ui.hint("켜면 홈과 일정관리 목록에서 줄을 한 번 누를 때 시각 고치기 창이 떠요. 모든 칸은 연필 단추로 고쳐요."
                + " 끄면 두 번 누를 때 수정 창이 떠요."));
        listClickTime.addActionListener(e -> settings.setListClickTime(listClickTime.isSelected()));
        sampleButton.addActionListener(e -> clearSamples.run());
        line(new JLabel("<html><b>예시 일정</b></html>"), Ui.flow(sampleButton, sampleCount));
        line(new JLabel("<html><b>버전</b></html>"), new JLabel(VERSION));
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridy = row;
        filler.weighty = 1;
        add(new JLabel(), filler);
        refresh();
    }

    /** 설정 값, 남은 예시 일정, 이 화면을 고른 채면 운영체제 등록(06 25번, 부를 때마다 다시 읽는다)을 보인다. */
    public void refresh() {
        if (shown.getAsBoolean()) {
            autostart.setSelected(os.registered());
        }
        calendarFixed.setSelected(data.isCalendarFixed());
        listClickTime.setSelected(data.isListClickTime());
        monday.setSelected(data.getWeekStart() == DayOfWeek.MONDAY);
        sunday.setSelected(data.getWeekStart() == DayOfWeek.SUNDAY);
        int count = samples.getAsInt();
        sampleButton.setEnabled(count > 0);
        sampleCount.setText(count > 0 ? "예시 일정 " + count + "개가 남아 있어요" : "예시 일정이 없어요");
    }

    /** 05 설정 1번. 실패하면 이유를 창으로 알리고, 성공해도 실패해도 체크는 운영체제에서 다시 읽은 등록 상태다. */
    private void setAutostart(SettingsController settings) {
        try {
            settings.setAutostart(autostart.isSelected());
        } catch (IOException e) {
            alert.accept(AUTOSTART_FAILED, e.getMessage());
        }
        autostart.setSelected(os.registered());
    }

    /** 05 설정 2번. 열지 못하면 경로를 복사할 수 있는 창을 띄운다. */
    private void openFolder(Path folder) {
        try {
            opener.open(folder);
        } catch (IOException | RuntimeException e) {
            JTextField path = new JTextField(folder.toString());
            path.setEditable(false);
            alert.accept(FOLDER_FAILED, new Object[] {FOLDER_HELP, path});
        }
    }

    private void line(JComponent label, JComponent value) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row++;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(6, 0, 6, 16);
        add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        add(value, c);
    }
}
