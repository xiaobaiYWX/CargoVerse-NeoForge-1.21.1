package cn.or15.cargoverse.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerShippingStatsSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_shipping_stats";

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public static PlayerShippingStatsSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerShippingStatsSavedData::new, PlayerShippingStatsSavedData::load),
            DATA_NAME
        );
    }

    public static PlayerShippingStatsSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static PlayerShippingStatsSavedData load(CompoundTag tag) {
        PlayerShippingStatsSavedData data = new PlayerShippingStatsSavedData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = list.get(i);
            if (!(element instanceof CompoundTag entryTag)) {
                continue;
            }
            UUID playerId = entryTag.getUUID("PlayerId");
            data.entries.put(playerId, Entry.fromTag(entryTag));
        }
        return data;
    }

    public void recordSale(UUID playerId, int earnedAmount, double integrityRatio, double weight, long gameTime, long activeSinceTick, double integrityScoreStep) {
        if (playerId == null) {
            return;
        }
        Entry current = sync(this.entries.getOrDefault(playerId, Entry.EMPTY), true, gameTime, activeSinceTick);
        this.entries.put(playerId, current.add(earnedAmount, integrityRatio, weight, integrityScoreStep));
        setDirty();
    }

    public void reset(UUID playerId) {
        if (playerId == null) {
            return;
        }
        if (this.entries.remove(playerId) != null) {
            setDirty();
        }
    }

    Runnable compensationFor(UUID playerId) {
        boolean present = playerId != null && this.entries.containsKey(playerId);
        Entry previous = playerId == null ? Entry.EMPTY
            : this.entries.getOrDefault(playerId, Entry.EMPTY);
        return () -> {
            if (playerId == null) return;
            if (present) this.entries.put(playerId, previous);
            else this.entries.remove(playerId);
            setDirty();
        };
    }

    public Snapshot syncAndSnapshot(UUID playerId, long gameTime, long activeSinceTick) {
        if (playerId == null) {
            return Snapshot.EMPTY;
        }
        boolean active = activeSinceTick > 0L;
        Entry original = this.entries.getOrDefault(playerId, Entry.EMPTY);
        Entry entry = sync(original, active, gameTime, activeSinceTick);
        if (!entry.equals(original)) {
            this.entries.put(playerId, entry);
            setDirty();
        }
        return entry.snapshot();
    }

    private Entry sync(Entry entry, boolean active, long gameTime, long activeSinceTick) {
        long now = Math.max(0L, gameTime);
        long lastTick = entry.lastCarrierUpdateTick();
        if (!active) {
            return entry.withLastCarrierUpdateTick(now);
        }
        if (lastTick <= 0L) {
            lastTick = activeSinceTick > 0L ? Math.min(activeSinceTick, now) : now;
        }
        long delta = Math.max(0L, now - lastTick);
        return entry.withCarrierTicks(entry.carrierTicks() + delta, now);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Entry> mapEntry : this.entries.entrySet()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag entryTag = mapEntry.getValue().toTag();
            entryTag.putUUID("PlayerId", mapEntry.getKey());
            list.add(entryTag);
        }
        tag.put("Entries", list);
        return tag;
    }

    private record Entry(
        int shippingCount,
        int integrityCount,
        long earnedAmount,
        double integrityTotal,
        double integrityScore,
        double weightTotal,
        long carrierTicks,
        long lastCarrierUpdateTick
    ) {
        private static final Entry EMPTY = new Entry(0, 0, 0L, 0.0D, 0.0D, 0.0D, 0L, 0L);

        Entry add(int earnedAmount, double integrityRatio, double weight, double integrityScoreStep) {
            boolean hasIntegrity = integrityRatio >= 0.0D;
            double safeIntegrity = hasIntegrity ? Math.min(1.0D, integrityRatio) : 0.0D;
            double safeStep = Math.max(0.001D, Math.min(1.0D, integrityScoreStep));
            return new Entry(
                this.shippingCount + 1,
                this.integrityCount + (hasIntegrity ? 1 : 0),
                this.earnedAmount + Math.max(0, earnedAmount),
                this.integrityTotal + (hasIntegrity ? safeIntegrity : 0.0D),
                hasIntegrity ? this.integrityScore + safeStep * (safeIntegrity - this.integrityScore) : this.integrityScore,
                this.weightTotal + Math.max(0.0D, weight),
                this.carrierTicks,
                this.lastCarrierUpdateTick
            );
        }

        Entry withCarrierTicks(long carrierTicks, long lastCarrierUpdateTick) {
            return new Entry(
                this.shippingCount,
                this.integrityCount,
                this.earnedAmount,
                this.integrityTotal,
                this.integrityScore,
                this.weightTotal,
                Math.max(0L, carrierTicks),
                Math.max(0L, lastCarrierUpdateTick)
            );
        }

        Entry withLastCarrierUpdateTick(long lastCarrierUpdateTick) {
            return new Entry(
                this.shippingCount,
                this.integrityCount,
                this.earnedAmount,
                this.integrityTotal,
                this.integrityScore,
                this.weightTotal,
                this.carrierTicks,
                Math.max(0L, lastCarrierUpdateTick)
            );
        }

        Snapshot snapshot() {
            if (this.shippingCount <= 0) {
                return Snapshot.EMPTY;
            }
            return new Snapshot(
                this.shippingCount,
                this.earnedAmount,
                this.integrityCount <= 0 ? 0.0D : this.integrityTotal / this.integrityCount,
                this.integrityScore,
                this.weightTotal,
                this.carrierTicks
            );
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("ShippingCount", Math.max(0, this.shippingCount));
            tag.putInt("IntegrityCount", Math.max(0, this.integrityCount));
            tag.putLong("EarnedAmount", Math.max(0L, this.earnedAmount));
            tag.putDouble("IntegrityTotal", Math.max(0.0D, this.integrityTotal));
            tag.putDouble("IntegrityScore", Math.max(0.0D, Math.min(1.0D, this.integrityScore)));
            tag.putDouble("WeightTotal", Math.max(0.0D, this.weightTotal));
            tag.putLong("CarrierTicks", Math.max(0L, this.carrierTicks));
            tag.putLong("LastCarrierUpdateTick", Math.max(0L, this.lastCarrierUpdateTick));
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            long carrierTicks = tag.contains("CarrierTicks")
                ? Math.max(0L, tag.getLong("CarrierTicks"))
                : Math.max(0L, tag.getLong("TravelTicksTotal"));
            return new Entry(
                Math.max(0, tag.getInt("ShippingCount")),
                tag.contains("IntegrityCount")
                    ? Math.max(0, tag.getInt("IntegrityCount"))
                    : Math.max(0, tag.getInt("ShippingCount")),
                Math.max(0L, tag.getLong("EarnedAmount")),
                Math.max(0.0D, tag.getDouble("IntegrityTotal")),
                Math.max(0.0D, Math.min(1.0D, tag.getDouble("IntegrityScore"))),
                Math.max(0.0D, tag.getDouble("WeightTotal")),
                carrierTicks,
                Math.max(0L, tag.getLong("LastCarrierUpdateTick"))
            );
        }
    }

    public record Snapshot(
        int shippingCount,
        long earnedAmount,
        double averageIntegrityRatio,
        double integrityScore,
        double totalWeight,
        long carrierTicks
    ) {
        public static final Snapshot EMPTY = new Snapshot(0, 0L, 0.0D, 0.0D, 0.0D, 0L);
    }
}
