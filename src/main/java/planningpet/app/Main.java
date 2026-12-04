package planningpet.app;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import planningpet.app.controller.AppController;
import planningpet.app.controller.DayWatcher;
import planningpet.app.controller.TourController;
import planningpet.app.model.AppData;
import planningpet.app.model.DataStore;
import planningpet.app.model.Examples;
import planningpet.app.model.LoadResult;
import planningpet.app.model.LoadResult.Reason;
import planningpet.app.model.PerfEvents.Op;
import planningpet.app.model.RunEvents;
import planningpet.app.model.Tour;
import planningpet.app.model.TourState;
import planningpet.app.model.WindowEvents.Trigger;
import planningpet.app.model.WindowEvents;
import planningpet.app.store.ErrorLog;
import planningpet.app.store.SqliteDataStore;
import planningpet.app.view.AppWindow;
import planningpet.app.view.Busy;
import planningpet.app.view.LockDialog;
import planningpet.app.view.TourDialog;
import planningpet.app.view.ResourceLog;
import planningpet.app.view.Tray;
import planningpet.app.view.UnreadableDialog;
import planningpet.common.view.AppIcon;
import planningpet.common.view.Motion;
import planningpet.common.view.Press;
import planningpet.common.view.ShortNotes;
import planningpet.common.view.Theme;
import planningpet.home.controller.HomeController;
import planningpet.home.view.MainScreen;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.OnboardingEvents;
import planningpet.pet.view.AdoptDialog;
import planningpet.pet.view.CharacterDialog;
import planningpet.pet.view.PetIcon;
import planningpet.pet.view.PetMood;
import planningpet.pet.view.PetScreen;
import planningpet.pet.view.PickDialog;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.controller.TaskController;
import planningpet.schedule.model.DefaultDates;
import planningpet.schedule.model.DeleteScope;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.Screen;
import planningpet.schedule.model.AutoPlacer;
import planningpet.schedule.model.TaskEvents;
import planningpet.schedule.view.AutoPlaceDialog;
import planningpet.schedule.view.CoveredNotes;
import planningpet.schedule.view.ScheduleScreen;
import planningpet.schedule.view.TaskDialog;
import planningpet.schedule.view.TaskRows;
import planningpet.schedule.view.TimeEditor;
import planningpet.settings.controller.SettingsController;
import planningpet.settings.store.OsAutostart;
import planningpet.settings.view.SettingsScreen;
import planningpet.stats.view.StatsScreen;
import planningpet.usage.model.Usage;
import planningpet.usage.store.FileUsageLog;
import planningpet.usage.store.RunInfo;

/** 진입점. 실행 인자로 데이터 폴더를 정하고 클래스를 만들어 잇는다(07 실행 모드). */
public final class Main {
    /** 둘러보기 끝내기를 따라가는 사이. 1초 안에 같은 상태가 된다(06 31번, D-153). */
    static final int WATCH_MS = 500;
    static final String NO_DATA_DIR = "--data-dir 뒤에 폴더 경로를 넣어 주세요";

    private Main() {
    }

