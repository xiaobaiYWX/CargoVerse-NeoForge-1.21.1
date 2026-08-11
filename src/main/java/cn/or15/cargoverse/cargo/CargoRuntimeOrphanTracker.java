package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

final class CargoRuntimeOrphanTracker {
    private final Map<String, Long> orphanedSince = new LinkedHashMap<>();
    private final LinkedHashSet<String> scanQueue = new LinkedHashSet<>();

    void track(String entryKey) {
        if (entryKey != null && !entryKey.isBlank()) scanQueue.add(entryKey);
    }

    boolean clearOrphanMark(String entryKey) {
        return orphanedSince.remove(entryKey) != null;
    }

    Long orphanedSince(String entryKey) {
        return orphanedSince.get(entryKey);
    }

    void markOrphaned(String entryKey, long gameTime) {
        orphanedSince.put(entryKey, Math.max(0L, gameTime));
    }

    void remove(String entryKey) {
        orphanedSince.remove(entryKey);
        scanQueue.remove(entryKey);
    }

    List<String> poll(int budget) {
        int count = Math.min(Math.max(0, budget), scanQueue.size());
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String first = scanQueue.getFirst();
            scanQueue.remove(first);
            scanQueue.add(first);
            result.add(first);
        }
        return result;
    }

    void load(ListTag rows, Predicate<String> entryExists) {
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ORPHANS); i++) {
            Tag element = rows.get(i);
            if (!(element instanceof CompoundTag row)) continue;
            String entryKey = safe(row.getString("EntryKey"));
            if (!entryKey.isBlank() && entryExists.test(entryKey)) {
                orphanedSince.put(entryKey, Math.max(0L, row.getLong("SinceGameTime")));
            }
        }
    }

    ListTag save() {
        ListTag rows = new ListTag();
        for (Map.Entry<String, Long> entry : orphanedSince.entrySet()) {
            if (rows.size() >= SavedDataLimits.MAX_ORPHANS) break;
            CompoundTag row = new CompoundTag();
            row.putString("EntryKey", entry.getKey());
            row.putLong("SinceGameTime", Math.max(0L, entry.getValue()));
            rows.add(row);
        }
        return rows;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
