package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Client presentation data for the player-operated trade-point core. */
public record PlayerTradePointViewState(
    long revision, String ownerName,
    long walletBalance, long totalCargoThroughput, long totalTradeValue,
    long netProfit,
    int readinessMask, boolean open, boolean operational,
    long animationKey
) implements WorldUiViewState {
    public PlayerTradePointViewState {
        ownerName = safe(ownerName);
        walletBalance = Math.max(0L, walletBalance);
        totalCargoThroughput = Math.max(0L, totalCargoThroughput);
        totalTradeValue = Math.max(0L, totalTradeValue);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