    public static void main(String[] args) {
        Path folder;
        try {
            folder = dataFolder(args); // 저장(M8)과 하나만 실행(S11)이 이 폴더를 쓴다.
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        Swing swing = new Swing();
        SingleInstance one = new SingleInstance(folder, () -> SwingUtilities.invokeLater(swing::signalled));
        if (!one.acquire()) {
            System.exit(0); // 06 24번: 실행 중인 앱에 신호를 보냈다.
            return;
        }
        boolean autostart = List.of(args).contains("--autostart"); // 07 실행 모드: 컴퓨터 켤 때 실행
        Theme.install(); // 부품을 만들기 전에 건다(프로토타입 Main).
        AppIcon.install(PetIcon::draw); // 창 아이콘의 큰 크기, Dock, macOS 알림 그림은 펫 얼굴 그림 파일, 없으면 PetIcon(D-121, D-126)
        Clock clock = Clock.systemDefaultZone();
        FileUsageLog log = FileUsageLog.open(folder, clock, runInfo(args, System.getProperty("os.name"), System.getProperty("jpackage.app-path")));
        Runtime.getRuntime().addShutdownHook(new Thread(log::close, "사용 기록 닫기")); // 끝내기와 운영체제의 끝내라는 신호가 지난다
        Usage usage = new Usage(clock, log);
        Thread.setDefaultUncaughtExceptionHandler(uncaught(usage));
        SwingUtilities.invokeLater(() -> start(one.failure(), new SqliteDataStore(folder, clock), folder, clock, swing, autostart, usage));
    }

    /** 창을 띄우고 앱을 끝내는 일. 검사가 창 없이 바꿔 끼운다(docs/porting/main.md). */
    interface Shell {
        /** 이미 켜져 있는지 확인하지 못함 창을 띄운다. 앱의 다른 창을 막지 않고, 닫히기를 기다리지 않는다. */
        void unchecked(IOException failure, Path file);

        /** 사용 기록에 적을 이 컴퓨터의 값. */
        RunEvents.Environment environment();

        /** 못 읽음 창을 띄우고 확인이나 닫기를 누를 때까지 기다린다. */
        void unreadable(Reason reason, Path file);

        /** 고르기 창을 띄운다. shown이 거짓이면 만들기만 하고 front가 띄운다(D-153). 닫기 버튼을 누르면 closed를 부른다. */
        void pick(PickDialog pick, boolean shown, Runnable closed);

        /** 메인 창을 만들고 그 위에 짧은 글(D-147)을 둔다. 띄우는 일은 front다. 닫기 버튼은 closing을 부른다(06 25번). */
        void main(JComponent root, ShortNotes notes, Runnable closing);

        /** 메인 창을 없앤다(D-153). 최소화되어 있으면 빈 창을 남겨 펼칠 때 지금 창을 띄운다(S569). 크기와 자리는 다음 메인 창이 이어 쓴다(S507). 트레이 아이콘은 그대로다. */
        void closeMain();

        /** 메인 창을 숨긴다. */
        void hide();

        /** macOS Cmd+Q에 quit를 잇는다. 그 기능이 없는 운영체제(Windows)에서는 잇지 않는다. */
        void quitKey(Runnable quit);

        /** 트레이 아이콘과 메뉴를 단다. 앞서 달았으면 그 아이콘을 이어받는다(D-153). 달았으면 true다(06 25번). */
        boolean tray(Tray tray);

        /** 30초 타이머를 켠다. */
        void timer(Tray tray);

        /** 0.5초마다 tick을 부른다. 앞서 부르던 것은 그만 부른다(D-153). */
        void watch(Runnable tick);

        /** 일정 입력 창, 시각 고치기 창, 저장 실패 창, 설정의 오류 창이 떠 있는가. */
        boolean input();

        /** 그 밖의 막는 창(물음 창, 결과 창, 캐릭터 창)이 떠 있는가. 고르기 창은 아니다. */
        boolean asking();

        /** 마우스 단추를 누르고 있거나(끌기를 포함) 메뉴나 펼친 목록이 떠 있는가(D-157). */
        boolean busy();

        /** 마우스를 마지막으로 쓴 뒤의 초. 쓴 적이 없거나 모르면 null이다. */
        default Long idleSeconds() { return null; }

        /** asking의 창을 모두 고르지 않은 채 닫는다. */
        void closeAsks();

        /** 최소화된 채 남은 빈 창이 있는가. */
        boolean minimized();

        /** 최소화된 채 남은 빈 창의 닫기 버튼에 closing을 잇는다(S580). 새 메인 창을 만들면 그 창의 닫기가 된다. */
        void onMinimizedClose(Runnable closing);

        /** 지금 창이 보이는가. 트레이에 숨었거나 최소화되어 있으면 거짓이다. */
        boolean visible();

        /** 이 앱의 창(대화 창도 든다)이 활성 창인가. */
        default boolean active() { return false; }

        /** 캐릭터 창을 앱 창 위에 띄운다. dress면 꾸미기 탭으로 연다(D-58, D-93). */
        void character(CharacterDialog character, boolean dress);

        /** 펫 데려오기 창을 앱 창 위에 띄우고 닫힐 때까지 기다린다(05 펫 데려오기 창, 프로토타입 AdoptDialog.show). */
        void adopt(AdoptDialog adopt, JOptionPane pane);

        /** 일정 입력 창을 메인 창 내용 가운데에 띄우고 닫힐 때까지 기다린다(05 일정 입력 창, 프로토타입 TaskDialog.open). */
        void task(TaskDialog task);

        /** 휴지통의 삭제 확인 창을 메인 창 내용 가운데에 띄우고 고른 단추의 번호를 돌려준다(TaskDialog.confirmDelete의 ask). */
        int confirmDelete(JOptionPane pane);

        /** 예시 지우기 확인 창에 question을 묻고 고른 단추의 번호를 돌려준다(TaskDialog.confirmSamples의 show). */
        int confirmSamples(String question);

        /** 둘러보기 끝내기 창에 question을 묻고 고른 단추의 번호를 돌려준다. keep은 가운데 단추의 글이다(D-153). */
        int endTour(String question, String keep);

        /** 시각 고치기 창을 누른 단추 anchor 아래에 띄우고 닫힐 때까지 기다린다(05 시각 고치기 창, 프로토타입 TimeEditor.open). */
        void time(TimeEditor time, Component anchor);

        /** 자동 배치 결과 창을 메인 창 내용 가운데에 띄우고 닫힐 때까지 기다린다(05 자동 배치 결과 창, 프로토타입 AutoPlaceDialog.open). */
        void autoPlace(AutoPlaceDialog autoPlace);

        /** 저장 실패 창을 띄운다(AppController의 errors). */
        void saveFailed(String text);

        /** 확인만 있는 오류 창을 dialog로 띄우고 닫힐 때까지 기다린다(S579). */
        void alert(Runnable dialog);

        /** 앱을 끝낸다. */
        void exit(int code);

        /** 두 번째 실행의 신호를 받으면 지금 창을 앞으로 가져온 뒤 shown을 부른다(06 24번, docs/porting/tray.md). */
        void signal(Runnable shown);

        /** 지금 창을 보이고 앞으로 가져온다. 트레이의 열기와 알림 누르기가 부른다. */
        void front();
    }

    /** 실제 창을 띄운다. 창이 떠야 해서 검사하지 않는다. */
    private static final class Swing implements Shell {
        /** 지금 떠 있는 창(고르기 창이나 메인 창). */
        private Window front;
        /** 메인 창의 내용. 데려오기 창을 그 가운데에 띄운다(프로토타입 app.root). */
        private JComponent root;
        private Runnable shown = () -> { };
        /** 트레이 아이콘을 받는 트레이. */
        private Tray tray;
        private Runnable tick = () -> { };
        private final Busy busy = new Busy();
        /** tick이 막는 창을 띄워도 타이머는 멎지 않게 뒤로 넘긴다. */
        private final Timer watch = new Timer(WATCH_MS, e -> SwingUtilities.invokeLater(() -> tick.run()));
        /** 최소화된 채 비운 메인 창. 없으면 null이다(S569). */
        private JFrame folded;
        private Runnable minimizedClose = () -> { };
        /** 떠 있는 입력 창과 확인만 있는 오류 창의 수. */
        private int inputs;
        /** 없앤 메인 창의 크기와 자리. 처음이면 null이다. */
        private Rectangle bounds;
        private int state;

        public void unchecked(IOException failure, Path file) { LockDialog.show(null, failure, file); }

        public RunEvents.Environment environment() {
            GraphicsConfiguration screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
            Long millis = ProcessHandle.current().info().startInstant().map(t -> Duration.between(t, Instant.now()).toMillis())
                    .filter(ms -> ms >= 0).orElse(null);
            return new RunEvents.Environment(System.getProperty("os.version"), System.getProperty("os.arch"), System.getProperty("java.version"),
                    System.getProperty("user.language"), screen.getBounds().width, screen.getBounds().height,
                    (int) Math.round(screen.getDefaultTransform().getScaleX() * 100), SystemTray.isSupported(), millis);
        }

        public void unreadable(Reason reason, Path file) { UnreadableDialog.show(null, reason, file); }
        public void signal(Runnable shown) { this.shown = shown; }

        public void pick(PickDialog pick, boolean shown, Runnable closed) {
            JDialog dialog = pick.dialog(closed);
            front = dialog;
            if (shown) {
                dialog.setVisible(true);
            }
        }

        public void main(JComponent root, ShortNotes notes, Runnable closing) {
            this.root = root;
            minimizedClose = closing;
            JFrame frame = AppWindow.frame(root, closing);
            if (bounds != null) {
                frame.setBounds(bounds);
                frame.setExtendedState(state);
            }
            notes.on(frame.getRootPane());
            front = frame;
        }

        public void closeMain() {
            bounds = front.getBounds();
            state = front instanceof Frame f ? f.getExtendedState() & ~Frame.ICONIFIED : Frame.NORMAL;
            if (front instanceof JFrame f && f.isVisible() && iconified()) {
                fold(f);
            } else {
                front.dispose();
            }
        }

        private boolean iconified() {
            return front instanceof Frame f && (f.getExtendedState() & Frame.ICONIFIED) != 0;
        }

        /** 펼치면 두 번째 실행의 신호처럼 지금 창을 띄우고, 닫으면 앱 창의 닫기다(S580). 펼칠 때 앞의 홈이 보이지 않게 비운다. */
        private void fold(JFrame f) {
            folded = f;
            f.getLayeredPane().removeAll();
            f.setContentPane(new JPanel());
            for (WindowListener l : f.getWindowListeners()) {
                f.removeWindowListener(l);
            }
            f.addWindowListener(new WindowAdapter() {
                @Override
                public void windowDeiconified(WindowEvent e) {
                    signalled();
                }

                @Override
                public void windowClosing(WindowEvent e) {
                    minimizedClose.run();
                }
            });
        }

        public boolean minimized() { return folded != null; }
        public void onMinimizedClose(Runnable closing) { minimizedClose = closing; }

        private void unfold() {
            if (folded != null) {
                folded.dispose();
                folded = null;
            }
        }

        public void hide() {
            unfold();
            front.setVisible(false);
        }

        public void quitKey(Runnable quit) {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                Desktop.getDesktop().setQuitHandler((e, response) -> SwingUtilities.invokeLater(quit));
            }
        }

        /** 신호를 받으면 Swing 스레드에서 부른다(02 UC-01 1a). */
        void signalled() {
            if (front != null) {
                Runnable then = shown; // 숨은 고르기 창은 front가 시작할 때까지 기다린다. 그때의 shown은 새 앱 창의 것이다.
                front();
                then.run();
            }
        }

        /** 내려 둔 창도 펴서 보이고 앞으로 가져온다. */
        public void front() {
            unfold();
            if (front instanceof Frame f) {
                f.setExtendedState(f.getExtendedState() & ~Frame.ICONIFIED);
            }
            front.setVisible(true);
            front.toFront();
        }
        public boolean tray(Tray next) {
            boolean on = tray == null ? next.install() : next.takeOver(tray);
            tray = next;
            return on;
        }
        public void timer(Tray tray) { tray.start(); }
        public void watch(Runnable tick) {
            this.tick = tick;
            if (!watch.isRunning()) {
                Toolkit.getDefaultToolkit().addAWTEventListener(busy, Busy.EVENTS);
            }
            watch.start();
        }

        private void input(Runnable show) {
            inputs++;
            try {
                show.run();
            } finally {
                inputs--;
            }
        }

        public boolean input() { return inputs > 0; }
        public boolean asking() { return !asks().isEmpty(); }
        public Long idleSeconds() { return busy.idleSeconds(); }
        public boolean busy() { return busy.now(); }
        public void closeAsks() { asks().forEach(Window::dispose); }
        public boolean active() { return KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != null; }
        public boolean visible() { return front.isVisible() && !iconified(); }

        private List<Window> asks() {
            return Arrays.stream(Window.getWindows())
                    .filter(w -> w instanceof Dialog d && d.isModal() && d.isVisible() && d != front).toList();
        }

        public void character(CharacterDialog character, boolean dress) { character.open(front, dress); }
        public void adopt(AdoptDialog adopt, JOptionPane pane) { adopt.show(root, pane); }
        public void task(TaskDialog task) { input(() -> task.dialog(root).setVisible(true)); }
        public int confirmDelete(JOptionPane pane) { return TaskDialog.chooseDelete(root, pane); }
        public int confirmSamples(String question) { return TaskDialog.chooseSamples(root, question); }
        public int endTour(String question, String keep) { return TourDialog.choose(root, question, keep); }
        public void time(TimeEditor time, Component anchor) { input(() -> time.dialog(root, anchor).setVisible(true)); }
        public void autoPlace(AutoPlaceDialog autoPlace) { autoPlace.dialog(root).setVisible(true); }
        public void saveFailed(String text) { alert(() -> AppWindow.saveFailed(text)); }
        public void alert(Runnable dialog) { input(dialog); }
        public void exit(int code) { System.exit(code); }
    }

