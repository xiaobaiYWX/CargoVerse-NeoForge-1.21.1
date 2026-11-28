package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.List;

import static cn.or15.cargoverse.trademap.marker.TradeMapSharedMarkerSavedData.*;

/** Versioned NBT codec for shared trade-map metadata. */
final class TradeMapSharedMarkerCodec {
    private static final int DATA_VERSION = 5;

    private TradeMapSharedMarkerCodec() {
    }

    static void read(CompoundTag tag,
                     Map<String, StructureMarker> structuresById,
                     Map<String, PlayerTradePointMarker> playerTradePointsById,
                     Map<String, TradeMapDiscoveryInfo> discoveriesById) {
        int version = tag.getInt("DataVersion");
        if (version != DATA_VERSION) {
            throw new IllegalArgumentException("Unsupported trade map marker version: " + version);
        }
        ListTag structures = tag.getList("Structures", Tag.TAG_COMPOUND);
        for (int index = 0;
             index < Math.min(structures.size(), SavedDataLimits.MAX_ENTRIES);
             index++) {
            StructureMarker marker = readStructure(structures.getCompound(index));
            if (marker != null) structuresById.put(marker.instanceId(), marker);
        }
        ListTag playerTradePoints = tag.getList("PlayerTradePoints", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(playerTradePoints.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            PlayerTradePointMarker marker = readPlayerTradePoint(playerTradePoints.getCompound(index));
            if (marker != null) playerTradePointsById.put(marker.markerId(), marker);
        }
        ListTag tradePoints = tag.getList("TradePointDiscoveries", Tag.TAG_COMPOUND);
        for (int index = 0;
             index < Math.min(tradePoints.size(), SavedDataLimits.MAX_ENTRIES);
             index++) {
            CompoundTag row = tradePoints.getCompound(index);
            String instanceId = safe(row.getString("InstanceId"), 256);
            if (!instanceId.isBlank()) {
                discoveriesById.put(instanceId, readDiscovery(row));
            }
        }
    }

    static CompoundTag write(CompoundTag tag,
                             Iterable<StructureMarker> structureMarkers,
                             Iterable<PlayerTradePointMarker> playerTradePoints,
                             Map<String, TradeMapDiscoveryInfo> discoveriesById) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag structures = new ListTag();
        for (StructureMarker marker : structureMarkers) {
            if (structures.size() >= SavedDataLimits.MAX_ENTRIES) break;
            structures.add(writeStructure(marker));
        }
        tag.put("Structures", structures);

        ListTag playerMarkers = new ListTag();
        for (PlayerTradePointMarker marker : playerTradePoints) {
            if (playerMarkers.size() >= SavedDataLimits.MAX_ENTRIES) break;
            playerMarkers.add(writePlayerTradePoint(marker));
        }
        tag.put("PlayerTradePoints", playerMarkers);

        ListTag tradePoints = new ListTag();
        for (Map.Entry<String, TradeMapDiscoveryInfo> entry
            : discoveriesById.entrySet()) {
            if (tradePoints.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = writeDiscovery(entry.getValue());
            row.putString("InstanceId", entry.getKey());
            tradePoints.add(row);
        }
        tag.put("TradePointDiscoveries", tradePoints);
        return tag;
    }

    private static CompoundTag writeStructure(StructureMarker marker) {
        CompoundTag tag = new CompoundTag();
        tag.putString("InstanceId", marker.instanceId());
        tag.putString("Dimension", marker.dimension().toString());
        tag.putString("StructureId", marker.structureId().toString());
        tag.putLong("Position", marker.position().asLong());
        tag.putInt("MinX", marker.minX());
        tag.putInt("MinZ", marker.minZ());
        tag.putInt("MaxX", marker.maxX());
        tag.putInt("MaxZ", marker.maxZ());
        tag.merge(writeDiscovery(marker.discovery()));
        return tag;
    }

    private static StructureMarker readStructure(CompoundTag tag) {
        ResourceLocation dimension = ResourceLocation.tryParse(
            safe(tag.getString("Dimension"), 256));
        ResourceLocation structureId = ResourceLocation.tryParse(
            safe(tag.getString("StructureId"), 256));
        String instanceId = safe(tag.getString("InstanceId"), 256);
        if (instanceId.isBlank() || dimension == null || structureId == null) return null;
        return new StructureMarker(instanceId, dimension, structureId,
            BlockPos.of(tag.getLong("Position")),
            tag.getInt("MinX"), tag.getInt("MinZ"),
            tag.getInt("MaxX"), tag.getInt("MaxZ"), readDiscovery(tag));
    }

    private static CompoundTag writePlayerTradePoint(
        PlayerTradePointMarker marker) {
        CompoundTag tag = new CompoundTag();
        tag.putString("MarkerId", marker.markerId());
        tag.putString("Dimension", marker.dimension().toString());
        tag.putString("DisplayName", marker.displayName());
        tag.putLong("Position", marker.position().asLong());
        if (marker.ownerId() != null) tag.putUUID("OwnerId", marker.ownerId());
        tag.put("ConsumedCargoGoods", writeStrings(marker.consumedCargoGoods()));
        tag.put("OutputCargoGoods", writeStrings(marker.outputCargoGoods()));
        return tag;
    }

    private static PlayerTradePointMarker readPlayerTradePoint(
        CompoundTag tag) {
        String markerId = safe(tag.getString("MarkerId"), 256);
        ResourceLocation dimension = ResourceLocation.tryParse(
            safe(tag.getString("Dimension"), 256));
        String displayName = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(tag.getString("DisplayName"));
        if (markerId.isBlank() || dimension == null || displayName.isBlank()) {
            return null;
        }
        return new PlayerTradePointMarker(markerId, dimension, displayName,
            BlockPos.of(tag.getLong("Position")),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null,
            readStrings(tag.getList("ConsumedCargoGoods", Tag.TAG_STRING)),
            readStrings(tag.getList("OutputCargoGoods", Tag.TAG_STRING)));
    }

    private static ListTag writeStrings(List<String> values) {
        ListTag list = new ListTag();
        for (String value : values) {
            list.add(net.minecraft.nbt.StringTag.valueOf(value));
        }
        return list;
    }

    private static List<String> readStrings(ListTag values) {
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        for (int index = 0; index < Math.min(values.size(),
            cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog.MAX_GOODS); index++) {
            result.add(values.getString(index));
        }
        return List.copyOf(result);
    }

    private static CompoundTag writeDiscovery(TradeMapDiscoveryInfo discovery) {
        CompoundTag tag = new CompoundTag();
        tag.putString("FirstDiscoveredBy", discovery.playerName());
        tag.putLong("FirstDiscoveredAt", discovery.discoveredAt());
        return tag;
    }

    private static TradeMapDiscoveryInfo readDiscovery(CompoundTag tag) {
        return new TradeMapDiscoveryInfo(tag.getString("FirstDiscoveredBy"), tag.getLong("FirstDiscoveredAt"));
    }
}
