package cn.or15.vstrade.cargo;

import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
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
        if (runtime.snapshotSchemaVersion() < CargoInstanceSnapshot.CURRENT_VERSION) {
            migrateLegacySnapshots();
        }
    }

    public static CargoInstanceRepository get(ServerLevel level) {
        if (level == null) throw new IllegalArgumentException("level");
        return new CargoInstanceRepository(level);
    }

    public CargoInstance findByShipId(long shipId) {
        CargoRuntimeSavedData.Entry runtimeEntry = runtime.findByShipId(shipId);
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

    public List<CargoInstance> all() {
        List<CargoInstance> result = new ArrayList<>();
        for (CargoRuntimeSavedData.Entry entry : runtime.allEntries()) {
            result.add(new CargoInstance(entry.shipId(), entry, physical == null ? null : physical.get(entry.shipId())));
        }
        return List.copyOf(result);
    }

    public List<CargoInstance> scheduledAffixes() { return join(runtime.scheduledAffixEntries()); }
    public List<CargoInstance> invalid() { return join(runtime.invalidEntries()); }
    public List<CargoInstance> burning() { return join(runtime.burningEntries()); }
    public long affixScheduleVersion() { return runtime.affixScheduleVersion(); }
    public int countActive(UUID ownerId, String definitionId) { return runtime.countActiveByCargoDefinition(ownerId, definitionId); }
    public void saveRuntime(CargoRuntimeSavedData.Entry entry) { runtime.putEntry(entry); }
    public void clearOwned(UUID ownerId, long shipId) { runtime.clearByShipId(ownerId, shipId); }
    public void clearPhysical(long shipId) { if (physical != null) physical.clear(shipId); }
    public void queuePhysicalRemoval(long shipId) { if (physical != null) physical.queueRemoval(shipId); }
    public void updatePurchasePrice(long shipId, String currencyId, int price) {
        if (physical != null) physical.updatePurchasePrice(shipId, currencyId, price);
    }
    public void updatePhysicalRuntimeState(long shipId, String affixIdsRaw, String status, String invalidReason) {
        if (physical != null) physical.updateRuntimeState(shipId, affixIdsRaw, status, invalidReason);
    }

    private List<CargoInstance> join(List<CargoRuntimeSavedData.Entry> entries) {
        List<CargoInstance> result = new ArrayList<>(entries.size());
        for (CargoRuntimeSavedData.Entry entry : entries) {
            result.add(new CargoInstance(entry.shipId(), entry, physical == null ? null : physical.get(entry.shipId())));
        }
        return result;
    }

    private void migrateLegacySnapshots() {
        for (CargoRuntimeSavedData.Entry entry : runtime.allEntries()) {
            CargoInstanceSnapshot snapshot = entry.snapshot();
            if (snapshot != null && !snapshot.requiresMigration()) continue;
            CargoBoxSavedData.CargoBoxEntry metadata = physical == null ? null : physical.get(entry.shipId());
            String definitionId = firstNonBlank(entry.cargoDefinitionId(), metadata == null ? "" : metadata.presetId());
            CargoDefinition definition = definitionId.isBlank() ? null : CargoDefinitionReloadListener.INSTANCE.get(definitionId);
            String cargoType = CargoType.normalize(metadata == null
                ? definition == null ? CargoType.NONE.id() : definition.cargoType()
                : metadata.cargoType());
            String purchaseCurrency = metadata == null ? "" : metadata.purchaseCurrencyId();
            int purchasePrice = metadata == null ? 0 : metadata.purchasePrice();
            CargoInstanceSnapshot migrated;
            if (definition != null) {
                double mass = snapshot == null || snapshot.mass() <= 0.0D
                    ? definition.variant(cargoType).mass()
                    : snapshot.mass();
                migrated = CargoInstanceSnapshot.capture(definition, cargoType, mass, purchaseCurrency, purchasePrice);
            } else {
                migrated = new CargoInstanceSnapshot(
                    CargoInstanceSnapshot.CURRENT_VERSION,
                    firstNonBlank(entry.spawnedCargoName(), definitionId), "",
                    metadata == null ? "" : metadata.templateId(), cargoType,
                    entry.cargoLevel(), 0, purchasePrice, 0, 0, 0, purchaseCurrency, 1,
                    entry.maxIntegrity(), snapshot == null ? 0.0D : snapshot.mass(),
                    entry.affixIdsRaw(), "[]", purchaseCurrency, purchasePrice
                );
            }
            runtime.putEntry(entry.withSnapshot(migrated));
        }
        runtime.markSnapshotSchemaVersion(CargoInstanceSnapshot.CURRENT_VERSION);
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second == null ? "" : second;
    }

    public record CargoInstance(long shipId, CargoRuntimeSavedData.Entry runtime, CargoBoxSavedData.CargoBoxEntry physical) {
        public CargoInstanceSnapshot snapshot() {
            return runtime == null || runtime.snapshot() == null ? CargoInstanceSnapshot.EMPTY : runtime.snapshot();
        }

        public boolean complete() { return runtime != null && physical != null; }
    }
}
