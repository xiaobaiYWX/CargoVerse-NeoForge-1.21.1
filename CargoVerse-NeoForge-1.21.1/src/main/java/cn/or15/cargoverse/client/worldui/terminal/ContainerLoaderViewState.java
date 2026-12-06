package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;

public record ContainerLoaderViewState(
    long revision,
    boolean bound,
    ContainerLoaderDisplaySnapshot snapshot,
    long animationKey,
    boolean areaReady
) implements WorldUiViewState {
    public ContainerLoaderViewState(long revision, boolean bound, ContainerLoaderDisplaySnapshot snapshot, long animationKey) {
        this(revision, bound, snapshot, animationKey, true);
    }
    public ContainerLoaderViewState {
        snapshot = snapshot == null
            ? ContainerLoaderDisplaySnapshot.EMPTY : snapshot;
    }
}
