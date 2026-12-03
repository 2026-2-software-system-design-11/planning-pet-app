package planningpet.usage.store;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import planningpet.usage.model.Ref;

/** 설치 값과 가명의 소금값(D-160). usage 폴더의 install.json에 한 번만 생기고 고치거나 덮지 않는다. */
record Install(String id, String salt, State state) {
    /** 이 실행이 만들었는가, 있던 것인가, 파일에 두지 못해 이 실행만의 값인가. */
    enum State { CREATED, KEPT, MEMORY }

    /** 아직 파일에 두지 않은 새 값. */
    static Install fresh() {
        byte[] salt = new byte[32];
        new SecureRandom().nextBytes(salt);
        return new Install(UUID.randomUUID().toString(), HexFormat.of().formatHex(salt), State.MEMORY);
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
}
