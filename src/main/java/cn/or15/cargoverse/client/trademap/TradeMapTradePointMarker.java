package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** One generated trade point discovered by the current player. */
record TradeMapTradePointMarker(String instanceId, ResourceLocation structureId,
                                String displayName, int prosperityLevel,
                                BlockPos position, int minX, int minZ,
                                int maxX, int maxZ,
                                List<String> consumedCargoGoods,
                                List<String> outputCargoGoods,
                                TradeMapDiscoveryInfo discovery,
                                long lastVisitedAt, String manufacturerName)
    implements TradeMapSelectableMarker {
    TradeMapTradePointMarker(String instanceId, ResourceLocation structureId,
                            String displayName, int prosperityLevel,
                            BlockPos position, int minX, int minZ, int maxX, int maxZ,
                            List<String> consumedCargoGoods, List<String> outputCargoGoods,
                            TradeMapDiscoveryInfo discovery, long lastVisitedAt) {
        this(instanceId, structureId, displayName, prosperityLevel, position,
            minX, minZ, maxX, maxZ, consumedCargoGoods, outputCargoGoods,
            discovery, lastVisitedAt, "");
    }

    TradeMapTradePointMarker {
        manufacturerName = manufacturerName == null ? "" : manufacturerName.strip();
        displayName = displayName == null ? "" : displayName.trim();
        prosperityLevel = Math.max(
            cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket
                .PLAYER_TRADE_POINT_LEVEL,
            Math.min(5, prosperityLevel));
        consumedCargoGoods = consumedCargoGoods == null
            ? List.of() : List.copyOf(consumedCargoGoods);
        outputCargoGoods = outputCargoGoods == null
            ? List.of() : List.copyOf(outputCargoGoods);
    }

    public Component mapName() {
        return Component.literal(this.displayName.isBlank()
            ? this.instanceId : this.displayName);
    }

    public Kind markerKind() {
        return Kind.TRADE_POINT;
    }

    TradeMapTradePointMarker withManufacturer(String name) {
        return new TradeMapTradePointMarker(instanceId, structureId, displayName,
            prosperityLevel, position, minX, minZ, maxX, maxZ,
            consumedCargoGoods, outputCargoGoods, discovery, lastVisitedAt, name);
    }

    boolean playerTradePoint() {
        return prosperityLevel
            == cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket
                .PLAYER_TRADE_POINT_LEVEL;
    }

    UUID ownerId() {
        if (!playerTradePoint()) return null;
        String path = this.structureId.getPath();
        String prefix = "player_trade_point/";
        if (!path.startsWith(prefix)) return null;
        try {
            return UUID.fromString(path.substring(prefix.length()));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

}
