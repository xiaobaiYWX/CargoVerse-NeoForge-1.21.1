package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.FreightElectromagnetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class FreightMagnetGroupController {
    private FreightMagnetGroupController() {
    }

    static void handleRedstoneSignalChange(FreightMagnetBlockEntity source) {
        if (!source.isElectromagnet() || source.getLevel() == null) return;
        List<FreightMagnetBlockEntity> group = adjacentGroup(source);
        boolean powered = group.stream().anyMatch(magnet -> source.getLevel().hasNeighborSignal(magnet.getBlockPos()));
        boolean wasPowered = group.stream().anyMatch(FreightMagnetBlockEntity::redstonePowered);
        for (FreightMagnetBlockEntity magnet : group) magnet.setRedstonePowered(powered);
        if (!powered || wasPowered) return;
        boolean connected = group.stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection)
            || group.stream().anyMatch(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.CONNECTED);
        clearDock(group);
        if (connected) {
            setState(group, FreightElectromagnetBlock.MagnetState.OFF);
        } else {
            for (FreightMagnetBlockEntity magnet : group) magnet.resetSearchTicks();
            setState(group, FreightElectromagnetBlock.MagnetState.SEARCHING);
        }
    }

    static void synchronize(FreightMagnetBlockEntity source) {
        List<FreightMagnetBlockEntity> group = adjacentGroup(source);
        if (group.size() <= 1) return;
        if (group.stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection)) {
            setState(group, FreightElectromagnetBlock.MagnetState.CONNECTED);
            return;
        }
        int sharedTicks = group.stream()
            .filter(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.SEARCHING)
            .mapToInt(FreightMagnetBlockEntity::searchTicksRemaining).max().orElse(0);
        if (sharedTicks > 0) {
            for (FreightMagnetBlockEntity magnet : group) {
                if (magnet.getMagnetState() != FreightElectromagnetBlock.MagnetState.SEARCHING) {
                    magnet.setSearchTicksRemaining(sharedTicks);
                    magnet.setMagnetState(FreightElectromagnetBlock.MagnetState.SEARCHING);
                }
            }
        } else if (group.stream().anyMatch(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.CONNECTED)) {
            setState(group, FreightElectromagnetBlock.MagnetState.OFF);
        }
    }

    static boolean hasPhysicalConnection(FreightMagnetBlockEntity source) {
        return adjacentGroup(source).stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection);
    }

    static boolean searchExpired(FreightMagnetBlockEntity source) {
        return adjacentGroup(source).stream()
            .noneMatch(magnet -> magnet.hasTarget() || magnet.searchTicksRemaining() > 0);
    }

    static void setState(FreightMagnetBlockEntity source, FreightElectromagnetBlock.MagnetState state) {
        setState(adjacentGroup(source), state);
    }

    private static void setState(List<FreightMagnetBlockEntity> group, FreightElectromagnetBlock.MagnetState state) {
        for (FreightMagnetBlockEntity magnet : group) {
            magnet.setMagnetState(state);
            if (state != FreightElectromagnetBlock.MagnetState.SEARCHING) magnet.stopSearching();
        }
    }

    private static void clearDock(List<FreightMagnetBlockEntity> group) {
        for (FreightMagnetBlockEntity magnet : group) magnet.clearDock();
    }

    private static List<FreightMagnetBlockEntity> adjacentGroup(FreightMagnetBlockEntity source) {
        if (source.getLevel() == null || !source.isElectromagnet()) return List.of(source);
        List<FreightMagnetBlockEntity> result = new ArrayList<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        open.add(source.getBlockPos());
        visited.add(source.getBlockPos());
        while (!open.isEmpty()) {
            BlockPos pos = open.removeFirst();
            BlockEntity blockEntity = source.getLevel().getBlockEntity(pos);
            if (!(blockEntity instanceof FreightMagnetBlockEntity magnet) || !magnet.isElectromagnet()) continue;
            result.add(magnet);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.add(next)) open.addLast(next);
            }
        }
        return result;
    }
}
