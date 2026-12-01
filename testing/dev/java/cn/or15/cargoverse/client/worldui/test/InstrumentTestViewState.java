package cn.or15.cargoverse.client.worldui.test;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Preview-only state; the key keeps each placed block's animation independent. */
public record InstrumentTestViewState(long revision, long seconds,
                                      long animationKey)
    implements WorldUiViewState {
}
