package planningpet.app.view;

import java.awt.AWTException;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.Timer;
import planningpet.app.controller.AppController;
import planningpet.app.controller.DayWatcher;
import planningpet.app.model.RunEvents;
import planningpet.app.model.WindowEvents.Trigger;
import planningpet.app.model.WindowEvents;
import planningpet.common.view.AppIcon;
import planningpet.home.view.MainScreen;
import planningpet.schedule.model.Reminder;

/** 30초 타이머와 0.5초 타이머, 운영체제 알림(07). 06 23번 날 바뀜과 17번 일정 시작 알림을 본다(docs/porting/tray.md). */
public final class Tray {
    /** 06 17번과 23번의 30초. */
    static final int PERIOD_MS = 30_000;
    /** 앱 날짜를 견주는 사이. 04:00 뒤와 잠자기에서 깬 뒤 1초 안에 새 날이게 한다(06 23번, D-136). */
    static final int DAY_MS = 500;
    /** 05 그 밖의 창과 알림의 처음 창 닫기 안내(06 25번). */
    static final String NOTICE = "플래닝펫은 트레이에서 계속 알림을 보내요";
    /** attach가 돌려준 것 가운데 알림이나 아이콘 누르기. */
    static final String CLICK = "누르기";
    private final AppController app;
    /** 첫 화면의 트레이면 null이다. */
    private final DayWatcher watcher;
    private final AppWindow window;
    private final MainScreen home;
    /** 창을 보이고 앞으로 가져온다. Main이 넣는다. */
    private final Runnable front;
    private final Timer timer;
    private final Timer dayTimer;
    /** 운영체제 알림(제목, 내용). 트레이 아이콘을 달면 그 아이콘의 알림(정보 그림 없는 NONE, D-121)이 된다. 검사가 바꿔 끼운다. */
    BiConsumer<String, String> notify = (title, text) -> { };
    /** 30초마다 날 바뀜을 본 뒤 지금을 받는다. Main이 일정관리의 지금 시각선 옮기기를 넣는다(06 19번). */
    public Consumer<LocalDateTime> onTick = now -> { };
    /** 운영체제에 단 아이콘. 달지 않았으면 null이다. */
    private Port port;
    /** 마지막으로 띄운 일정 시작 알림의 할 일 날짜. 그 뒤 첫 사건을 알림 누르기로 본다. */
    private LocalDate alerted;

    public Tray(AppController app, DayWatcher watcher, Clock clock, AppWindow window, MainScreen home, Runnable front) {
        this.app = app;
        this.watcher = watcher;
        this.window = window;
        this.home = home;
        this.front = front;
        timer = new Timer(PERIOD_MS, e -> tick(LocalDateTime.now(clock)));
        dayTimer = new Timer(DAY_MS, e -> watcher.tick(LocalDateTime.now(clock)));
    }

    /** 돌아간 첫 화면의 트레이(D-153). 일정 시작 알림만 보내고, 열기와 알림 누르기는 첫 화면을 앞으로 가져오기만 한다. 날 바뀜은 보지 않는다. */
    public Tray(AppController app, Clock clock, Runnable front) {
        this(app, null, clock, null, null, front);
    }

    /** 타이머를 켠다. Main이 메인 창을 띄우고 15번을 부른 뒤 켠다(docs/porting/main.md). */
    public void start() {
        timer.start();
        if (watcher != null) {
            dayTimer.start();
        }
    }

    /** 타이머를 멈춘다. 아이콘은 그대로이고 다음 트레이가 takeOver로 이어받는다. */
    public void stop() {
        timer.stop();
        dayTimer.stop();
    }

    Timer timer() { return timer; }
    Timer dayTimer() { return dayTimer; }

    /** 날 바뀜을 먼저 보고 보낼 일정 시작 알림을 띄운다. 알림의 날은 할 일의 date다(D-77로 다음 날 시작해도 목록이 있는 날). */
    void tick(LocalDateTime now) {
        if (watcher != null) {
            watcher.tick(now);
        }
        onTick.accept(now);
        for (Reminder r : app.dueReminders(now)) {
            notify.accept(r.title(), r.text());
            alerted = r.task().getDate();
        }
    }

