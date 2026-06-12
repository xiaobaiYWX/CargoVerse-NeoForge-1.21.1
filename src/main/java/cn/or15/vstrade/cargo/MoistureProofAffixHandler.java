package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;

public final class MoistureProofAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        CargoPhysicsAdapter.CargoPhysicsState physicsState = cargoBox == null ? null : CargoPhysicsAdapters.current().getState(level, cargoBox).orElse(null);
        BlockPos pos = samplePosition(cargoBox, physicsState);
        affixState.putInt("lastX", pos.getX());
        affixState.putInt("lastY", pos.getY());
        affixState.putInt("lastZ", pos.getZ());

        if (isInWater(level, pos)) {
            affixState.putBoolean("inWater", true);
            runtime.setAffixState(definition.id().toString(), affixState);
            runtime.destroyIntegrity("water_damage");
            return;
        }

        RainExposure exposure = rainExposure(level, cargoBox, physicsState);
        int exposedPoints = exposure.exposedPoints();
        boolean exposedToRain = exposure.exposedToRain();
        affixState.putBoolean("centerRaining", exposure.centerRaining());
        affixState.putInt("rainExposurePoints", exposedPoints);
        affixState.putBoolean("raining", exposedToRain);
        if (exposedToRain) {
            double damagePerSecond = Math.max(0.0D, definition.paramAsDouble("damage_per_second", 1.0D));
            runtime.damageIntegrity(damagePerSecond, "rain_damage");
        }
        affixState.putDouble("integrity", runtime.entry().integrity());
        affixState.putDouble("maxIntegrity", runtime.entry().maxIntegrity());
        affixState.putDouble("damagePercent", 1.0D - runtime.entry().integrityRatio());
        runtime.setAffixState(definition.id().toString(), affixState);
    }

    private static BlockPos samplePosition(CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (cargoBox == null) {
            return BlockPos.ZERO;
        }
        if (state != null) {
            return BlockPos.containing(state.posX(), state.posY(), state.posZ());
        }
        return cargoBox.center();
    }

    private static RainExposure rainExposure(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (cargoBox == null) {
            return new RainExposure(false, 0, false);
        }

        BlockPos center = samplePosition(cargoBox, state);
        boolean centerRaining = level.isRainingAt(center);
        if (centerRaining) {
            return new RainExposure(true, 0, true);
        }

        int exposed = 0;
        for (BlockPos corner : boundingBoxCorners(cargoBox, state)) {
            if (level.isRainingAt(corner)) {
                exposed++;
                if (exposed >= 2) {
                    return new RainExposure(false, exposed, true);
                }
            }
        }
        return new RainExposure(false, exposed, false);
    }

    private static BlockPos[] boundingBoxCorners(CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        int sizeX = Math.max(1, cargoBox.sizeX());
        int sizeY = Math.max(1, cargoBox.sizeY());
        int sizeZ = Math.max(1, cargoBox.sizeZ());

        if (state != null) {
            double halfX = Math.max(0.0D, (sizeX - 1) / 2.0D);
            double halfY = Math.max(0.0D, (sizeY - 1) / 2.0D);
            double halfZ = Math.max(0.0D, (sizeZ - 1) / 2.0D);
            return new BlockPos[] {
                BlockPos.containing(state.posX() - halfX, state.posY() - halfY, state.posZ() - halfZ),
                BlockPos.containing(state.posX() + halfX, state.posY() - halfY, state.posZ() - halfZ),
                BlockPos.containing(state.posX() - halfX, state.posY() - halfY, state.posZ() + halfZ),
                BlockPos.containing(state.posX() + halfX, state.posY() - halfY, state.posZ() + halfZ),
                BlockPos.containing(state.posX() - halfX, state.posY() + halfY, state.posZ() - halfZ),
                BlockPos.containing(state.posX() + halfX, state.posY() + halfY, state.posZ() - halfZ),
                BlockPos.containing(state.posX() - halfX, state.posY() + halfY, state.posZ() + halfZ),
                BlockPos.containing(state.posX() + halfX, state.posY() + halfY, state.posZ() + halfZ)
            };
        }

        BlockPos origin = cargoBox.origin() == null ? cargoBox.center() : cargoBox.origin();
        int minX = origin.getX();
        int maxX = origin.getX() + sizeX - 1;
        int minY = origin.getY();
        int maxY = origin.getY() + sizeY - 1;
        int minZ = origin.getZ();
        int maxZ = origin.getZ() + sizeZ - 1;
        return new BlockPos[] {
            new BlockPos(minX, minY, minZ),
            new BlockPos(maxX, minY, minZ),
            new BlockPos(minX, minY, maxZ),
            new BlockPos(maxX, minY, maxZ),
            new BlockPos(minX, maxY, minZ),
            new BlockPos(maxX, maxY, minZ),
            new BlockPos(minX, maxY, maxZ),
            new BlockPos(maxX, maxY, maxZ)
        };
    }

    private record RainExposure(boolean centerRaining, int exposedPoints, boolean exposedToRain) {
    }

    private static boolean isInWater(ServerLevel level, BlockPos center) {
        return level.getFluidState(center).is(FluidTags.WATER)
            || level.getFluidState(center.below()).is(FluidTags.WATER)
            || level.getFluidState(center.above()).is(FluidTags.WATER)
            || level.getFluidState(center.north()).is(FluidTags.WATER)
            || level.getFluidState(center.south()).is(FluidTags.WATER)
            || level.getFluidState(center.east()).is(FluidTags.WATER)
            || level.getFluidState(center.west()).is(FluidTags.WATER);
    }
}
