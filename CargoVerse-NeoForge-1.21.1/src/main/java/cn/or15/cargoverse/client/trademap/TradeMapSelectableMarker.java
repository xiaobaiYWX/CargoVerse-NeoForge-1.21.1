package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

/** Shared identity and position for clickable structure and trade-point markers. */
sealed interface TradeMapSelectableMarker
    permits TradeMapStructureMarker, TradeMapTradePointMarker {
    String instanceId();
    Component mapName();
    BlockPos position();
    ResourceLocation structureId();
    TradeMapDiscoveryInfo discovery();
    long lastVisitedAt();
    Kind markerKind();

    default Reference reference() {
        return new Reference(markerKind(), instanceId());
    }

    enum Kind { TRADE_POINT, STRUCTURE }

    /** IDs in the two independent marker stores may overlap. */
    record Reference(Kind kind, String instanceId) {}
}