    /**
     * 알림이나 트레이 아이콘의 사건. Java가 둘을 가르지 못해 알림 뒤 첫 사건을 알림 누르기로 보고, 창을 앞으로 가져와 홈에서 그 날을
     * 고르고 15번을 부른다(seq-uc13). 그 밖의 사건은 열기와 같다.
     */
    void clicked() {
        LocalDate day = alerted;
        alerted = null;
        if (day == null || watcher == null) {
            open(Trigger.TRAY_ICON);
            return;
        }
        front.run();
        window.show("홈", WindowEvents.Via.NOTIFICATION_GUESS);
        home.showDay(day);
        app.onWindowShown(Trigger.NOTIFICATION_GUESS);
    }

    /** 처음 창 닫기 안내(UC-19 1a). 제목은 앱 이름이다. 남은 일정 시작 알림의 날짜를 지워 다음 사건은 열기와 같다. */
    public void notice() {
        alerted = null;
        notify.accept("플래닝펫", NOTICE);
    }

    /** 트레이 아이콘 하나가 사건을 넘기는 곳. 앱이 첫 화면으로 돌아가고 다시 시작해도 아이콘을 떼지 않고 받는 트레이만 바꾼다(D-153). */
    private static final class Port {
        Tray now;
        BiConsumer<String, String> notify;
    }

    /** 새 아이콘의 사건을 이 트레이가 받는다. notify는 그 아이콘의 알림이다. 메뉴와 누르기가 부를 것을 돌려준다. */
    Map<String, Runnable> attach(BiConsumer<String, String> notify) {
        Port p = new Port();
        p.now = this;
        p.notify = notify;
        port = p;
        this.notify = notify;
        Map<String, Runnable> events = new LinkedHashMap<>();
        menu().keySet().forEach(name -> events.put(name, () -> p.now.menu().get(name).run()));
        events.put(CLICK, () -> p.now.clicked());
        return events;
    }

    /** before가 단 아이콘을 이어받는다. 달지 않았으면 거짓이다. */
    public boolean takeOver(Tray before) {
        port = before.port;
        if (port == null) {
            return false;
        }
        port.now = this;
        notify = port.notify;
        return true;
    }

    /** 아이콘과 메뉴를 운영체제 트레이에 단다. 달면 true다. 화면에 아이콘이 생겨 검사하지 않는다(docs/porting/tray.md 3절). */
    public boolean install() {
        if (!SystemTray.isSupported()) {
            return false;
        }
        PopupMenu popup = new PopupMenu();
        TrayIcon icon = new TrayIcon(AppIcon.image(64), AppWindow.TITLE, popup);
        Map<String, Runnable> events = attach((title, text) -> icon.displayMessage(title, text, TrayIcon.MessageType.NONE));
        Runnable click = events.remove(CLICK);
        events.forEach((name, run) -> {
            MenuItem item = new MenuItem(name);
            item.addActionListener(e -> run.run());
            popup.add(item);
        });
        icon.setImageAutoSize(true);
        icon.addActionListener(e -> click.run());
        try {
            SystemTray.getSystemTray().add(icon);
        } catch (AWTException e) {
            port = null;
            notify = (title, text) -> { };
            return false;
        }
        return true;
    }

    /** 트레이 메뉴의 이름과 할 일(06 25번). 열기는 창을 보이고 15번을 부르고, 끝내기는 앱을 끝낸다. */
    public Map<String, Runnable> menu() {
        Map<String, Runnable> menu = new LinkedHashMap<>();
        menu.put("열기", () -> open(Trigger.TRAY_MENU));
        menu.put("끝내기", () -> app.quit(RunEvents.Via.TRAY));
        return menu;
    }

    private void open(Trigger trigger) {
        front.run();
        if (watcher != null) {
            app.onWindowShown(trigger);
        }
    }
}
