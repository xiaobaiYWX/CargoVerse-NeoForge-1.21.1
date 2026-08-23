package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/** Client-local discovered trade-point index, separate from generic structures. */
final class TradeMapTradePointMarkerStore {
    private static final int MAGIC = 0x43565450; // CVTP
    private static final int VERSION = 3;
    private static final int MAX_MARKERS = 100_000;

    private final Path file;
    private final Map<String, TradeMapTradePointMarker> markers =
        new LinkedHashMap<>();
    private final TradeMapMarkerSpatialIndex spatialIndex =
        new TradeMapMarkerSpatialIndex();
    private boolean dirty;

    TradeMapTradePointMarkerStore(Path directory) {
        this.file = directory.resolve("trade_point_markers.cvmarks");
        load();
    }

    Collection<TradeMapTradePointMarker> markers() {
        return this.markers.values();
    }

    List<TradeMapTradePointMarker> markersInside(double minX, double minZ,
                                                 double maxX, double maxZ) {
        return this.spatialIndex.idsInside(minX, minZ, maxX, maxZ).stream()
            .map(this.markers::get).filter(java.util.Objects::nonNull).toList();
    }

    void putAll(Collection<TradeMapTradePointMarkersPacket.Entry> entries) {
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
                previous == null ? List.of() : previous.consumedCargoTypes(),
                previous == null ? List.of() : previous.outputCargoTypes(),
                previous != null && previous.catalogKnown(),
                entry.discovery(), now);
            this.markers.put(entry.instanceId(), marker);
            this.spatialIndex.upsert(entry.instanceId(), marker.minX(), marker.minZ(),
                marker.maxX(), marker.maxZ());
            if (!marker.equals(previous)) this.dirty = true;
        }
    }

    void updateTerminalData(BlockPos terminalPos, int level,
                            List<String> consumedCargoTypes,
                            List<String> outputCargoTypes) {
        if (terminalPos == null) return;
        List<String> consumed = sanitizeCargoTypes(consumedCargoTypes);
        List<String> output = sanitizeCargoTypes(outputCargoTypes);
        for (Map.Entry<String, TradeMapTradePointMarker> row : this.markers.entrySet()) {
            TradeMapTradePointMarker marker = row.getValue();
            if (!containsTerminal(marker, terminalPos)) continue;
            TradeMapTradePointMarker updated = marker.withTerminalData(
                level, consumed, output);
            if (!updated.equals(marker)) {
                row.setValue(updated);
                this.dirty = true;
            }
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
                    writeStrings(output, marker.consumedCargoTypes());
                    writeStrings(output, marker.outputCargoTypes());
                    output.writeBoolean(marker.catalogKnown());
                    output.writeUTF(marker.discovery().playerName());
                    output.writeLong(marker.discovery().discoveredAt());
                    output.writeLong(marker.lastVisitedAt());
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
                List<String> consumedCargoTypes = readStrings(input);
                List<String> outputCargoTypes = readStrings(input);
                boolean catalogKnown = input.readBoolean();
                TradeMapDiscoveryInfo discovery = new TradeMapDiscoveryInfo(
                    input.readUTF(), input.readLong());
                long lastVisitedAt = input.readLong();
                if (!instanceId.isBlank() && structureId != null) {
                    TradeMapTradePointMarker marker = new TradeMapTradePointMarker(
                        instanceId, structureId, displayName, prosperityLevel,
                        position, minX, minZ, maxX, maxZ,
                        consumedCargoTypes, outputCargoTypes,
                        catalogKnown, discovery, lastVisitedAt);
                    this.markers.put(instanceId, marker);
                    this.spatialIndex.upsert(instanceId, marker.minX(), marker.minZ(),
                        marker.maxX(), marker.maxZ());
                }
            }
        });
    }

    private static void writeStrings(DataOutputStream output, List<String> values)
        throws IOException {
        output.writeInt(values.size());
        for (String value : values) output.writeUTF(value);
    }

    private static List<String> readStrings(DataInputStream input) throws IOException {
        int count = Math.min(32, Math.max(0, input.readInt()));
        java.util.ArrayList<String> values = new java.util.ArrayList<>(count);
        for (int index = 0; index < count; index++) values.add(input.readUTF());
        return List.copyOf(values);
    }

    private static List<String> sanitizeCargoTypes(List<String> values) {
        if (values == null) return List.of();
        return values.stream().map(CargoType::normalize)
            .filter(type -> !CargoType.NONE.id().equals(type))
            .distinct().sorted().limit(32).toList();
    }

    private static boolean containsTerminal(TradeMapTradePointMarker marker,
                                            BlockPos terminalPos) {
        return terminalPos.equals(marker.position())
            || (terminalPos.getX() >= marker.minX()
                && terminalPos.getX() <= marker.maxX()
                && terminalPos.getZ() >= marker.minZ()
                && terminalPos.getZ() <= marker.maxZ());
    }
}