    /** 잡히지 않은 오류를 적고 Java가 하던 대로 찍는다. */
    static Thread.UncaughtExceptionHandler uncaught(Usage usage) {
        return (thread, e) -> {
            usage.error(Usage.Source.UNCAUGHT, e);
            System.err.print("Exception in thread \"" + thread.getName() + "\" ");
            e.printStackTrace(System.err);
        };
    }

    /** 사용 기록의 머리에 적을 것. installed는 설치된 앱의 자리(D-114)이고 JAR면 null이다. */
    static RunInfo runInfo(String[] args, String os, String installed) {
        String family = os.startsWith("Mac") ? "macos" : os.startsWith("Windows") ? "windows" : os.startsWith("Linux") ? "linux" : "other";
        return new RunInfo(SettingsScreen.VERSION, family, installed == null ? "jar" : "installer", List.of(args).contains("--data-dir"));
    }

    /** 이미 켜져 있는지 확인한 실행. */
    static void start(DataStore store, Path folder, Clock clock, Shell shell, boolean autostart) {
        start(null, store, folder, clock, shell, autostart);
    }

    /**
     * UC-01. 06 21번 load의 결과로 갈린다. 창은 shell이 띄운다. autostart면 메인 창을 띄우지 않는다(07 실행 모드). failure는 이미
     * 켜져 있는지 확인하지 못한 까닭(06 24번)이고, 있으면 앱이 켜지면서 그것을 알리는 창이 함께 뜬다(02 UC-01 1c, D-129).
     */
    static void start(IOException failure, DataStore store, Path folder, Clock clock, Shell shell, boolean autostart) {
        start(failure, store, folder, clock, shell, autostart, Usage.NONE);
    }

