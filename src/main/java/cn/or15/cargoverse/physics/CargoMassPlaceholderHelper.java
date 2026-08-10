package cn.or15.cargoverse.physics;

import cn.or15.cargoverse.blockentity.CargoMassPlaceholderBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

public final class CargoMassPlaceholderHelper {
    private CargoMassPlaceholderHelper() {
    }

    public static MassAssignment assign(ServerLevel level,
                                        List<BlockPos> blockPositions,
                                        double targetMass) {
        if (level == null || blockPositions == null || blockPositions.isEmpty()) {
            return new MassAssignment(0.0D, 0.0D, 0);
        }

        List<CargoMassPlaceholderBlockEntity> placeholders = new ArrayList<>();
        for (BlockPos pos : blockPositions) {
            if (!level.getBlockState(pos).is(ModBlocks.CARGO_MASS_PLACEHOLDER.get())) {
                continue;
            }
            if (level.getBlockEntity(pos) instanceof CargoMassPlaceholderBlockEntity placeholder) {
                placeholder.setAssignedMass(0.0D);
                placeholders.add(placeholder);
            }
        }

        double structuralMass = measure(level, blockPositions);
        if (placeholders.isEmpty() || !Double.isFinite(targetMass) || targetMass <= structuralMass) {
            return new MassAssignment(structuralMass, structuralMass, placeholders.size());
        }

        double assignedPerBlock = Math.ceil((targetMass - structuralMass) / placeholders.size());
        for (CargoMassPlaceholderBlockEntity placeholder : placeholders) {
            placeholder.setAssignedMass(assignedPerBlock);
        }
        double effectiveMass = structuralMass + assignedPerBlock * placeholders.size();
        return new MassAssignment(structuralMass, effectiveMass, placeholders.size());
    }

    public static double measure(ServerLevel level, List<BlockPos> blockPositions) {
        if (level == null || blockPositions == null || blockPositions.isEmpty()) {
            return 0.0D;
        }
        Bounds bounds = Bounds.from(blockPositions);
        return MassTracker.build(level, new BoundingBox3i(
            bounds.minX, bounds.minY, bounds.minZ,
            bounds.maxX, bounds.maxY, bounds.maxZ
        )).getMass();
    }

    public record MassAssignment(double structuralMass, double effectiveMass, int placeholderCount) {
    }

    private record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        private static Bounds from(List<BlockPos> positions) {
            BlockPos first = positions.getFirst();
            int minX = first.getX();
            int minY = first.getY();
            int minZ = first.getZ();
            int maxX = minX;
            int maxY = minY;
            int maxZ = minZ;
            for (BlockPos pos : positions) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }
            return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}
