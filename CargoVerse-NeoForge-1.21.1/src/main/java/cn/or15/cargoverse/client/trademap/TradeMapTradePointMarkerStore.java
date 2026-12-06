package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;

/** Client-local discovered trade-point index, separate from generic structures. */
final class TradeMapTradePointMarkerStore {
    private static final int MAGIC = 0x43565450; // CVTP
    private static final int VERSION = 6;
    private static final int MAX_MARKERS = 100_000;

    private final Path file;
    private final Map<String, TradeMapTradePointMarker> markers =
        new LinkedHashMap<>();
    private final TradeMapMarkerSpatialIndex spatialIndex =
        new TradeMapMarkerSpatialIndex();
    private boolean dirty;
    private final Set<String> hiddenMarkers = new HashSet<>();

    TradeMapTradePointMarkerStore(Path directory) {
        this.file = directory.resolve("trade_point_markers.cvmarks");
        load();
    }

    /** Complete learned catalogue, including hidden points used by navigation and routes. */
    Collection<TradeMapTradePointMarker> markers() {
        return this.markers.values();
    }

    TradeMapTradePointMarker find(String id) {
        return this.markers.get(id);
    }

    List<TradeMapTradePointMarker> markersInside(double minX, double minZ,
                                                 double maxX, double maxZ) {
        return this.spatialIndex.idsInside(minX, minZ, maxX, maxZ).stream()
            .map(this.markers::get).filter(java.util.Objects::nonNull).toList();
    }

    void putAll(Collection<TradeMapTradePointMarkersPacket.Entry> entries) {
        apply(entries, List.of());
    }

    void apply(Collection<TradeMapTradePointMarkersPacket.Entry> entries,
               Collection<String> removedMarkerIds) {
        apply(entries, removedMarkerIds, false);
    }

    void apply(Collection<TradeMapTradePointMarkersPacket.Entry> entries,
               Collection<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        if (fullPlayerSnapshot) {
            for (var marker : markers.values()) {
                if (marker.playerTradePoint()) hide(marker.instanceId());
            }
        }
        if (removedMarkerIds != null) {
            for (String markerId : removedMarkerIds) {
                if (markerId != null) hide(markerId);
            }
        }
        if (entries == null) return;
        long now = System.currentTimeMillis();
        for (TradeMapTradePointMarkersPacket.Entry entry : entries) {
            if (entry == null || entry.instanceId().isBlank()) continue;
            TradeMapTradePointMarker previous = this.markers.get(entry.instanceId());
            if (previous == null && this.markers.size() >= MAX_MARKERS) break;
            TradeMapTradePointMarker marker = new TradeMapTradePointMarker(
                entry.instanceId(), entry.structureId(), entry.displayName(),
                entry.prosperityLevel(), entry.position(), entry.minX(),
                entry.minZ(), entry.maxX(), entry.maxZ(),
                entry.consumedCargoGoods(), entry.outputCargoGoods(),
                entry.discovery(), now, entry.manufacturerName());
            this.markers.put(entry.instanceId(), marker);
            if (hiddenMarkers.remove(entry.instanceId())) this.dirty = true;
            this.spatialIndex.upsert(entry.instanceId(), marker.minX(), marker.minZ(),
                marker.maxX(), marker.maxZ());
            if (!marker.equals(previous)) this.dirty = true;
        }
    }

    void flush() {
        if (!this.dirty) return;
        boolean saved = TradeMapMarkerFile.write(this.file, MAGIC, VERSION,
            "trade-point", output -> {
                output.writeInt(this.markers.size());
                for (TradeMapTradePointMarker marker : this.markers.values()) {
                    output.writeUTF(marker.instanceId());
                    output.writeUTF(marker.structureId().toString());
                    output.writeUTF(marker.displayName());
                    output.writeInt(marker.prosperityLevel());
                    output.writeLong(marker.position().asLong());
                    output.writeInt(marker.minX());
                    output.writeInt(marker.minZ());
                    output.writeInt(marker.maxX());
                    output.writeInt(marker.maxZ());
                    writeStrings(output, marker.consumedCargoGoods());
                    writeStrings(output, marker.outputCargoGoods());
                    output.writeUTF(marker.discovery().playerName());
                    output.writeLong(marker.discovery().discoveredAt());
                    output.writeLong(marker.lastVisitedAt());
                    output.writeUTF(marker.manufacturerName());
                    output.writeBoolean(hiddenMarkers.contains(marker.instanceId()));
                }
            });
        if (saved) this.dirty = false;
    }

    private void load() {
        TradeMapMarkerFile.read(this.file, MAGIC, VERSION, "trade-point", input -> {
            int count = Math.min(MAX_MARKERS, Math.max(0, input.readInt()));
            for (int index = 0; index < count; index++) {
                String instanceId = input.readUTF();
                ResourceLocation structureId = ResourceLocation.tryParse(input.readUTF());
                String displayName = input.readUTF();
                int prosperityLevel = input.readInt();
                BlockPos position = BlockPos.of(input.readLong());
                int minX = input.readInt();
                int minZ = input.readInt();
                int maxX = input.readInt();
                int maxZ = input.readInt();
                List<String> consumedCargoGoods = readStrings(input);
                List<String> outputCargoGoods = readStrings(input);
                TradeMapDiscoveryInfo discovery = new TradeMapDiscoveryInfo(
                    input.readUTF(), input.readLong());
                long lastVisitedAt = input.readLong();
                String manufacturerName = input.readUTF();
                boolean hidden = input.readBoolean();
                if (!instanceId.isBlank() && structureId != null) {
                    TradeMapTradePointMarker marker = new TradeMapTradePointMarker(
                        instanceId, structureId, displayName, prosperityLevel,
                        position, minX, minZ, maxX, maxZ,
                        consumedCargoGoods, outputCargoGoods,
                        discovery, lastVisitedAt, manufacturerName);
                    this.markers.put(instanceId, marker);
                    if (hidden) {
                        this.hiddenMarkers.add(instanceId);
                    } else {
                        this.spatialIndex.upsert(instanceId, marker.minX(), marker.minZ(),
                            marker.maxX(), marker.maxZ());
                    }
                }
            }
        });
    }

    private void hide(String id) {
        if (!markers.containsKey(id)) return;
        if (hiddenMarkers.add(id)) dirty = true;
        spatialIndex.remove(id);
    }

    private static void writeStrings(DataOutputStream output, List<String> values)
        throws IOException {
        output.writeInt(values.size());
        for (String value : values) output.writeUTF(value);
    }

    private static List<String> readStrings(DataInputStream input) throws IOException {
        int count = input.readInt();
        if (count < 0 || count > cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog.MAX_GOODS) {
            throw new java.io.IOException("Invalid goods count: " + count);
        }
        java.util.ArrayList<String> values = new java.util.ArrayList<>(count);
        for (int index = 0; index < count; index++) values.add(input.readUTF());
        return List.copyOf(values);
    }

}
