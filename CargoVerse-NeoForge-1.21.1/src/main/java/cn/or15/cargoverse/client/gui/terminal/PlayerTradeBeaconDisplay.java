package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.PlayerTradeBeaconViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;

/** Split-flap instruments on the player trade-point beacon console. */
public final class PlayerTradeBeaconDisplay {
    private static final SplitFlapDisplay NAME = new SplitFlapDisplay(30,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("player_beacon_name"));
    private static final SplitFlapDisplay STATUS = new SplitFlapDisplay(12,
        SplitFlapDisplay.Alignment.LEFT,
        InstrumentInfo.localized("player_beacon_status"));
    private final InstrumentStateCache<AnimationState> animations =
        new InstrumentStateCache<>(ignored -> new AnimationState());

    public void render(WorldUiRenderContext context,
                       PlayerTradeBeaconViewState state) {
        AnimationState animation = animations.stateFor(state.animationKey());
        if (PlayerTradeBeaconWorldUi.NAME.equals(context.surfaceId())) {
            NAME.renderAnimated(context, state.broadcastName(),
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.name);
        } else if (PlayerTradeBeaconWorldUi.STATUS.equals(
            context.surfaceId())) {
            STATUS.renderAnimated(context, state.broadcasting()
                    ? "BROADCAST" : "STOPPED",
                context.canvasBounds(), WorldUiRenderLayers.CONTENT,
                animation.status);
        }
    }

    private static final class AnimationState {
        private final SplitFlapDisplay.AnimationState name =
            NAME.createAnimationState();
        private final SplitFlapDisplay.AnimationState status =
            STATUS.createAnimationState();
    }
}
