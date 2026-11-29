package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import cn.or15.cargoverse.maintenance.AuthoritativeSavedData;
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
    private static final String WORLD_ID_TAG = "WorldId";
    private static final SavedData.Factory<TradeMapSharedMarkerSavedData> FACTORY =
        new SavedData.Factory<>(TradeMapSharedMarkerSavedData::new, TradeMapSharedMarkerSavedData::load);

    private final Map<String, StructureMarker> structures = new LinkedHashMap<>();
    private final Map<String, PlayerTradePointMarker> playerTradePoints =
        new LinkedHashMap<>();
    private final Map<String, TradeMapDiscoveryInfo> tradePointDiscoveries =
        new LinkedHashMap<>();
    private final UUID worldId;

    TradeMapSharedMarkerSavedData() {
        this(UUID.randomUUID());
        setDirty();
    }

    private TradeMapSharedMarkerSavedData(UUID worldId) {
        this.worldId = worldId;
    }

    public static TradeMapSharedMarkerSavedData get(MinecraftServer server) {
        return AuthoritativeSavedData.get(server.overworld(), FACTORY, DATA_NAME);
    }

    public static TradeMapSharedMarkerSavedData load(
        CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.hasUUID(WORLD_ID_TAG)) {
            throw new IllegalArgumentException("Missing trade map world identity");
        }
        TradeMapSharedMarkerSavedData data = new TradeMapSharedMarkerSavedData(tag.getUUID(WORLD_ID_TAG));
        TradeMapSharedMarkerCodec.read(tag, data.structures,
            data.playerTradePoints, data.tradePointDiscoveries);
        return data;
    }

    public UUID worldId() {
        return worldId;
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

    public synchronized List<PlayerTradePointMarker> playerTradePoints() {
        return List.copyOf(this.playerTradePoints.values());
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        tag.putUUID(WORLD_ID_TAG, worldId);
        return TradeMapSharedMarkerCodec.write(tag, this.structures.values(),
            this.playerTradePoints.values(),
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
        BlockPos position,
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        TradeMapDiscoveryInfo discovery
    ) {
        public StructureMarker {
            instanceId = safe(instanceId, 256);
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

    public record PlayerTradePointMarker(
        String markerId,
        ResourceLocation dimension,
        String displayName,
        BlockPos position,
        UUID ownerId,
        List<String> consumedCargoGoods,
        List<String> outputCargoGoods
    ) {
        public PlayerTradePointMarker {
            markerId = safe(markerId, 256);
            displayName = TradeMapMarkerNames.normalizeName(displayName);
            position = position == null ? BlockPos.ZERO : position.immutable();
            consumedCargoGoods = sanitizeCargoGoods(consumedCargoGoods);
            outputCargoGoods = sanitizeCargoGoods(outputCargoGoods);
        }

        private static List<String> sanitizeCargoGoods(List<String> values) {
            if (values == null || values.isEmpty()) return List.of();
            java.util.LinkedHashSet<String> result =
                new java.util.LinkedHashSet<>();
            for (String value : values) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) result.add(id.toString());
                if (result.size()
                    >= cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog.MAX_GOODS) {
                    break;
                }
            }
            return List.copyOf(result);
        }
    }
}
