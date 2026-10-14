package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.trademap.marker.TradeMapMarkerIconSets;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small client-local index independent from terrain raster cache versions. */
final class TradeMapStructureMarkerStore {
    private static final int MAGIC = 0x43564D53; // CVMS
    private static final int VERSION = 7;
    private static final int MAX_MARKERS = 100_000;

    private final Path file;
    private final Map<String, TradeMapStructureMarker> markers = new LinkedHashMap<>();
    private final TradeMapMarkerSpatialIndex spatialIndex =
        new TradeMapMarkerSpatialIndex();
    private boolean dirty;

    TradeMapStructureMarkerStore(Path directory) {
        this.file = directory.resolve("structure_markers.cvmarks");
        load();
    }

    Collection<TradeMapStructureMarker> markers() {
        return this.markers.values();
    }

    TradeMapStructureMarker find(String id) {
        return this.markers.get(id);
    }

    List<TradeMapStructureMarker> markersInside(double minX, double minZ,
                                                double maxX, double maxZ) {
        return this.spatialIndex.idsInside(minX, minZ, maxX, maxZ).stream()
            .map(this.markers::get).filter(java.util.Objects::nonNull).toList();
    }

    void putAll(Collection<TradeMapStructureMarkersPacket.Entry> entries) {
        if (entries == null) return;
        long now = System.currentTimeMillis();
        for (TradeMapStructureMarkersPacket.Entry entry : entries) {
            if (entry == null || entry.instanceId().isBlank()
                || !TradeMapMarkerIconSets.isStructureIconSet(entry.iconSet())) continue;
            TradeMapStructureMarker previous = this.markers.get(entry.instanceId());
            if (previous == null && this.markers.size() >= MAX_MARKERS) break;
            long lastVisitedAt = previous == null ? 0L : previous.lastVisitedAt();
            if (entry.visitedByRecipient()) lastVisitedAt = now;
            TradeMapStructureMarker marker = new TradeMapStructureMarker(entry.instanceId(),
                entry.structureId(), entry.iconSet(), entry.displayName(), entry.position(),
                entry.minX(), entry.minZ(), entry.maxX(), entry.maxZ(),
                entry.discovery(), lastVisitedAt);
            this.markers.put(entry.instanceId(), marker);
            this.spatialIndex.upsert(entry.instanceId(), marker.minX(), marker.minZ(),
                marker.maxX(), marker.maxZ());
            if (!marker.equals(previous)) this.dirty = true;
        }
    }

    void flush() {
        if (!this.dirty) return;
        boolean saved = TradeMapMarkerFile.write(this.file, MAGIC, VERSION,
            "structure", output -> {
                output.writeInt(this.markers.size());
                for (TradeMapStructureMarker marker : this.markers.values()) {
                    output.writeUTF(marker.instanceId());
                    output.writeUTF(marker.structureId().toString());
                    output.writeUTF(marker.iconSet().toString());
                    output.writeUTF(marker.displayName());
                    output.writeInt(marker.position().getX());
                    output.writeInt(marker.position().getY());
                    output.writeInt(marker.position().getZ());
                    output.writeInt(marker.minX());
                    output.writeInt(marker.minZ());
                    output.writeInt(marker.maxX());
                    output.writeInt(marker.maxZ());
                    output.writeUTF(marker.discovery().playerName());
                    output.writeLong(marker.discovery().discoveredAt());
                    output.writeLong(marker.lastVisitedAt());
                }
            });
        if (saved) this.dirty = false;
    }

    private void load() {
        TradeMapMarkerFile.read(this.file, MAGIC, VERSION, "structure", input -> {
            int count = Math.min(MAX_MARKERS, Math.max(0, input.readInt()));
            for (int index = 0; index < count; index++) {
                String instanceId = input.readUTF();
                ResourceLocation structureId = ResourceLocation.tryParse(input.readUTF());
                ResourceLocation iconSet = ResourceLocation.tryParse(input.readUTF());
                String displayName = input.readUTF();
                BlockPos position = new BlockPos(input.readInt(), input.readInt(), input.readInt());
                int minX = input.readInt();
                int minZ = input.readInt();
                int maxX = input.readInt();
                int maxZ = input.readInt();
                TradeMapDiscoveryInfo discovery = new TradeMapDiscoveryInfo(
                    input.readUTF(), input.readLong());
                long lastVisitedAt = input.readLong();
                if (!instanceId.isBlank() && structureId != null
                    && TradeMapMarkerIconSets.isStructureIconSet(iconSet)) {
                    TradeMapStructureMarker marker = new TradeMapStructureMarker(instanceId,
                        structureId, iconSet, displayName, position,
                        minX, minZ, maxX, maxZ, discovery, lastVisitedAt);
                    this.markers.put(instanceId, marker);
                    this.spatialIndex.upsert(instanceId, marker.minX(), marker.minZ(),
                        marker.maxX(), marker.maxZ());
                }
            }
        });
    }
}
