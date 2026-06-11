package cn.or15.vstrade.connector;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CargoConnectorRegistry {
    private static final ConcurrentHashMap<ResourceKey<Level>, Set<BlockPos>> POSITIONS = new ConcurrentHashMap<>();

    private CargoConnectorRegistry() {
    }

    public static void add(ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == null || pos == null) {
            return;
        }
        POSITIONS.computeIfAbsent(dimension, ignored -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
        ConnectorLevelRegistry.markDirty(dimension);
    }

    public static void remove(ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == null || pos == null) {
            return;
        }
        Set<BlockPos> set = POSITIONS.get(dimension);
        if (set == null) {
            return;
        }
        set.remove(pos);
        if (set.isEmpty()) {
            POSITIONS.remove(dimension);
        }
        ConnectorLevelRegistry.markDirty(dimension);
    }

    public static Set<BlockPos> get(ResourceKey<Level> dimension) {
        Set<BlockPos> set = POSITIONS.get(dimension);
        return set == null ? Collections.emptySet() : Set.copyOf(set);
    }
}
