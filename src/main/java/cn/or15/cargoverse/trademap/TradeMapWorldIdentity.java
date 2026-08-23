package cn.or15.cargoverse.trademap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/** Produces a stable, non-plaintext cache identity for one server world. */
public final class TradeMapWorldIdentity {
    public static final int FINGERPRINT_LENGTH = 24;

    public static String fromWorld(UUID worldId, long seed) {
        String source = "cargoverse:trade_map:" + worldId + ':' + seed;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(source.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, FINGERPRINT_LENGTH / 2);
        } catch (NoSuchAlgorithmException impossible) {
            return String.format("%024x", worldId.getLeastSignificantBits()
                ^ worldId.getMostSignificantBits() ^ seed);
        }
    }

    public static String sanitize(String fingerprint) {
        if (fingerprint == null) return "";
        String safe = fingerprint.strip().toLowerCase(Locale.ROOT);
        return safe.length() == FINGERPRINT_LENGTH
            && safe.chars().allMatch(TradeMapWorldIdentity::isLowerHex)
            ? safe : "";
    }

    private static boolean isLowerHex(int value) {
        return value >= '0' && value <= '9' || value >= 'a' && value <= 'f';
    }

    private TradeMapWorldIdentity() {
    }
}
