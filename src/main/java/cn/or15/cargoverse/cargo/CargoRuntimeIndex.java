package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class CargoRuntimeIndex {
    private final Map<Long, CargoRuntimeSavedData.Entry> byShipId = new LinkedHashMap<>();
    private final Map<UUID, Set<Long>> shipIdsByOwner = new LinkedHashMap<>();
    private final Map<Long, CargoRuntimeSavedData.Entry> scheduledAffixes = new LinkedHashMap<>();
    private final Map<Long, CargoRuntimeSavedData.Entry> invalid = new LinkedHashMap<>();
    private final Map<Long, CargoRuntimeSavedData.Entry> burning = new LinkedHashMap<>();
    private final Map<Long, CargoRuntimeSavedData.Entry> cleanupCandidates = new LinkedHashMap<>();
    private long scheduleVersion;

    CargoRuntimeSavedData.Entry find(long shipId) {
        return shipId <= 0L ? null : byShipId.get(shipId);
    }

    List<CargoRuntimeSavedData.Entry> ownedBy(UUID ownerId) {
        Set<Long> shipIds = shipIdsByOwner.get(ownerId);
        if (shipIds == null || shipIds.isEmpty()) return List.of();
        List<CargoRuntimeSavedData.Entry> result = new ArrayList<>(shipIds.size());
        for (long shipId : shipIds) {
            CargoRuntimeSavedData.Entry entry = byShipId.get(shipId);
            if (entry != null && Objects.equals(ownerId, entry.ownerId())) result.add(entry);
        }
        return List.copyOf(result);
    }

    List<CargoRuntimeSavedData.Entry> scheduledAffixes() {
        return new ArrayList<>(scheduledAffixes.values());
    }

    List<CargoRuntimeSavedData.Entry> invalid() {
        return new ArrayList<>(invalid.values());
    }

    List<CargoRuntimeSavedData.Entry> burning() {
        return new ArrayList<>(burning.values());
    }

    long scheduleVersion() {
        return scheduleVersion;
    }

    List<CargoRuntimeSavedData.Entry> pollCleanupCandidates(int budget) {
        int count = Math.min(Math.max(0, budget), cleanupCandidates.size());
        List<CargoRuntimeSavedData.Entry> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Map.Entry<Long, CargoRuntimeSavedData.Entry> first = cleanupCandidates.entrySet().iterator().next();
            cleanupCandidates.remove(first.getKey());
            cleanupCandidates.put(first.getKey(), first.getValue());
            result.add(first.getValue());
        }
        return List.copyOf(result);
    }

    void put(CargoRuntimeSavedData.Entry previous, CargoRuntimeSavedData.Entry current) {
        if (previous != null && previous.shipId() > 0L && previous.shipId() != current.shipId()) {
            removeOwner(previous.ownerId(), previous.shipId());
            byShipId.remove(previous.shipId(), previous);
            invalid.remove(previous.shipId(), previous);
            burning.remove(previous.shipId(), previous);
        }
        if (current.shipId() > 0L) {
            shipIdsByOwner.computeIfAbsent(current.ownerId(), ignored -> new LinkedHashSet<>()).add(current.shipId());
            byShipId.put(current.shipId(), current);
            updateConditional(invalid, current.shipId(), current, current.isInvalid());
            updateConditional(burning, current.shipId(), current, isBurning(current));
            updateConditional(cleanupCandidates, current.shipId(), current, !current.isActive());
        }
        updateAffixSchedule(previous, current);
    }

    void remove(CargoRuntimeSavedData.Entry entry) {
        if (entry == null || entry.shipId() <= 0L) return;
        removeOwner(entry.ownerId(), entry.shipId());
        byShipId.remove(entry.shipId(), entry);
        invalid.remove(entry.shipId(), entry);
        burning.remove(entry.shipId(), entry);
        cleanupCandidates.remove(entry.shipId(), entry);
        if (scheduledAffixes.remove(entry.shipId()) != null) scheduleVersion++;
    }

    private void removeOwner(UUID ownerId, long shipId) {
        Set<Long> shipIds = shipIdsByOwner.get(ownerId);
        if (shipIds == null) return;
        shipIds.remove(shipId);
        if (shipIds.isEmpty()) shipIdsByOwner.remove(ownerId);
    }

    private void updateAffixSchedule(CargoRuntimeSavedData.Entry previous, CargoRuntimeSavedData.Entry current) {
        boolean previousScheduled = isAffixScheduled(previous);
        boolean currentScheduled = isAffixScheduled(current);
        boolean identityChanged = previousScheduled != currentScheduled
            || (previousScheduled && currentScheduled && (previous.shipId() != current.shipId()
            || !Objects.equals(previous.cargoDefinitionId(), current.cargoDefinitionId())
            || !Objects.equals(previous.snapshot().affixIdsRaw(), current.snapshot().affixIdsRaw())));
        if (previousScheduled && (identityChanged || !currentScheduled)) scheduledAffixes.remove(previous.shipId());
        if (currentScheduled) scheduledAffixes.put(current.shipId(), current);
        if (identityChanged) scheduleVersion++;
    }

    private static boolean isAffixScheduled(CargoRuntimeSavedData.Entry entry) {
        return entry != null && entry.shipId() > 0L && entry.isActive() && !entry.snapshot().affixIdsRaw().isBlank();
    }

    private static boolean isBurning(CargoRuntimeSavedData.Entry entry) {
        if (entry == null || !entry.isActive() || entry.affixState() == null) return false;
        String key = "cargoverse:flammable";
        return entry.affixState().contains(key, Tag.TAG_COMPOUND)
            && entry.affixState().getCompound(key).getBoolean("burning");
    }

    private static void updateConditional(Map<Long, CargoRuntimeSavedData.Entry> target, long shipId,
                                          CargoRuntimeSavedData.Entry entry, boolean include) {
        if (include) target.put(shipId, entry);
        else target.remove(shipId);
    }
}
