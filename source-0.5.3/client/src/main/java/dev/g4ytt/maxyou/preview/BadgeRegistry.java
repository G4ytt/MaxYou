package dev.g4ytt.maxyou.preview;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Pinned display roles. Knowing an ID or a hash never authenticates the holder. */
final class BadgeRegistry {
    static final int NONE = 0, SUPPORTER = 1, DEVELOPER = 2;
    private static final String OWNER = "";
    private static final String SECOND = "";

    private BadgeRegistry() {}

    static boolean owner(long id) { return id > 0 && OWNER.equals(key(id)); }
    static boolean permanent(long id) { return id > 0 && permanentKey(key(id)); }
    static boolean permanentKey(String key) { return key != null && key.length() == 64 && (OWNER.equals(key) || SECOND.equals(key)); }

    static int role(String name) {
        if ("developer".equals(name)) return DEVELOPER;
        if ("supporter".equals(name)) return SUPPORTER;
        return NONE;
    }

    static String key(long id) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] bytes = d.digest(("maxyou-badge-v1:" + id).getBytes(StandardCharsets.US_ASCII));
            StringBuilder result = new StringBuilder(64);
            for (byte b : bytes) {
                result.append(Character.forDigit((b & 255) >>> 4,16));
                result.append(Character.forDigit(b & 15,16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
