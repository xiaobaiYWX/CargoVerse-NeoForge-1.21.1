package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative lightweight map metadata. Terrain rasters and personal
 * trade-point knowledge deliberately remain in each client's local cache.
 */
public final class TradeMapSharedMarkerSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_map_shared_markers";

    private final Map<String, StructureMarker> structures = new LinkedHashMap<>();
    private final Map<String, NavigationMarker> navigationMarkers =
        new LinkedHashMap<>();
    private final Map<String, PlayerTradePointMarker> playerTradePoints =
        new LinkedHashMap<>();
    private final Map<String, TradeMapDiscoveryInfo> tradePointDiscoveries =
        new LinkedHashMap<>();

    public static TradeMapSharedMarkerSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(TradeMapSharedMarkerSavedData::new,
                TradeMapSharedMarkerSavedData::load), DATA_NAME);
    }

    public static TradeMapSharedMarkerSavedData load(
        CompoundTag tag, HolderLookup.Provider registries) {
        TradeMapSharedMarkerSavedData data = new TradeMapSharedMarkerSavedData();
        TradeMapSharedMarkerCodec.read(tag, data.structures,
            data.navigationMarkers, data.playerTradePoints,
            data.tradePointDiscoveries);
        return data;
    }

    public synchronized StructureRegistration discoverStructure(
        StructureMarker candidate) {
        StructureMarker existing = this.structures.get(candidate.instanceId());
        if (existing != null) return new StructureRegistration(existing, false);
        if (this.structures.size() >= SavedDataLimits.MAX_ENTRIES) {
            return new StructureRegistration(candidate, false);
        }
        this.structures.put(candidate.instanceId(), candidate);
        setDirty();
        return new StructureRegistration(candidate, true);
    }

    public synchronized boolean upsertNavigation(NavigationMarker marker) {
        NavigationMarker previous = this.navigationMarkers.get(marker.markerId());
        if (marker.equals(previous)) return false;
        if (previous == null
            && this.navigationMarkers.size() >= SavedDataLimits.MAX_ENTRIES) {
            return false;
        }
        this.navigationMarkers.put(marker.markerId(), marker);
        setDirty();
        return true;
    }

    public synchronized TradeMapDiscoveryInfo discoverTradePoint(
        String instanceId, String playerName, long discoveredAt) {
        String safeId = safe(instanceId, 256);
        TradeMapDiscoveryInfo existing = this.tradePointDiscoveries.get(safeId);
        if (existing != null) return existing;
        TradeMapDiscoveryInfo discovery = new TradeMapDiscoveryInfo(playerName,
            discoveredAt);
        if (safeId.isBlank()
            || this.tradePointDiscoveries.size() >= SavedDataLimits.MAX_ENTRIES) {
            return discovery;
        }
        this.tradePointDiscoveries.put(safeId, discovery);
        setDirty();
        return discovery;
    }

    public synchronized boolean upsertPlayerTradePoint(
        PlayerTradePointMarker marker) {
        PlayerTradePointMarker previous = this.playerTradePoints.get(
            marker.markerId());
        if (marker.equals(previous)) return false;
        if (previous == null
            && this.playerTradePoints.size() >= SavedDataLimits.MAX_ENTRIES) {
            return false;
        }
        this.playerTradePoints.put(marker.markerId(), marker);
        setDirty();
        return true;
    }

    public synchronized PlayerTradePointMarker playerTradePoint(
        String markerId) {
        return this.playerTradePoints.get(safe(markerId, 256));
    }

    public synchronized boolean removeNavigation(String markerId) {
        if (this.navigationMarkers.remove(safe(markerId, 256)) == null) return false;
        setDirty();
        return true;
    }

    public synchronized boolean removePlayerTradePoint(String markerId) {
        if (this.playerTradePoints.remove(safe(markerId, 256)) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    public synchronized List<StructureMarker> structures() {
        return List.copyOf(this.structures.values());
    }

    public synchronized List<NavigationMarker> navigationMarkers() {
        return List.copyOf(this.navigationMarkers.values());
    }

    public synchronized List<PlayerTradePointMarker> playerTradePoints() {
        return List.copyOf(this.playerTradePoints.values());
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        return TradeMapSharedMarkerCodec.write(tag, this.structures.values(),
            this.navigationMarkers.values(), this.playerTradePoints.values(),
            this.tradePointDiscoveries);
    }

    static String safe(String value, int maximumLength) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= maximumLength
            ? safe : safe.substring(0, maximumLength);
    }

    public record StructureRegistration(StructureMarker marker, boolean created) {
    }

    public record StructureMarker(
        String instanceId,
        ResourceLocation dimension,
        ResourceLocation structureId,
        ResourceLocation iconSet,
        String displayName,
        BlockPos position,
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        TradeMapDiscoveryInfo discovery
    ) {
        public StructureMarker {
            instanceId = safe(instanceId, 256);
            displayName = safe(displayName, 256);
            discovery = discovery == null
                ? new TradeMapDiscoveryInfo("", 0L) : discovery;
            position = position == null ? BlockPos.ZERO : position.immutable();
            if (minX > maxX) {
                int swap = minX;
                minX = maxX;
                maxX = swap;
            }
            if (minZ > maxZ) {
                int swap = minZ;
                minZ = maxZ;
                maxZ = swap;
            }
        }

    }

    public record NavigationMarker(
        String markerId,
        ResourceLocation dimension,
        String displayName,
        BlockPos position,
        UUID ownerId,
        boolean shared
    ) {
        public NavigationMarker {
            markerId = safe(markerId, 256);
            displayName = NavigationMarkBlockEntity.normalizeName(displayName);
            position = position == null ? BlockPos.ZERO : position.immutable();
        }

        public boolean visibleTo(UUID playerId) {
            return this.shared || this.ownerId != null
                && this.ownerId.equals(playerId);
        }
    }

    public record PlayerTradePointMarker(
        String markerId,
        ResourceLocation dimension,
        String displayName,
        BlockPos position,
        UUID ownerId,
        boolean shared,
        List<String> consumedCargoGoods,
        List<String> outputCargoGoods
    ) {
        public PlayerTradePointMarker {
            markerId = safe(markerId, 256);
            displayName = NavigationMarkBlockEntity.normalizeName(displayName);
            position = position == null ? BlockPos.ZERO : position.immutable();
            consumedCargoGoods = sanitizeCargoGoods(consumedCargoGoods);
            outputCargoGoods = sanitizeCargoGoods(outputCargoGoods);
        }

        public boolean visibleTo(UUID playerId) {
            return this.shared || this.ownerId != null
                && this.ownerId.equals(playerId);
        }

        private static List<String> sanitizeCargoGoods(List<String> values) {
            if (values == null || values.isEmpty()) return List.of();
            java.util.LinkedHashSet<String> result =
                new java.util.LinkedHashSet<>();
            for (String value : values) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) result.add(id.toString());
                if (result.size()
                    >= cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_GOODS) {
                    break;
                }
            }
            return List.copyOf(result);
        }
    }
}
