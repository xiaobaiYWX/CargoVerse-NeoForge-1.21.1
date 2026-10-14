package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import net.minecraft.core.BlockPos;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Local mirror of the server's shared beacon index for the current dimension. */
final class TradeMapNavigationMarkerStore {
    private static final int MAGIC = 0x43564E4D; // CVNM
    private static final int VERSION = 1;
    private static final int MAX_MARKERS = 100_000;

    private final Path file;
    private final Map<String, TradeMapNavigationMarker> markers =
        new LinkedHashMap<>();
    private final TradeMapMarkerSpatialIndex spatialIndex =
        new TradeMapMarkerSpatialIndex();
    private boolean dirty;
    private final TradeMapMarkerVisibility visibility = new TradeMapMarkerVisibility();

    TradeMapNavigationMarkerStore(Path directory) {
        this.file = directory.resolve("navigation_markers.cvmarks");
        load();
    }

    /** Complete learned catalogue; hiding only removes entries from markersInside(). */
    Collection<TradeMapNavigationMarker> markers() {
        return this.markers.values();
    }

    TradeMapNavigationMarker find(String id) { return markers.get(id); }

    List<TradeMapNavigationMarker> markersInside(double minX, double minZ,
                                                 double maxX, double maxZ) {
        return this.spatialIndex.idsInside(minX, minZ, maxX, maxZ).stream()
            .map(this.markers::get).filter(java.util.Objects::nonNull).toList();
    }

    void apply(Collection<TradeMapNavigationMarkersPacket.Entry> entries,
               Collection<String> removedMarkerIds, boolean fullSnapshot) {
        // Snapshots reconcile display, not previously learned navigation data.
        if (fullSnapshot) {
            for (String id : markers.keySet()) hide(id);
        }
        if (removedMarkerIds != null) {
            for (String markerId : removedMarkerIds) {
                if (markerId != null) hide(markerId);
            }
        }
        if (entries == null) return;
        for (TradeMapNavigationMarkersPacket.Entry entry : entries) {
            if (entry == null || entry.markerId().isBlank()
                || entry.displayName().isBlank()) continue;
            TradeMapNavigationMarker previous = this.markers.get(entry.markerId());
            if (previous == null && this.markers.size() >= MAX_MARKERS) break;
            TradeMapNavigationMarker marker = new TradeMapNavigationMarker(
                entry.markerId(), entry.displayName(), entry.position());
            this.markers.put(entry.markerId(), marker);
            if (visibility.show(entry.markerId())) this.dirty = true;
            this.spatialIndex.upsert(entry.markerId(), marker.position());
            if (!marker.equals(previous)) this.dirty = true;
        }
    }

    void flush() {
        if (!this.dirty) return;
        boolean saved = TradeMapMarkerFile.write(this.file, MAGIC, VERSION,
            "navigation", output -> {
                output.writeInt(this.markers.size());
                for (TradeMapNavigationMarker marker : this.markers.values()) {
                    output.writeUTF(marker.markerId());
                    output.writeUTF(marker.displayName());
                    output.writeLong(marker.position().asLong());
                }
                visibility.write(output);
            });
        if (saved) this.dirty = false;
    }

    private void load() {
        TradeMapMarkerFile.read(this.file, MAGIC, VERSION, "navigation", input -> {
            int count = Math.min(MAX_MARKERS, Math.max(0, input.readInt()));
            for (int index = 0; index < count; index++) {
                String markerId = input.readUTF();
                String displayName = input.readUTF();
                BlockPos position = BlockPos.of(input.readLong());
                if (!markerId.isBlank() && !displayName.isBlank()) {
                    TradeMapNavigationMarker marker = new TradeMapNavigationMarker(
                        markerId, displayName, position);
                    this.markers.put(markerId, marker);
                    this.spatialIndex.upsert(markerId, marker.position());
                }
            }
            visibility.read(input, MAX_MARKERS);
            for (String id : markers.keySet()) {
                if (!visibility.visible(id)) spatialIndex.remove(id);
            }
        });
    }

    private void hide(String id) {
        if (!markers.containsKey(id)) return;
        if (visibility.hide(id)) dirty = true;
        spatialIndex.remove(id);
    }
}