    /** usage에 기록한다(D-161). 처음부터 시작한 뒤의 새 앱 창도 같은 기록을 쓴다. */
    static void start(IOException failure, DataStore store, Path folder, Clock clock, Shell shell, boolean autostart, Usage usage) {
        LoadResult result = store.load();
        boolean unread = result.status() == LoadResult.Status.UNREADABLE;
        usage.record(() -> unread ? RunEvents.startFailed(result, shell.environment()) : RunEvents.started(result, autostart, shell.environment()));
        if (failure != null && !unread) {
            usage.record(() -> RunEvents.instanceCheckFailed(failure));
            // 첫 창을 띄운 뒤에 뜨게 뒤로 넣는다. 고르기 창은 막는 창이라 그 뒤의 문장은 고르기가 끝나야 돈다(07).
            SwingUtilities.invokeLater(() -> shell.unchecked(failure, folder.resolve(SingleInstance.FILE)));
        }
        switch (result.status()) {
            case UNREADABLE -> {
                // UC-01 2b: 파일을 건드리지 않고 끝낸다. 종료 코드 1은 오류로 끝났다는 뜻이다(docs/porting/main.md).
                shell.unreadable(result.reason(), folder.resolve(SqliteDataStore.FILE));
                shell.exit(1);
            }
            case FIRST_RUN -> {
                AppData data = new AppData(clock);
                data.useUsage(usage);
                pick(data, store, folder, clock, shell);
            }
            case LOADED -> {
                AppData data = result.data();
                data.useUsage(usage);
                if (data.getPets().isEmpty()) { // 처음부터 시작한 뒤 첫 화면을 닫은 파일(D-153)
                    back(data, new AppController(data, store, shell::saveFailed), OnboardingEvents.Reason.REOPENED, true, "", store, folder, clock, shell);
                } else {
                    open(data, new AppController(data, store, shell::saveFailed), store, folder, clock, shell, autostart,
                            Motion.swing(data.isReduceMotion()), "");
                }
            }
        }
    }

