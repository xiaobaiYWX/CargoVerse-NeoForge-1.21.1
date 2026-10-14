package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

/** One named navigation beacon known by this client. */
record TradeMapNavigationMarker(String markerId, String displayName,
                                BlockPos position) implements TradeMapSelectableMarker {
    TradeMapNavigationMarker {
        markerId = markerId == null ? "" : markerId;
        displayName = displayName == null ? "" : displayName.trim();
    }

    public Component mapName() {
        return Component.literal(this.displayName);
    }

    public String instanceId() { return markerId; }
    public Kind markerKind() { return Kind.NAVIGATION; }
    public ResourceLocation structureId() {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "player_trade_beacon");
    }
    public TradeMapDiscoveryInfo discovery() { return new TradeMapDiscoveryInfo("", 0L); }
    public long lastVisitedAt() { return 0L; }
}
