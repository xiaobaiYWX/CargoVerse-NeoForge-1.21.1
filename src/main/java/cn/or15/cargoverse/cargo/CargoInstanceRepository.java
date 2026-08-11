package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The single server-side access point for cargo instances.
 * Business systems must not independently join runtime and physical SavedData.
 */
public final class CargoInstanceRepository {
    private final ServerLevel level;
    private final CargoRuntimeSavedData runtime;
    private final CargoBoxSavedData physical;

    private CargoInstanceRepository(ServerLevel level) {
        this.level = level;
        this.runtime = CargoRuntimeSavedData.get(level);
        this.physical = CargoBoxSavedData.get(level);
    }

    public static CargoInstanceRepository get(ServerLevel level) {
        if (level == null) throw new IllegalArgumentException("level");
        return new CargoInstanceRepository(level);
    }

    public static void tickSpatialIndexes(MinecraftServer server) {
        if (server == null) return;
        CargoSpatialIndex.tick(server, CargoBoxSavedData.get(server.overworld()));
    }

    public CargoInstance findByShipId(long shipId) {
        CargoRuntimeSavedData.Entry runtimeEntry = runtime.findByShipId(shipId);
        if (runtimeEntry != null) CargoRuntimeLocationIndex.record(level, shipId);
        CargoBoxSavedData.CargoBoxEntry physicalEntry = physical == null ? null : physical.get(shipId);
        return runtimeEntry == null && physicalEntry == null ? null : new CargoInstance(shipId, runtimeEntry, physicalEntry);
    }

    public CargoInstance findOwnedByShipId(UUID ownerId, long shipId) {
        CargoRuntimeSavedData.Entry entry = runtime.findByShipId(ownerId, shipId);
        return entry == null ? null : new CargoInstance(shipId, entry, physical == null ? null : physical.get(shipId));
    }

    public CargoInstance findAt(BlockPos pos) {
        if (pos == null || physical == null) return null;
        Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> found = CargoPhysicsAdapters.current().findCargoBoxAt(level, physical, pos);
        return found == null ? null : findByShipId(found.getKey());
    }

    public List<CargoSpatialIndex.IndexedCargo> queryPhysicalBounds(double minX, double minY, double minZ,
                                                                    double maxX, double maxY, double maxZ) {
        return physical == null
            ? List.of()
            : CargoSpatialIndex.query(level, physical, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public List<CargoInstance> ownedBy(UUID ownerId) {
        return join(runtime.entriesOwnedBy(ownerId));
    }

    public List<CargoInstance> scheduledAffixes() { return join(runtime.scheduledAffixEntries()); }
    public List<CargoInstance> invalid() { return join(runtime.invalidEntries()); }
    public List<CargoInstance> burning() { return join(runtime.burningEntries()); }
    public List<CargoInstance> cleanupCandidates(int budget) { return join(runtime.cleanupCandidates(budget)); }
    public long affixScheduleVersion() { return runtime.affixScheduleVersion(); }
    public int countActive(UUID ownerId, String definitionId) { return runtime.countActiveByCargoDefinition(ownerId, definitionId); }
    public void saveRuntime(CargoRuntimeSavedData.Entry entry) {
        runtime.putEntry(entry);
        if (entry != null && entry.shipId() > 0L) CargoRuntimeLocationIndex.record(level, entry.shipId());
    }
    public void clearOwned(UUID ownerId, long shipId) {
        runtime.clearByShipId(ownerId, shipId);
        CargoRuntimeLocationIndex.forget(level, shipId);
    }
    public void queuePhysicalRemoval(long shipId) {
        if (physical != null) physical.queueRemoval(shipId, level.dimension().location().toString());
    }
    public List<CargoBoxSavedData.PendingRemoval> pollPendingPhysicalRemovals(int budget) {
        return physical == null ? List.of() : physical.pollPendingRemovals(budget);
    }
    public boolean hasPhysical(long shipId) { return physical != null && physical.get(shipId) != null; }
    public boolean hasRuntime(long shipId) { return runtime.findByShipId(shipId) != null; }
    public int cleanupRuntimeOrphans(long gameTime, long retentionTicks, int budget) {
        return runtime.cleanupOrphans(id -> physical != null && physical.get(id) != null,
            gameTime, retentionTicks, budget);
    }
    public int cleanupPhysicalOrphans(java.util.function.LongPredicate runtimeExists,
                                      long gameTime, long retentionTicks, int budget) {
        if (physical == null) return 0;
        List<Long> removed = physical.cleanupOrphans(runtimeExists, gameTime, retentionTicks, budget);
        removed.forEach(id -> CargoSpatialIndex.remove(this.level, id));
        return removed.size();
    }

    public long createPhysical(CargoBoxSavedData.CargoBoxEntry entry) {
        if (physical == null || entry == null) return -1L;
        long id = physical.allocateId();
        physical.put(id, entry);
        CargoSpatialIndex.upsert(level, id, entry);
        return id;
    }

    public void savePhysical(long shipId, CargoBoxSavedData.CargoBoxEntry entry) {
        if (physical != null && shipId > 0L && entry != null) {
            physical.put(shipId, entry);
            CargoSpatialIndex.upsert(level, shipId, entry);
        }
    }

    public void clearPhysical(long shipId) {
        if (physical != null && shipId > 0L) {
            physical.clear(shipId);
            CargoSpatialIndex.remove(this.level, shipId);
        }
    }

    private List<CargoInstance> join(List<CargoRuntimeSavedData.Entry> entries) {
        List<CargoInstance> result = new ArrayList<>(entries.size());
        for (CargoRuntimeSavedData.Entry entry : entries) {
            result.add(new CargoInstance(entry.shipId(), entry, physical == null ? null : physical.get(entry.shipId())));
        }
        return result;
    }

    public record CargoInstance(long shipId, CargoRuntimeSavedData.Entry runtime, CargoBoxSavedData.CargoBoxEntry physical) {
        public CargoInstanceSnapshot snapshot() {
            return runtime == null || runtime.snapshot() == null ? CargoInstanceSnapshot.EMPTY : runtime.snapshot();
        }
    }
}
