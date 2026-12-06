package cn.or15.cargoverse.trademap;

import net.minecraft.network.FriendlyByteBuf;

/** Immutable server-authoritative attribution attached to discovered markers. */
public record TradeMapDiscoveryInfo(String playerName, long discoveredAt) {
    public static final int MAX_PLAYER_NAME_LENGTH = 64;

    public TradeMapDiscoveryInfo {
        playerName = sanitizePlayerName(playerName);
        discoveredAt = Math.max(0L, discoveredAt);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.playerName, MAX_PLAYER_NAME_LENGTH);
        buffer.writeLong(this.discoveredAt);
    }

    public static TradeMapDiscoveryInfo read(FriendlyByteBuf buffer) {
        return new TradeMapDiscoveryInfo(
            buffer.readUtf(MAX_PLAYER_NAME_LENGTH), buffer.readLong());
    }

    private static String sanitizePlayerName(String value) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= MAX_PLAYER_NAME_LENGTH
            ? safe : safe.substring(0, MAX_PLAYER_NAME_LENGTH);
    }
}