    /** 첫 실행. 빈 AppData이고 고르기 창과 메인 창이 controller 하나를 같이 쓴다(07 seq-uc01, docs/porting/main.md). */
    private static void pick(AppData data, DataStore store, Path folder, Clock clock, Shell shell) {
        pick(data, new AppController(data, store, shell::saveFailed), OnboardingEvents.Reason.FIRST_RUN, true, () -> { }, "", store, folder, clock, shell);
    }

    /**
     * 돌아간 첫 화면(D-153). data에는 남은 일정이 있고 펫이 없다. 남은 일정의 알림이 오고 트레이 아이콘이 있다(S524). 앱 창이 숨어 있었으면
     * shown이 거짓이고 열기에 띄운다(S531). typed는 앞 앱 창의 빠른 추가 칸의 글이다(S532).
     */
    private static void back(AppData data, AppController app, OnboardingEvents.Reason reason, boolean shown, String typed, DataStore store,
            Path folder, Clock clock, Shell shell) {
        Tray tray = new Tray(app, clock, shell::front);
        app.setQuit(() -> shell.exit(0));
        shell.quitKey(() -> app.quit(RunEvents.Via.QUIT_KEY));
        boolean trayOn = shell.tray(tray);
        shell.onMinimizedClose(() -> AppWindow.close(app, trayOn, shell::hide, tray::notice));
        shell.signal(() -> { }); // 고르기 창일 때의 신호는 15번을 부르지 않는다(E-ONE-5).
        seen(app, shell, trayOn);
        shell.timer(tray);
        pick(data, app, reason, shown, tray::stop, typed, store, folder, clock, shell);
    }

    private static void seen(AppController app, Shell shell, boolean trayOn) {
        app.setSeen(() -> new WindowEvents.Seen(shell.visible(), shell.active(), shell.input() || shell.asking(), trayOn));
    }

    /**
     * 고르기 창. 펫이 생기면 picked를 부르고 메인 창을 띄운다(docs/porting/tray.md). 닫으면 0으로 끝낸다(프로토타입 Main). 다른 실행이 먼저
     * 시작했으면 1초 안에 창을 닫고 메인 창을 띄운다(S270). 숨은 고르기 창이면 메인 창도 숨긴 채다.
     */
    private static void pick(AppData data, AppController app, OnboardingEvents.Reason reason, boolean shown, Runnable picked, String typed,
            DataStore store, Path folder, Clock clock, Shell shell) {
        // 고르기 창도 앱의 Motion으로 누름이 움직이고 메인 창이 이어 쓴다(motion-spec.md 9.2절, #720).
        Motion motion = Motion.swing(data.isReduceMotion());
        Press.use(motion);
        PickDialog pick = new PickDialog();
        pick.record(data.usage(), reason);
        BiConsumer<Boolean, Boolean> start = (hidden, joined) -> {
            picked.run();
            if (joined) {
                app.join();
            }
            ShortNotes notes = open(data, app, store, folder, clock, shell, hidden, motion, typed);
            if (joined) {
                joined(data, notes);
            }
        };
        pick.onStart(new PetController(data, app), data, joined -> start.accept(false, joined));
        shell.watch(() -> {
            TourState now = store.tour();
            if (now != null && now.pets() && !shell.input() && !shell.asking()) {
                boolean hidden = !shell.visible();
                app.peek();
                pick.closeIfPicked(data, () -> start.accept(hidden, true));
            }
        });
        shell.pick(pick, shown, () -> shell.exit(0));
    }

    /** 다른 실행이 시작한 펫의 종류를 짧은 글로 알린다(S270). */
    private static void joined(AppData data, ShortNotes notes) {
        notes.show("다른 창에서 " + data.getPets().get(0).getKind().label() + "로 시작했어요");
    }

