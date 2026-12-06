package cn.or15.cargoverse.playertrade;

import java.util.Objects;
import java.util.UUID;

/** Stable identity stored in a player trade point's delegated manager list. */
public record PlayerTradeManager(UUID playerId, String playerName) {
    public static final int MAX_NAME_LENGTH = 64;

    public PlayerTradeManager {
        Objects.requireNonNull(playerId, "playerId");
        playerName = normalizeName(playerName);
    }

    public static String normalizeName(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= MAX_NAME_LENGTH ? normalized
            : normalized.substring(0, MAX_NAME_LENGTH);
    }
}
