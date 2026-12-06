package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

public record PlayerTradeBeaconViewState(long revision, String broadcastName,
    boolean broadcasting, long animationKey) implements WorldUiViewState {
    public PlayerTradeBeaconViewState {
        broadcastName = broadcastName == null ? "" : broadcastName;
    }
}