    /**
     * 메인 창과 30초 타이머. 차례는 프로토타입 create와 main과 같다. 화면의 refresh는 Theme.clear보다 먼저 건다(home.md S3ac,
     * settings.md S10b). 설정은 이 컴퓨터의 운영체제 등록을 읽는다. 트레이를 먼저 달아야 창 닫기가 트레이 지원을 안다. 앱 창의 짧은 글을 돌려준다.
     */
    private static ShortNotes open(AppData data, AppController app, DataStore store, Path folder, Clock clock, Shell shell, boolean autostart,
            Motion motion, String typed) {
        ErrorLog errors = new ErrorLog(folder, clock, SettingsScreen.VERSION);
        data.onError(e -> { // 오류를 낸 화면만 옛 값이다(D-128)
            errors.record(e);
            data.usage().error(Usage.Source.LISTENER, e);
        });
        AppWindow window = new AppWindow(data, app, motion); // 움직임 시계는 앱에 하나(D-122)
        app.setView(() -> new WindowEvents.View(window.current(), window.root().getWidth(), window.root().getHeight()));
        Press.use(window.motion()); // 누름 반응(#720)도 같은 시계를 쓴다
        ShortNotes notes = new ShortNotes();
        PetMood mood = new PetMood(data, app.getBubble(), window.motion());
        PetMood.use(mood); // 펫 표정의 상황(D-127). 첫 브리핑보다 먼저 건다
        RewardController reward = new RewardController(data, app);
        MainScreen home = new MainScreen(data, app, new HomeController(data, app), reward);
        // 펫이 보이는 곳(홈 카드, 캐릭터 창, 일정관리, 나의 방)은 앱의 움직임 시계로 숨쉰다(design-system.md 11절, #721).
        home.motion(window.motion());
        home.onGone = () -> notes.show("다른 창에서 지운 할 일이에요");
        app.setRead(() -> {
            mood.read();
            home.read();
        });
        // 남은 예시(06 31번)는 데이터만 읽어 센다. "예시 지우기"는 아래에서 설정과 같은 clearSamples를 잇는다(docs/porting/examples.md).
        home.samples = () -> !Tour.on(data) && !Examples.samples(data).isEmpty(); // 둘러보는 중에는 둘러보기 끝내기가 있다(D-153)
        window.watch(app.perf().timed(Op.REFRESH_HOME, home::refresh));
        window.addScreen("홈", "오늘도 계획을 세우고, 조금씩 성장해요!", home);
        // 여러 줄 짧은 글은 홈에서만 달력 카드 쪽이다. 화면을 옮기면 다시 놓는다(06 36번).
        notes.beside(() -> window.current().equals("홈") ? home.calendarEdge(window.root()) : null);
        window.watch(notes::place);
        // 캐릭터 창(D-58)의 화면은 데이터 변경에 스스로 다시 그린다(docs/porting/character.md S8e). 홈 펫 카드는 상태 탭으로 열고
        // (D-59, D-80), 나의 방(S7)의 장신구 칸과 "{이름} 꾸미기"는 같은 여는 함수에 꾸미기 탭(true)을 넘긴다(D-83, D-93).
        CharacterDialog character = new CharacterDialog(data, new PetController(data, app));
        character.motion(window.motion());
        character.busy = shell::busy;
        Consumer<Boolean> openCharacter = dress -> notes.hold(() -> character.during(() -> shell.character(character, dress)));
        home.openCharacter = () -> openCharacter.accept(false);
        // 일정 입력 창(docs/porting/task-dialog.md S4m). "일정 추가"는 06 14번 forAdd의 메인 날, 연필과 두 번 누르기와 메뉴 "수정"은 그
        // 일정의 날짜로 연다(프로토타입 TaskController.add, edit).
        TaskController tasks = new TaskController(data, app);
        tasks.setFromHome(() -> window.current().equals("홈")); // 일정관리에서 넣은 말은 홈 말풍선에만(D-94, 프로토타입 fromHome)
        BiConsumer<LocalDate, From> add = (day, from) -> notes.hold(() -> {
            TaskDialog dialog = new TaskDialog(data, clock, tasks, null, day).from(new By(from, null));
            dialog.during(shell::busy, () -> shell.task(dialog));
        });
        home.openAdd = (day, from) -> add.accept(DefaultDates.forAdd(Screen.MAIN, day, null, data.today()), from);
        // 빠른 추가는 같은 add로 넣는다. 겹침 물음은 입력 창과 같지만 시각이 없어 불리지 않는다(docs/porting/quick-add.md C4a).
        home.onQuickAdd = d -> tasks.add(d, o -> TaskDialog.askOverlap(data, null, home, o));
        // 다른 앱의 저장을 덮었으면 창이 닫힌 뒤 짧은 글과 되돌리기를 보인다(D-148).
        CoveredNotes covered = new CoveredNotes(tasks, notes, o -> TaskDialog.askOverlap(data, null, window.root(), o));
        window.watch(covered::refresh);
        // 떠 있는 동안 건드리지 않은 칸이 다른 앱의 저장을 따라간다(D-157).
        home.onEdit = (t, by) -> covered.open(() -> {
            TaskDialog edit = new TaskDialog(data, clock, tasks, t, t.getDate()).from(by);
            edit.during(shell::busy, () -> shell.task(edit));
        });
        // 휴지통은 확인과 범위를 먼저 묻고 취소면 지우지 않는다(seq-uc06, 프로토타입 TaskController.delete).
        home.onDelete = (t, by) -> {
            DeleteScope scope = notes.hold(() -> TaskDialog.confirmDelete(data, null, t, () -> tasks.latest(t), shell::confirmDelete));
            if (scope != null) {
                tasks.delete(t, scope, TaskEvents.Way.delete(by));
            }
        };
        // 시각 고치기 창(docs/porting/schedule.md S5f). 홈 알약과 일정관리 시계 단추가 같은 여는 함수를 쓰고, 끝낸 일과 창을 연 날이 오늘
        // 전인 기간 할 일은 열지 않는다(프로토타입 TaskController.editTime).
        TaskRows.TimeOpener openTime = (t, day, at, by) -> {
            if (TimeEditor.opens(t, day, data.today())) {
                covered.open(() -> {
                    TimeEditor time = TimeEditor.of(t, day, LocalDateTime.now(clock), tasks).from(data, by);
                    time.during(shell::busy, () -> shell.time(time, at));
                });
            }
        };
        home.onTime = openTime;
        // 일정관리의 연필, 두 번 누르기, 메뉴, 휴지통, 시계 단추는 홈과 같은 함수다. "일정 추가"는 화면이 넘긴 날(06 14번)로 같은 입력 창을
        // 연다. "자동 배치"는 보이는 주의 결과 창을 열고 적용하면 놓인 블록을 보인다(docs/porting/auto-place-dialog.md).
        ScheduleScreen schedule = new ScheduleScreen(data, app, reward, clock);
        schedule.motion(window.motion());
        schedule.onEdit = home.onEdit;
        schedule.onDelete = home.onDelete;
        schedule.onTime = openTime;
        schedule.openAdd = add;
        // 결과 창의 안은 누른 때 계산하고 띄우기만 펫의 고민 뒤로 늦춘다(D-122, docs/porting/auto-place-dialog.md #718).
        schedule.openAutoPlace = start -> {
            AutoPlaceDialog plan = AutoPlaceDialog.of(data, start, LocalDateTime.now(clock), schedule.thinks(), tasks, schedule::showPlaced);
            schedule.think(() -> {
                if (!app.over()) { // 고민하는 사이 첫 화면이 되었으면 띄우지 않는다(D-153).
                    notes.hold(() -> plan.during(() -> shell.autoPlace(plan))); // 떠 있는 동안 다른 앱을 따라간다(D-157).
                    String why = AutoPlacer.goneText(plan.gone()); // 놓을 일이 없어 닫은 까닭(D-150)
                    if (why != null) {
                        notes.show(why);
                    }
                }
            });
        };
        // 목록 줄을 시간표에 놓으면 controller가 놓고, 글 상자의 "되돌리기"가 되돌린다. 겹침과 범위는 일정 입력 창과 같은 물음 창이다
        // (docs/porting/drag.md C2b, 프로토타입 TaskRows의 control.drop).
        schedule.onPlace = (t, day, minute) -> tasks.placeAt(t, day, minute, o -> TaskDialog.askOverlap(data, null, schedule, o),
                () -> TaskDialog.chooseScope(data, null, schedule, t));
        schedule.onUndo = () -> tasks.undoPlace().text();
        schedule.shown = () -> window.current().equals("일정관리");
        schedule.redraw = window::redraw;
        window.watch(app.perf().timed(Op.REFRESH_SCHEDULE, schedule::refresh));
        window.addScreen("일정관리", "내 일정을 한눈에 확인하고, 체계적으로 관리해요!", schedule);
        // 나의 방(docs/porting/room.md S7k). 장신구 칸과 "{이름} 꾸미기"는 캐릭터 창을 꾸미기 탭으로 열고, "+"는 데려오기 창을 앱 창 위에
        // 띄운다. 머리 오른쪽에는 공통 카드 대신 나의 방 카드 셋을 둔다(D-47, D-52).
        PetScreen room = new PetScreen(data, app, new PetController(data, app));
        room.motion(window.motion());
        room.openCharacter = () -> openCharacter.accept(true);
        room.showAdopt = (d, pane) -> notes.hold(() -> shell.adopt(d, pane));
        room.hold(notes::hold);
        room.onNote(notes::show);
        window.watch(app.perf().timed(Op.REFRESH_ROOM, room::refresh));
        window.addScreen("나의 방", "나만의 공간을 꾸미고, 반려동물과 함께 시간을 보내요!", room, room.headRight());
        // 통계(docs/porting/stats-screen.md S9k). 머리 오른쪽은 기간 단추 줄(D-47)이고, 통계 화면일 때 창 바탕에 자는 고양이를 그린다.
        // 메뉴의 통계를 누를 때마다 주간 이번 주로 돌아간다(O1 잠정, 05, 06이 정하지 않음, 페르소나 투표 전 잠정).
        StatsScreen stats = new StatsScreen(data);
        window.watch(app.perf().timed(Op.STATS, stats::refresh));
        window.addScreen("통계", "나의 계획 실천과 일정 완료 추이를 한눈에 확인해요!", stats, stats.headControls());
        window.backdrop("통계", StatsScreen.sleepingCat());
        window.onShow("통계", stats::shown);
        DayWatcher watcher = new DayWatcher(data, app);
        OsAutostart os = OsAutostart.here();
        SettingsScreen settings = new SettingsScreen(data, new SettingsController(data, app, os), os, folder);
        settings.shown = () -> window.current().equals("설정");
        settings.alerting = shell::alert;
        settings.touring = () -> Tour.on(data);
        settings.samples = () -> Examples.samples(data).size();
        // 홈 띠와 설정의 "예시 지우기"는 같은 확인 창을 거쳐 controller가 지운다(docs/porting/examples.md C5c).
        Predicate<String> sure = q -> TaskDialog.confirmSamples(data, () -> shell.confirmSamples(q));
        home.clearSamples = () -> tasks.clearSamples(sure, TaskController.SamplePlace.HOME);
        settings.clearSamples = () -> tasks.clearSamples(sure, TaskController.SamplePlace.SETTINGS);
        // 둘러보기 끝내기(06 31번, D-153). 예시만 지우기는 더 묻지 않는다(S517).
        TourController tour = new TourController(data, app);
        window.touring = () -> Tour.on(data);
        window.onTourEnd = () -> tour.end(shell::endTour, () -> tasks.clearSamples(question -> true));
        window.watch(app.perf().timed(Op.REFRESH_SETTINGS, settings::refresh));
        window.addScreen("설정", "플래닝펫을 내게 맞게 바꿔요.", settings);
        window.idle = shell::idleSeconds;
        window.onQuickFocus = home::focusQuickAdd;
        window.onNewTask = () -> {
            if (window.current().equals("일정관리")) {
                schedule.openAdd.accept(DefaultDates.forAdd(Screen.SCHEDULE, null, schedule.weekStart(), data.today()), From.SHORTCUT);
            } else {
                home.openAdd.accept(home.selectedDay(), From.SHORTCUT);
            }
        };
        window.watch(() -> Theme.clear(window.root()));
        Theme.clear(window.root());
        Tray tray = new Tray(app, watcher, clock, window, home, shell::front);
        ResourceLog resource = new ResourceLog(data, app.perf(), shell::visible, window::current);
        tray.onTick = now -> {
            schedule.tickNow(now);
            resource.tick();
        };
        home.type(typed);
        // 처음부터 시작했다(D-153). 앱 창을 버리고 첫 화면으로 간다. 값은 듣는 곳이 없는 사본이다. 입력 창을 닫기 전에 다른 실행이 또 시작했으면
        // 그 펫의 새 앱 창이다.
        TourWatch watch = new TourWatch(data, app, store, shell, home::follow, latest -> {
            boolean shown = shell.visible();
            tray.stop();
            notes.clear();
            shell.closeMain();
            AppController next = new AppController(latest, store, shell::saveFailed);
            next.keepSent(app);
            if (latest.getPets().isEmpty()) {
                back(latest, next, OnboardingEvents.Reason.START_OVER, shown, home.typed(), store, folder, clock, shell);
            } else {
                next.join();
                joined(latest, open(latest, next, store, folder, clock, shell, !shown, Motion.swing(latest.isReduceMotion()), home.typed()));
            }
        });
        app.setQuit(() -> { // 끝내기는 오류가 아니다(docs/porting/tray.md).
            home.quitting();
            shell.exit(0);
        });
        shell.quitKey(() -> app.quit(RunEvents.Via.QUIT_KEY));
        boolean trayOn = shell.tray(tray);
        shell.main(window.root(), notes, () -> {
            schedule.windowClosed();
            window.close(trayOn, shell::hide, tray::notice);
        });
        seen(app, shell, trayOn);
        // 트레이가 없으면 창 없이 남지 않는다(페르소나 투표 전 잠정, docs/porting/tray.md). 최소화된 창이 남아 있으면 그대로다(S581).
        if (!autostart || !trayOn && !shell.minimized()) {
            shell.front();
            app.onWindowShown(Trigger.LAUNCH);
        }
        shell.signal(() -> app.onWindowShown(Trigger.SECOND_INSTANCE)); // 고르기 창일 때의 신호는 15번을 부르지 않는다(E-ONE-5).
        shell.timer(tray);
        shell.watch(watch::tick);
        return notes;
    }

