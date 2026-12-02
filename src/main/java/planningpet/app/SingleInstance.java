package planningpet.app;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** 06 24번. 데이터 폴더의 잠금 파일로 앱이 하나만 실행되게 한다(07 실행 모드, docs/porting/tray.md). */
public final class SingleInstance {
    static final String FILE = "planningpet.lock";
    /** 잠그는 자리. Windows는 잠근 영역을 다른 프로세스가 읽지 못해 포트를 적는 파일 앞쪽을 피한다. */
    private static final long LOCK_AT = Long.MAX_VALUE - 1;
    /** 이미 실행 중인지 확인하지 못하면 다시 하는 수와 그 사이(D-129). 모두 1초쯤이다. */
    private static final int RETRIES = 10;
    private static final long PAUSE_MILLIS = 100;
    private final Path folder;
    private final Runnable onSignal;
    /** 다시 하기 앞의 기다림. */
    private final Runnable pause;
    private FileChannel channel;
    private ServerSocket server;
    private IOException failure;

    /** onSignal은 두 번째 앱이 신호를 보낼 때마다 신호를 받는 스레드에서 불린다. */
    public SingleInstance(Path folder, Runnable onSignal) {
        this(folder, onSignal, SingleInstance::sleep);
    }

    /** 기다림을 바꿔 끼우는 검사용 입구. */
    SingleInstance(Path folder, Runnable onSignal, Runnable pause) {
        this.folder = folder;
        this.onSignal = onSignal;
        this.pause = pause;
    }

    /**
     * 잠금 파일을 잡으면 127.0.0.1의 빈 포트에서 신호를 기다리고 그 포트를 파일에 적고 true다. 다른 실행이 잡고 있으면 파일의 포트로 신호를
     * 보내고 바로 false다. 입출력 예외로 어느 쪽인지 모르면 다시 하고, 끝내 모르면 true이고 failure가 마지막 예외다(D-129).
     */
    public boolean acquire() {
        for (int left = RETRIES; ; left--) {
            try {
                boolean first = hold();
                failure = null;
                if (first) {
                    open();
                } else {
                    signal(folder.resolve(FILE));
                }
                return first;
            } catch (IOException e) {
                failure = e;
            }
            if (left == 0) {
                return true;
            }
            pause.run();
        }
    }

    /** 이미 실행 중인지 확인하지 못한 까닭. 확인했으면 null이다. */
    public IOException failure() {
        return failure;
    }

    /** 잠금을 잡으면 참, 다른 실행이 잡고 있으면 거짓. 같은 JVM이 잡았으면 OverlappingFileLockException이라 이것도 거짓이다. */
    private boolean hold() throws IOException {
        Files.createDirectories(folder);
        FileChannel ch = FileChannel.open(folder.resolve(FILE), StandardOpenOption.CREATE, StandardOpenOption.READ,
                StandardOpenOption.WRITE);
        try {
            if (ch.tryLock(LOCK_AT, 1, false) != null) {
                channel = ch;
                return true;
            }
        } catch (OverlappingFileLockException e) {
            // 아래에서 닫는다.
        } catch (IOException e) {
            ch.close();
            throw e;
        }
        ch.close();
        return false;
    }

    /** 신호를 기다린다. 포트를 열거나 적지 못해도 첫 실행인 것은 확인했으므로 실행을 잇는다(06 24번). */
    private void open() {
        try {
            server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
            channel.truncate(0);
            channel.write(ByteBuffer.wrap(String.valueOf(server.getLocalPort()).getBytes(StandardCharsets.US_ASCII)), 0);
            channel.force(false);
            Thread listener = new Thread(this::listen, "하나만 실행");
            listener.setDaemon(true);
            listener.start();
        } catch (IOException e) {
            // 두 번째 실행은 신호를 보내지 못하고 끝난다(E-ONE-3).
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(PAUSE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 연결 하나가 신호다. 포트를 읽지 못하거나 연결할 수 없으면 보내지 않는다(E-ONE-3). */
    private static void signal(Path file) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(),
                Integer.parseInt(Files.readString(file, StandardCharsets.US_ASCII).trim()))) {
            s.getOutputStream().flush();
        } catch (IOException | IllegalArgumentException e) {
            // 실행 중인 앱이 아직 포트를 적지 않았거나 끝나는 중이다. 이 앱은 그대로 끝난다.
        }
    }

    /** 연결이 올 때마다 onSignal을 부른다. 받는 자리가 닫히면 멈춘다. */
    private void listen() {
        while (true) {
            try (Socket s = server.accept()) {
                onSignal.run();
            } catch (IOException e) {
                return;
            }
        }
    }

    /** 받는 자리와 잠금을 놓는다. 앱은 끝날 때 운영체제가 놓으므로 검사만 부른다. */
    void release() throws IOException {
        if (server != null) {
            server.close();
        }
        if (channel != null) {
            channel.close();
        }
    }
}
