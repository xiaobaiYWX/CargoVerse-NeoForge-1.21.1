package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persists per-container candidate legs and a cargo-unit-weighted rolling
 * history used exclusively by the player shipping-style radar chart.
 */
public final class PlayerShippingStyleSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_shipping_style";
    private static final int MAX_RECORDS_PER_PLAYER = 10_000;

    private final Map<Long, PendingLeg> pendingLegs = new LinkedHashMap<>();
    private final Map<UUID, List<LegRecord>> histories = new LinkedHashMap<>();

    public static PlayerShippingStyleSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerShippingStyleSavedData::new,
                PlayerShippingStyleSavedData::load), DATA_NAME);
    }

    public static PlayerShippingStyleSavedData load(CompoundTag tag,
                                                     HolderLookup.Provider registries) {
        PlayerShippingStyleSavedData data = new PlayerShippingStyleSavedData();
        ListTag pending = tag.getList("PendingLegs", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(pending.size(),
            SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(pending.get(index) instanceof CompoundTag row)) continue;
            PendingLeg leg = PendingLeg.fromTag(row);
            if (leg.containerId() > 0L && leg.ownerId() != null
                && !leg.originTradePointId().isBlank() && leg.units() > 0.0D) {
                data.pendingLegs.put(leg.containerId(), leg);
            }
        }
        ListTag players = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(players.size(),
            SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(players.get(index) instanceof CompoundTag row)
                || !row.hasUUID("PlayerId")) continue;
            ListTag records = row.getList("Records", Tag.TAG_COMPOUND);
            List<LegRecord> history = new ArrayList<>();
            int start = Math.max(0, records.size() - MAX_RECORDS_PER_PLAYER);
            for (int recordIndex = start; recordIndex < records.size();
                 recordIndex++) {
                if (!(records.get(recordIndex) instanceof CompoundTag recordTag)) {
                    continue;
                }
                LegRecord record = LegRecord.fromTag(recordTag);
                if (record.units() > 0.0D && !record.cargoGoodId().isBlank()) {
                    history.add(record);
                }
            }
            if (!history.isEmpty()) data.histories.put(row.getUUID("PlayerId"),
                history);
        }
        return data;
    }

    /**
     * Applies one successful cargo mutation. A different trade-point ID closes
     * the previous candidate leg using the pre-mutation cargo state; repeated
     * mutations at the same point only refresh the next departure snapshot.
     */
    public void recordPortMutation(ServerLevel level, UUID ownerId,
                                   String tradePointId,
                                   CargoContainerInstance before,
                                   CargoContainerInstance after) {
        if (level == null || ownerId == null || before == null || after == null
            || before.containerId() <= 0L
            || before.containerId() != after.containerId()) return;
        long containerId = before.containerId();
        String pointId = TradePointIds.normalize(tradePointId);
        if (pointId.isBlank()) return;
        if (!PlayerShippingProfileSavedData.get(level).isRegistered(ownerId)) {
            PendingLeg removed = pendingLegs.remove(containerId);
            if (removed != null) setDirty();
            return;
        }

        boolean changed = false;
        PendingLeg pending = pendingLegs.get(containerId);
        if (pending != null && !pending.ownerId().equals(ownerId)) {
            pendingLegs.remove(containerId);
            pending = null;
            changed = true;
        }
        if (pending != null
            && !pending.originTradePointId().equals(pointId)) {
            LegRecord completed = LegRecord.complete(pending, before, pointId,
                level.getGameTime());
            if (completed != null) {
                append(ownerId, completed);
            }
            pendingLegs.remove(containerId);
            changed = true;
        }

        if (after.hasCargo() && !after.load().isInvalid()) {
            pendingLegs.put(containerId, PendingLeg.capture(ownerId, pointId,
                after, level.getGameTime()));
            changed = true;
        } else if (pendingLegs.remove(containerId) != null) {
            changed = true;
        }
        if (changed) setDirty();
    }

    public PlayerShippingProfileRadarData radarData(UUID playerId,
                                                    PlayerProfileDefinition.RadarChart config) {
        if (playerId == null || config == null) {
            return PlayerShippingProfileRadarData.EMPTY;
        }
        List<LegRecord> history = histories.get(playerId);
        if (history == null || history.isEmpty()) {
            return PlayerShippingProfileRadarData.EMPTY;
        }
        double remaining = config.windowCargoUnits();
        double totalUnits = 0.0D;
        double loadTotal = 0.0D;
        double valueTotal = 0.0D;
        double reliabilityTotal = 0.0D;
        Map<String, Double> goodUnits = new LinkedHashMap<>();
        Map<String, Double> pointUnits = new LinkedHashMap<>();
        for (int index = history.size() - 1;
             index >= 0 && remaining > 0.0D; index--) {
            LegRecord record = history.get(index);
            double included = Math.min(remaining, record.units());
            if (included <= 0.0D) continue;
            remaining -= included;
            totalUnits += included;
            loadTotal += included * clamp(config.sizeFactor(record.sizeClass())
                * record.startLoadRatio());
            double value = Math.max(0.0D, record.unitValue());
            valueTotal += included * (value
                / (value + config.referenceUnitValue()));
            reliabilityTotal += included * record.reliabilityRatio();
            goodUnits.merge(record.cargoGoodId(), included, Double::sum);
            addEndpointWeights(pointUnits, record, included);
        }
        if (totalUnits + 1.0E-9D < config.minimumCargoUnits()) {
            return PlayerShippingProfileRadarData.EMPTY;
        }
        return new PlayerShippingProfileRadarData(true,
            loadTotal / totalUnits,
            valueTotal / totalUnits,
            normalizedDiversity(goodUnits, config.targetEffectiveGoods()),
            normalizedDiversity(pointUnits,
                config.targetEffectiveTradePoints()),
            reliabilityTotal / totalUnits);
    }

    /** Returns the lifetime-statistics event that the next mutation will close. */
    public CompletedLeg completedLeg(UUID ownerId, String tradePointId,
                                     CargoContainerInstance arrived) {
        if (ownerId == null || arrived == null) return null;
        PendingLeg pending = pendingLegs.get(arrived.containerId());
        String destination = TradePointIds.normalize(tradePointId);
        if (pending == null || !pending.ownerId().equals(ownerId)
            || pending.originTradePointId().equals(destination)
            || destination.isBlank() || !arrived.hasCargo()
            || !pending.cargoGoodId().equals(arrived.load().cargoGood())) {
            return null;
        }
        long departedUnits = Math.max(0L, Math.round(pending.units()));
        long arrivedUnits = Math.min(departedUnits,
            Math.max(0L, arrived.load().units()));
        if (departedUnits <= 0L || arrivedUnits <= 0L) return null;
        double arrivalIntegrity = safeIntegrity(arrived);
        double reliability = pending.startIntegrityRatio() <= 0.0D
            ? arrivalIntegrity : clamp(arrivalIntegrity
                / pending.startIntegrityRatio());
        double lostUnits = Math.max(0.0D, departedUnits - arrivedUnits)
            + arrivedUnits * (1.0D - reliability);
        return new CompletedLeg(pending.originTradePointId(), destination,
            pending.cargoClassId(), departedUnits, pending.unitMass(),
            lostUnits);
    }

    public void reset(UUID playerId) {
        if (playerId == null) return;
        boolean changed = histories.remove(playerId) != null;
        changed |= pendingLegs.entrySet().removeIf(entry ->
            entry.getValue().ownerId().equals(playerId));
        if (changed) setDirty();
    }

    /**
     * Drops only the unfinished voyage candidate tied to a discarded
     * container. Completed legs remain part of the player's historical style.
     */
    public void discardPendingLeg(UUID ownerId, long containerId) {
        if (ownerId == null || containerId <= 0L) return;
        PendingLeg pending = pendingLegs.get(containerId);
        if (pending != null && ownerId.equals(pending.ownerId())) {
            pendingLegs.remove(containerId);
            setDirty();
        }
    }

    Runnable compensationFor(UUID playerId, long containerId) {
        List<LegRecord> oldHistory = playerId == null ? null
            : histories.get(playerId);
        List<LegRecord> historyCopy = oldHistory == null ? null
            : List.copyOf(oldHistory);
        boolean hadPending = pendingLegs.containsKey(containerId);
        PendingLeg oldPending = pendingLegs.get(containerId);
        return () -> {
            if (playerId != null) {
                if (historyCopy == null) histories.remove(playerId);
                else histories.put(playerId, new ArrayList<>(historyCopy));
            }
            if (hadPending) pendingLegs.put(containerId, oldPending);
            else pendingLegs.remove(containerId);
            setDirty();
        };
    }

    @Override
    public CompoundTag save(CompoundTag tag,
                            HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag pending = new ListTag();
        for (PendingLeg leg : pendingLegs.values()) {
            if (pending.size() >= SavedDataLimits.MAX_ENTRIES) break;
            pending.add(leg.toTag());
        }
        tag.put("PendingLegs", pending);
        ListTag players = new ListTag();
        for (Map.Entry<UUID, List<LegRecord>> entry : histories.entrySet()) {
            if (players.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = new CompoundTag();
            row.putUUID("PlayerId", entry.getKey());
            ListTag records = new ListTag();
            int start = Math.max(0,
                entry.getValue().size() - MAX_RECORDS_PER_PLAYER);
            for (int index = start; index < entry.getValue().size(); index++) {
                records.add(entry.getValue().get(index).toTag());
            }
            row.put("Records", records);
            players.add(row);
        }
        tag.put("Players", players);
        return tag;
    }

    private void append(UUID playerId, LegRecord record) {
        List<LegRecord> history = histories.computeIfAbsent(playerId,
            ignored -> new ArrayList<>());
        history.add(record);
        if (history.size() > MAX_RECORDS_PER_PLAYER) {
            history.subList(0,
                history.size() - MAX_RECORDS_PER_PLAYER).clear();
        }
    }

    private static void addEndpointWeights(Map<String, Double> pointUnits,
                                           LegRecord record,
                                           double includedUnits) {
        String origin = TradePointIds.normalize(record.originTradePointId());
        String destination = TradePointIds.normalize(
            record.destinationTradePointId());
        if (origin.isBlank() && destination.isBlank()) return;
        if (origin.isBlank()) pointUnits.merge(destination, includedUnits,
            Double::sum);
        else if (destination.isBlank() || origin.equals(destination)) {
            pointUnits.merge(origin, includedUnits, Double::sum);
        } else {
            pointUnits.merge(origin, includedUnits * 0.5D, Double::sum);
            pointUnits.merge(destination, includedUnits * 0.5D, Double::sum);
        }
    }

    private static double normalizedDiversity(Map<String, Double> amounts,
                                              double targetEffectiveCount) {
        double total = amounts.values().stream().mapToDouble(value ->
            Math.max(0.0D, value)).sum();
        if (total <= 0.0D) return 0.0D;
        double sumSquares = 0.0D;
        for (double amount : amounts.values()) {
            double share = Math.max(0.0D, amount) / total;
            sumSquares += share * share;
        }
        if (sumSquares <= 0.0D) return 0.0D;
        double effectiveCount = 1.0D / sumSquares;
        return clamp((effectiveCount - 1.0D)
            / (targetEffectiveCount - 1.0D));
    }

    private static double safeIntegrity(CargoContainerInstance instance) {
        if (instance == null || !instance.hasCargo()) return 1.0D;
        double ratio = instance.load().integrityRatio();
        return ratio < 0.0D ? 1.0D : clamp(ratio);
    }

    private static double clamp(double value) {
        return Double.isFinite(value)
            ? Math.max(0.0D, Math.min(1.0D, value)) : 0.0D;
    }

    private record PendingLeg(long containerId, UUID ownerId,
                              String originTradePointId, String sizeClass,
                              String cargoGoodId, String cargoClassId,
                              double units,
                              int unitValue, double unitMass,
                              double startLoadRatio,
                              double startIntegrityRatio,
                              long startedGameTime) {
        static PendingLeg capture(UUID ownerId, String pointId,
                                  CargoContainerInstance instance,
                                  long gameTime) {
            int units = instance.hasCargo() ? instance.load().units() : 0;
            int capacity = instance.hasCargo()
                ? instance.container().capacityFor(instance.load().goodId()) : 0;
            return new PendingLeg(instance.containerId(), ownerId,
                TradePointIds.normalize(pointId), instance.container().sizeClass(),
                instance.hasCargo() ? instance.load().cargoGood() : "",
                instance.hasCargo()
                    ? instance.load().good().cargoClass().id()
                    : CargoClass.NONE.id(),
                units, instance.hasCargo()
                    ? instance.load().good().baseValuePerUnit() : 0,
                instance.hasCargo()
                    ? instance.load().good().unitMass() : 0.0D,
                capacity <= 0 ? 0.0D : clamp(units / (double) capacity),
                safeIntegrity(instance), Math.max(0L, gameTime));
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("ContainerId", containerId);
            tag.putUUID("OwnerId", ownerId);
            tag.putString("OriginTradePointId", originTradePointId);
            tag.putString("SizeClass", sizeClass);
            tag.putString("CargoGoodId", cargoGoodId);
            tag.putString("CargoClass", cargoClassId);
            tag.putDouble("Units", units);
            tag.putInt("UnitValue", unitValue);
            tag.putDouble("UnitMass", unitMass);
            tag.putDouble("StartLoadRatio", startLoadRatio);
            tag.putDouble("StartIntegrityRatio", startIntegrityRatio);
            tag.putLong("StartedGameTime", startedGameTime);
            return tag;
        }

        static PendingLeg fromTag(CompoundTag tag) {
            return new PendingLeg(Math.max(0L, tag.getLong("ContainerId")),
                tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null,
                TradePointIds.normalize(tag.getString("OriginTradePointId")),
                tag.getString("SizeClass"), tag.getString("CargoGoodId"),
                CargoClass.from(tag.getString("CargoClass")).id(),
                Math.max(0.0D, tag.getDouble("Units")),
                Math.max(0, tag.getInt("UnitValue")),
                Math.max(0.0D, tag.getDouble("UnitMass")),
                clamp(tag.getDouble("StartLoadRatio")),
                clamp(tag.getDouble("StartIntegrityRatio")),
                Math.max(0L, tag.getLong("StartedGameTime")));
        }
    }

    private record LegRecord(String originTradePointId,
                             String destinationTradePointId,
                             String sizeClass, String cargoGoodId,
                             double units, int unitValue,
                             double startLoadRatio,
                             double reliabilityRatio,
                             long completedGameTime) {
        static LegRecord complete(PendingLeg pending,
                                  CargoContainerInstance arrived,
                                  String destination, long gameTime) {
            if (pending == null || arrived == null || !arrived.hasCargo()
                || !pending.cargoGoodId().equals(arrived.load().cargoGood())) {
                return null;
            }
            double units = Math.min(pending.units(), arrived.load().units());
            if (units <= 0.0D) return null;
            double arrivalIntegrity = safeIntegrity(arrived);
            double reliability = pending.startIntegrityRatio() <= 0.0D
                ? arrivalIntegrity : clamp(arrivalIntegrity
                    / pending.startIntegrityRatio());
            return new LegRecord(pending.originTradePointId(),
                TradePointIds.normalize(destination), pending.sizeClass(),
                pending.cargoGoodId(), units, pending.unitValue(),
                pending.startLoadRatio(), reliability,
                Math.max(0L, gameTime));
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("OriginTradePointId", originTradePointId);
            tag.putString("DestinationTradePointId", destinationTradePointId);
            tag.putString("SizeClass", sizeClass);
            tag.putString("CargoGoodId", cargoGoodId);
            tag.putDouble("Units", units);
            tag.putInt("UnitValue", unitValue);
            tag.putDouble("StartLoadRatio", startLoadRatio);
            tag.putDouble("ReliabilityRatio", reliabilityRatio);
            tag.putLong("CompletedGameTime", completedGameTime);
            return tag;
        }

        static LegRecord fromTag(CompoundTag tag) {
            return new LegRecord(
                TradePointIds.normalize(tag.getString("OriginTradePointId")),
                TradePointIds.normalize(tag.getString(
                    "DestinationTradePointId")), tag.getString("SizeClass"),
                tag.getString("CargoGoodId"),
                Math.max(0.0D, tag.getDouble("Units")),
                Math.max(0, tag.getInt("UnitValue")),
                clamp(tag.getDouble("StartLoadRatio")),
                clamp(tag.getDouble("ReliabilityRatio")),
                Math.max(0L, tag.getLong("CompletedGameTime")));
        }
    }

    public record CompletedLeg(String originTradePointId,
                               String destinationTradePointId,
                               String cargoClassId, long carriedUnits,
                               double unitMass,
                               double lostUnits) {
    }
}
