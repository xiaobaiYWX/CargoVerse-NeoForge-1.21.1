package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.ryanhcode.sable.sublevel.SubLevel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class FreightMagnetIndex {
    private static final Map<Level, Set<BlockPos>> LEVELS = new WeakHashMap<>();

    private FreightMagnetIndex() {
    }

    static void register(Level level, BlockPos pos) {
        LEVELS.computeIfAbsent(level, ignored -> new HashSet<>()).add(pos.immutable());
    }

    static void unregister(Level level, BlockPos pos) {
        Set<BlockPos> positions = LEVELS.get(level);
        if (positions != null) positions.remove(pos);
    }

    static List<FreightMagnetBlockEntity> all(ServerLevel level) {
        Set<BlockPos> positions = LEVELS.computeIfAbsent(level, ignored -> new HashSet<>());
        List<FreightMagnetBlockEntity> result = new ArrayList<>();
        positions.removeIf(pos -> {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof FreightMagnetBlockEntity magnet) {
                result.add(magnet);
                return false;
            }
            return true;
        });
        return result;
    }

    static void clearReferencesTo(ServerLevel level, BlockPos removed) {
        for (FreightMagnetBlockEntity magnet : all(level)) {
            if (!magnet.getBlockPos().equals(removed)) magnet.clearReferenceTo(removed);
        }
    }

    static boolean hasDockBetween(ServerLevel level,
                                  FreightMagnetBlockEntity first,
                                  FreightMagnetBlockEntity second) {
        SubLevel firstSubLevel = first.getSubLevel();
        SubLevel secondSubLevel = second.getSubLevel();
        if (firstSubLevel == null || secondSubLevel == null
            || FreightMagnetBlockEntity.sameSubLevel(firstSubLevel, secondSubLevel)) {
            return false;
        }

        for (FreightMagnetBlockEntity magnet : all(level)) {
            if (!magnet.hasPhysicalConnection()) continue;
            FreightMagnetBlockEntity other = magnet.getConnectedOther();
            if (other == null) continue;
            SubLevel magnetSubLevel = magnet.getSubLevel();
            SubLevel otherSubLevel = other.getSubLevel();
            if ((FreightMagnetBlockEntity.sameSubLevel(magnetSubLevel, firstSubLevel)
                && FreightMagnetBlockEntity.sameSubLevel(otherSubLevel, secondSubLevel))
                || (FreightMagnetBlockEntity.sameSubLevel(magnetSubLevel, secondSubLevel)
                && FreightMagnetBlockEntity.sameSubLevel(otherSubLevel, firstSubLevel))) {
                return true;
            }
        }
        return false;
    }
}
