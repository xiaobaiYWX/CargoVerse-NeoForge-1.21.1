package cn.or15.cargoverse.client.trademap;

import net.minecraft.client.multiplayer.ClientLevel;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Produces filesystem-safe client-local keys without exposing server addresses in paths. */
final class TradeMapWorldKey {
    private TradeMapWorldKey() {
    }

    static String world(String fingerprint) {
        String safe = TradeMapWorldIdentity.sanitize(fingerprint);
        if (safe.isBlank()) {
            throw new IllegalArgumentException("Invalid trade-map world fingerprint");
        }
        return safe;
    }

    static String dimension(ClientLevel level) {
        return shortHash(level.dimension().location().toString());
    }

    private static String shortHash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 12);
        } catch (NoSuchAlgorithmException impossible) {
            return Integer.toUnsignedString(value.hashCode(), 16);
        }
    }
}
