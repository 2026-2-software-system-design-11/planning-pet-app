package planningpet.settings.view;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import planningpet.app.model.AppData;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Card;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.settings.controller.SettingsController;
import planningpet.settings.model.Autostart;
import planningpet.settings.model.SettingsEvents;

/** 설정(05 설정, UC-18). 2030 바쁜 사용자를 위해 3개의 정돈된 설정 카드로 묶어 한눈에 파악하게 한다. */
public final class SettingsScreen extends JPanel {
    /** 05 설정 그림의 버전. build.gradle의 version과 같다(docs/porting/release.md E-REL-6). */
    public static final String VERSION = "1.0.3";
    /** 05 설정 1번. 실행 JAR와 Linux에서 체크박스 아래에 보인다. */
    static final String UNAVAILABLE = "설치 파일로 설치했을 때만 쓸 수 있어요";
    static final String AUTOSTART_FAILED = "컴퓨터 켤 때 실행을 바꾸지 못했어요";
    static final String FOLDER_FAILED = "폴더를 열지 못했어요";
    static final String FOLDER_HELP = "아래 경로를 복사해 파일 탐색기에서 열어 주세요.";
    /** 05 설정 7번 칸 아래 안내(잠정). */
    static final String MOTION_HINT = "켜면 메뉴와 단추의 움직임, 펫의 숨쉬기, 자동 배치 전 펫의 고민이 멈추고 바뀐 모습이 바로 보여요";
    /** 예시 일정과 버전 카드의 부제. 둘러보는 중에는 TOUR_INFO다(S522). */
    static final String INFO = "예시 일정 정리와 현재 설치된 버전을 확인해요";
    static final String TOUR_INFO = "현재 설치된 버전을 확인해요";
    private final AppData data;
    private final Autostart os;
    final JCheckBox autostart = new JCheckBox("컴퓨터 켤 때 같이 실행");
    final JLabel autostartHint = Ui.hint(UNAVAILABLE);
    final JButton open = new JButton("폴더 열기");
    final JCheckBox calendarFixed = new JCheckBox("달력에 고정 일정 보이기");
    final JRadioButton monday = new JRadioButton("월요일", true);
    final JRadioButton sunday = new JRadioButton("일요일");
    final JCheckBox listClickTime = new JCheckBox("줄을 한 번 누르면 시각 고치기 창 열기");
    final JButton sampleButton = new JButton("예시 지우기");
    final JLabel sampleCount = Ui.hint("");
    /** "예시 일정" 줄의 이름표와 칸, 그 카드의 부제. */
    final JLabel sampleLabel;
    final JPanel sampleRow = Ui.flow(sampleButton, sampleCount);
    final JLabel infoSubtitle;
    final JCheckBox reduceMotion = new JCheckBox("움직임 줄이기");
    public IntSupplier samples = () -> 0;
    /** 둘러보는 중이면 "예시 일정" 줄이 없고 카드의 부제가 다르다(D-153). */
    public BooleanSupplier touring = () -> false;
    public Runnable clearSamples = () -> { };
    public BooleanSupplier shown = () -> true;
    Opener opener = folder -> Desktop.getDesktop().open(folder.toFile());
    /** 확인만 있는 오류 창을 띄우는 일. Main이 저장 실패 창과 같은 길을 넣는다(S579). */
    public Consumer<Runnable> alerting = Runnable::run;
    BiConsumer<String, Object> alert = (title, message) -> alerting.accept(() -> AppIcon.dialog(new JOptionPane(message,
            JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[] {"확인"}, "확인"), this, title).setVisible(true));

    interface Opener {
        void open(Path folder) throws IOException;
    }

