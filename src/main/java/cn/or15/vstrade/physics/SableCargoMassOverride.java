package cn.or15.vstrade.physics;

import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SableCargoMassOverride {
    public static final String TARGET_MASS_TAG = "VsTradeTargetMass";
    private static final double EPSILON = 1.0E-6D;
    private static final Vec3 UNIT_BLOCK_INERTIA = new Vec3(1.0D / 6.0D, 1.0D / 6.0D, 1.0D / 6.0D);

    private SableCargoMassOverride() {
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

    public static void configure(Object candidate, double targetMass) {
        if (!(candidate instanceof ServerSubLevel subLevel) || !Double.isFinite(targetMass) || targetMass <= 0.0D) {
            return;
        }
        CompoundTag tag = subLevel.getUserDataTag();
        tag = tag == null ? new CompoundTag() : tag.copy();
        tag.putDouble(TARGET_MASS_TAG, targetMass);
        subLevel.setUserDataTag(tag);
        applyConfiguredMass(subLevel);
    }

    private static void applyConfiguredMass(ServerSubLevel subLevel) {
        CompoundTag tag = subLevel.getUserDataTag();
        double targetMass = tag == null ? 0.0D : tag.getDouble(TARGET_MASS_TAG);
        MassTracker tracker = subLevel.getSelfMassTracker();
        if (tracker == null) {
            return;
        }
        double additionalMass = targetMass - tracker.getMass();
        if (additionalMass <= EPSILON) {
            return;
        }

        BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        int[] xs = {bounds.minX(), bounds.maxX()};
        int[] ys = {bounds.minY(), bounds.maxY()};
        int[] zs = {bounds.minZ(), bounds.maxZ()};
        double cornerMass = additionalMass / 8.0D;
        ServerLevel level = subLevel.getLevel();
        for (int x : xs) {
            for (int y : ys) {
                for (int z : zs) {
                    tracker.addBlockMass(
                        level,
                        Blocks.STONE.defaultBlockState(),
                        new BlockPos(x, y, z),
                        cornerMass,
                        UNIT_BLOCK_INERTIA
                    );
                }
            }
        }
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
