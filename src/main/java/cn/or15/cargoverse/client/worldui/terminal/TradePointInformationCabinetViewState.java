package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Immutable presentation data for the information cabinet's three canvases. */
public record TradePointInformationCabinetViewState(
    long revision,
    boolean bound,
    String displayName,
    int prosperityLevel,
    double activity,
    double activityDelta,
    double currentDayTradeValue,
    long remainingTicks,
    long animationKey
) implements WorldUiViewState {
    public TradePointInformationCabinetViewState {
        displayName = displayName == null ? "" : displayName.trim();
        prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
        activity = Double.isFinite(activity)
            ? Math.max(0.0D, Math.min(1.0D, activity)) : 0.0D;
        activityDelta = Double.isFinite(activityDelta)
            ? Math.max(-1.0D, Math.min(1.0D, activityDelta)) : 0.0D;
        currentDayTradeValue = Double.isFinite(currentDayTradeValue)
            ? Math.max(0.0D, currentDayTradeValue) : 0.0D;
        remainingTicks = Math.max(0L, remainingTicks);
    }
}
