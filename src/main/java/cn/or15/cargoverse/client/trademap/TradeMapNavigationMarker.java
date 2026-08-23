package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** One named navigation beacon known by this client. */
record TradeMapNavigationMarker(String markerId, String displayName,
                                BlockPos position) {
    TradeMapNavigationMarker {
        markerId = markerId == null ? "" : markerId;
        displayName = displayName == null ? "" : displayName.trim();
    }

    Component mapName() {
        return Component.literal(this.displayName);
    }
}