    /** 데이터 폴더. --data-dir 뒤에 경로가 없으면 IllegalArgumentException. 모르는 인자는 무시한다. */
    public static Path dataFolder(String[] args) {
        return dataFolder(args, System.getProperty("os.name"), System.getenv(), System.getProperty("user.home"));
    }

    /** 운영체제 값을 바꿔 끼우는 검사용 입구. */
    static Path dataFolder(String[] args, String os, Map<String, String> env, String home) {
        Path chosen = null;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--data-dir")) {
                if (i + 1 == args.length || args[i + 1].isBlank() || args[i + 1].startsWith("--")) {
                    throw new IllegalArgumentException(NO_DATA_DIR);
                }
                chosen = Path.of(args[++i]);
            }
        }
        return chosen != null ? chosen : osFolder(os, env, home);
    }

    /** 06 21번의 운영체제 데이터 폴더. */
    private static Path osFolder(String os, Map<String, String> env, String home) {
        String appData = env.get("APPDATA");
        if (os.startsWith("Windows") && appData != null && !appData.isBlank()) {
            return Path.of(appData, "PlanningPet");
        }
        if (os.startsWith("Mac")) {
            return Path.of(home, "Library", "Application Support", "PlanningPet");
        }
        return Path.of(home, ".planningpet");
    }
}