    public SettingsScreen(AppData data, SettingsController settings, Autostart os, Path folder) {
        super(new BorderLayout());
        this.data = data;
        this.os = os;
        setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

        autostart.setEnabled(os.available());
        autostartHint.setVisible(!os.available());
        autostart.addActionListener(e -> setAutostart(settings));
        Path full = folder.toAbsolutePath();
        open.addActionListener(e -> {
            data.usage().record(SettingsEvents::dataFolderOpened);
            openFolder(full);
        });
        calendarFixed.addActionListener(e -> settings.setCalendarFixed(calendarFixed.isSelected()));
        ButtonGroup week = new ButtonGroup();
        week.add(monday);
        week.add(sunday);
        monday.addActionListener(e -> settings.setWeekStart(DayOfWeek.MONDAY));
        sunday.addActionListener(e -> settings.setWeekStart(DayOfWeek.SUNDAY));
        listClickTime.addActionListener(e -> settings.setListClickTime(listClickTime.isSelected()));
        sampleButton.addActionListener(e -> clearSamples.run());
        reduceMotion.addActionListener(e -> settings.setReduceMotion(reduceMotion.isSelected()));

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // 1. 실행 및 데이터 카드
        Section sys = new Section("실행 및 데이터", "자동 시작과 로컬 데이터 저장 위치를 관리해요");
        sys.row("시작", autostart, autostartHint);
        JLabel pathLabel = new JLabel(full.toString());
        pathLabel.setFont(Theme.font(13));
        pathLabel.setForeground(Theme.INK_SUB);
        sys.row("데이터 위치", Ui.flow(pathLabel, open), null);
        stack.add(sys.card);
        stack.add(Box.createVerticalStrut(Theme.GAP));

        // 2. 일정 및 달력 환경 카드
        Section planner = new Section("일정 및 달력 환경", "바쁜 일정 흐름에 맞게 주간 기준과 클릭 동작을 맞춰요");
        planner.row("달력 표시", calendarFixed, Ui.hint("켜면 수업, 회의 같은 고정 일정도 홈 달력 칸의 수에 들어가요"));
        JPanel weekFlow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        weekFlow.add(monday);
        weekFlow.add(Box.createHorizontalStrut(12));
        weekFlow.add(sunday);
        planner.row("한 주 시작", weekFlow, Ui.hint("달력, 일정관리, 통계의 한 주가 이 요일부터 시작해요"));
        planner.row("목록 누르기", listClickTime, Ui.hint("켜면 홈과 일정관리 목록에서 줄을 한 번 누를 때 시각 고치기 창이 떠요. 끄면 두 번 누를 때 수정 창이 떠요."));
        stack.add(planner.card);
        stack.add(Box.createVerticalStrut(Theme.GAP));

        // 3. 예시 일정 및 앱 정보 카드
        Section info = new Section("데이터 정리 및 앱 정보", INFO);
        infoSubtitle = info.subtitle;
        sampleLabel = info.row("예시 일정", sampleRow, null);
        info.row("움직임", reduceMotion, Ui.hint(MOTION_HINT)); // 05 설정 7번(D-122)
        JLabel ver = new JLabel("v" + VERSION);
        ver.setFont(Theme.bold(14));
        ver.setForeground(Theme.ICON);
        info.row("버전", ver, null);
        stack.add(info.card);
        stack.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(stack, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

    /** 설정 카드 섹션 도우미. */
    private static final class Section {
        final Card card = new Card(new BorderLayout(0, 10));
        private final JPanel body = new JPanel(new GridBagLayout());
        final JLabel subtitle;
        private int row;

        Section(String title, String subtitle) {
            card.setAlignmentX(LEFT_ALIGNMENT);
            JPanel head = new JPanel(new BorderLayout(0, 2));
            head.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_EDGE),
                    BorderFactory.createEmptyBorder(0, 0, 8, 0)));
            JLabel t = new JLabel(title);
            t.setFont(Theme.heavy(16));
            this.subtitle = new JLabel(subtitle);
            this.subtitle.setFont(Theme.font(12));
            this.subtitle.setForeground(Theme.INK_SUB);
            head.add(t, BorderLayout.NORTH);
            head.add(this.subtitle, BorderLayout.SOUTH);
            card.add(head, BorderLayout.NORTH);
            card.add(body, BorderLayout.CENTER);
        }

        JLabel row(String label, JComponent control, JComponent hint) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = row++;
            c.gridx = 0;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(6, 0, hint == null ? 6 : 2, 20);
            JLabel l = new JLabel(label);
            l.setFont(Theme.bold(13));
            l.setForeground(Theme.INK);
            l.setPreferredSize(new java.awt.Dimension(96, 22));
            body.add(l, c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            body.add(control, c);
            if (hint != null) {
                GridBagConstraints hc = new GridBagConstraints();
                hc.gridy = row++;
                hc.gridx = 1;
                hc.weightx = 1;
                hc.anchor = GridBagConstraints.WEST;
                hc.insets = new Insets(0, 2, 6, 0);
                body.add(hint, hc);
            }
            return l;
        }
    }

    public void refresh() {
        if (shown.getAsBoolean()) {
            autostart.setSelected(os.registered());
        }
        calendarFixed.setSelected(data.isCalendarFixed());
        listClickTime.setSelected(data.isListClickTime());
        reduceMotion.setSelected(data.isReduceMotion());
        monday.setSelected(data.getWeekStart() == DayOfWeek.MONDAY);
        sunday.setSelected(data.getWeekStart() == DayOfWeek.SUNDAY);
        int count = samples.getAsInt();
        sampleButton.setEnabled(count > 0);
        boolean tour = touring.getAsBoolean();
        sampleLabel.setVisible(!tour);
        sampleRow.setVisible(!tour);
        infoSubtitle.setText(tour ? TOUR_INFO : INFO);
        sampleCount.setText(count > 0 ? "예시 일정 " + count + "개가 남아 있어요" : "예시 일정이 없어요");
    }

    private void setAutostart(SettingsController settings) {
        try {
            settings.setAutostart(autostart.isSelected());
        } catch (IOException e) {
            alert.accept(AUTOSTART_FAILED, e.getMessage());
        }
        autostart.setSelected(os.registered());
    }

    private void openFolder(Path folder) {
        try {
            opener.open(folder);
        } catch (IOException | RuntimeException e) {
            JTextField path = new JTextField(folder.toString());
            path.setEditable(false);
            alert.accept(FOLDER_FAILED, new Object[] {FOLDER_HELP, path});
        }
    }
}
