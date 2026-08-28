package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** One generated trade point discovered by the current player. */
record TradeMapTradePointMarker(String instanceId, ResourceLocation structureId,
                                String displayName, int prosperityLevel,
                                BlockPos position, int minX, int minZ,
                                int maxX, int maxZ,
                                List<String> consumedCargoGoods,
                                List<String> outputCargoGoods,
                                boolean catalogKnown,
                                TradeMapDiscoveryInfo discovery,
                                long lastVisitedAt) {
    TradeMapTradePointMarker {
        displayName = displayName == null ? "" : displayName.trim();
        prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
        consumedCargoGoods = consumedCargoGoods == null
            ? List.of() : List.copyOf(consumedCargoGoods);
        outputCargoGoods = outputCargoGoods == null
            ? List.of() : List.copyOf(outputCargoGoods);
    }

    Component mapName() {
        return Component.literal(this.displayName.isBlank()
            ? this.instanceId : this.displayName);
    }

    TradeMapTradePointMarker withTerminalData(int level,
                                               List<String> consumedCargoGoods,
                                               List<String> outputCargoGoods) {
        return new TradeMapTradePointMarker(this.instanceId, this.structureId,
            this.displayName, level, this.position, this.minX, this.minZ,
            this.maxX, this.maxZ, consumedCargoGoods, outputCargoGoods, true,
            this.discovery, this.lastVisitedAt);
    }
}
