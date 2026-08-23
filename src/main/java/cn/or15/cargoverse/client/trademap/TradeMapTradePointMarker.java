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
                                List<String> consumedCargoTypes,
                                List<String> outputCargoTypes,
                                boolean catalogKnown,
                                TradeMapDiscoveryInfo discovery,
                                long lastVisitedAt) {
    TradeMapTradePointMarker {
        displayName = displayName == null ? "" : displayName.trim();
        prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
        consumedCargoTypes = consumedCargoTypes == null
            ? List.of() : List.copyOf(consumedCargoTypes);
        outputCargoTypes = outputCargoTypes == null
            ? List.of() : List.copyOf(outputCargoTypes);
    }

    Component mapName() {
        return Component.literal(this.displayName.isBlank()
            ? this.instanceId : this.displayName);
    }

    TradeMapTradePointMarker withTerminalData(int level,
                                               List<String> consumedCargoTypes,
                                               List<String> outputCargoTypes) {
        return new TradeMapTradePointMarker(this.instanceId, this.structureId,
            this.displayName, level, this.position, this.minX, this.minZ,
            this.maxX, this.maxZ, consumedCargoTypes, outputCargoTypes, true,
            this.discovery, this.lastVisitedAt);
    }
}
