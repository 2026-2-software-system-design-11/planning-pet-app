package planningpet.usage.store;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import planningpet.usage.model.Ref;

/** 설치 값과 가명의 소금값(D-160). usage 폴더의 install.json에 한 번만 생기고 고치거나 덮지 않는다. */
record Install(String id, String salt, State state) {
    /** 이 실행이 만들었는가, 있던 것인가, 파일에 두지 못해 이 실행만의 값인가. */
    enum State { CREATED, KEPT, MEMORY }

    /** 다 쓴 파일 existing을 link라는 이름으로도 둔다. 있으면 FileAlreadyExistsException이다. */
    interface Linker {
        void link(Path link, Path existing) throws IOException;
    }

    static final String FILE = "install.json";
    private static final Pattern SHAPE = Pattern.compile("\\{\"format\":1,\"install_id\":\"([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})\","
            + "\"salt\":\"([0-9a-f]{64})\"}\\s*");
    /** 하드 링크가 없는 곳에서 남이 덜 쓴 글을 다시 읽는 수와 그 사이. */
    private static final int RETRIES = 10;
    private static final long PAUSE_MILLIS = 100;

    /** 아직 파일에 두지 않은 새 값. */
    static Install fresh() {
        byte[] salt = new byte[32];
        new SecureRandom().nextBytes(salt);
        return new Install(UUID.randomUUID().toString(), HexFormat.of().formatHex(salt), State.MEMORY);
    }

    /** folder의 값. 없으면 이 값을 둔다. 폴더에 쓸 수 없으면 IOException이고 나중에 다시 부른다. */
    Install open(Path folder, String runId) throws IOException {
        return open(folder, runId, Files::createLink, Install::sleep);
    }

    Install open(Path folder, String runId, Linker linker, Runnable pause) throws IOException {
        Path file = folder.resolve(FILE);
        if (Files.exists(file)) {
            return read(file);
        }
        Path tmp = folder.resolve(FILE + "." + runId + ".tmp");
        try {
            write(tmp, StandardOpenOption.CREATE);
            return link(file, tmp, linker, pause);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private Install link(Path file, Path tmp, Linker linker, Runnable pause) throws IOException {
        try {
            linker.link(file, tmp);
            return new Install(id, salt, State.CREATED);
        } catch (FileAlreadyExistsException e) {
            return read(file);
        } catch (IOException | UnsupportedOperationException e) {
            return create(file, pause);
        }
    }

    /** 하드 링크가 없는 파일 시스템. */
    private Install create(Path file, Runnable pause) throws IOException {
        try {
            write(file, StandardOpenOption.CREATE_NEW);
            return new Install(id, salt, State.CREATED);
        } catch (FileAlreadyExistsException e) {
            Install theirs = read(file);
            for (int i = 0; i < RETRIES && theirs.state == State.MEMORY; i++) {
                pause.run();
                theirs = read(file);
            }
            return theirs;
        }
    }

    /**
     * 파일의 값. 읽을 수 없거나 꼴에 맞지 않으면 이 값이다. 그래서 하드 링크가 없는 곳에서 첫 실행 둘이 겹치면, 늦게 켜진 쪽이 덜 쓴
     * 글을 만나 그 실행만의 값을 쓸 수 있다.
     */
    private Install read(Path file) {
        try {
            Matcher m = SHAPE.matcher(Files.readString(file, StandardCharsets.ISO_8859_1));
            return m.matches() ? new Install(m.group(1), m.group(2), State.KEPT) : new Install(id, salt, State.MEMORY);
        } catch (IOException e) {
            return new Install(id, salt, State.MEMORY);
        }
    }

    private void write(Path file, StandardOpenOption how) throws IOException {
        try (FileChannel ch = FileChannel.open(file, how, StandardOpenOption.WRITE)) {
            ByteBuffer text = StandardCharsets.UTF_8.encode("{\"format\":1,\"install_id\":\"" + id + "\",\"salt\":\"" + salt + "\"}\n");
            while (text.hasRemaining()) {
                ch.write(text);
            }
            ch.force(true);
        }
    }

    /** 이 설치 안에서만 같은 가명. 소금값 없이 id를 다시 셈할 수 없다. */
    String hash(Ref ref) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(HexFormat.of().parseHex(salt), "HmacSHA256"));
            String text = ref.kind().name().toLowerCase(Locale.ROOT) + ":" + ref.id();
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(PAUSE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
