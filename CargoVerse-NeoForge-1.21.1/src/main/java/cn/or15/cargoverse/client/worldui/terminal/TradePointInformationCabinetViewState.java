package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Immutable presentation data for the information cabinet's three canvases. */
public record TradePointInformationCabinetViewState(
    long revision,
    boolean bound,
    String displayName,
    int prosperityLevel,
    long currentDayTradeValue,
    long remainingTicks,
    long animationKey
) implements WorldUiViewState {
    public TradePointInformationCabinetViewState {
        displayName = displayName == null ? "" : displayName.trim();
        prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
        currentDayTradeValue = Math.max(0L, currentDayTradeValue);
        remainingTicks = Math.max(0L, remainingTicks);
    }
}
