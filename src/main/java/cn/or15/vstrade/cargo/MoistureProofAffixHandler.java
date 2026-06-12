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
            runtime.setInvalid("water_damage");
            return;
        }

        int maxRainTicks = Math.max(20, definition.paramAsInt("rain_ticks", 2400));
        int rainTicks = affixState.contains("rainTicks") ? affixState.getInt("rainTicks") : 0;
        int exposedPoints = countRainExposedTopCorners(level, cargoBox, physicsState);
        boolean exposedToRain = exposedPoints >= 2;
        affixState.putInt("rainExposurePoints", exposedPoints);
        affixState.putBoolean("raining", exposedToRain);
        if (exposedToRain) {
            rainTicks += CargoAffixTicker.TICK_INTERVAL;
        } else {
            rainTicks = 0;
        }
        affixState.putInt("rainTicks", rainTicks);
        runtime.setAffixState(definition.id().toString(), affixState);

        if (rainTicks >= maxRainTicks) {
            runtime.setInvalid("rain_damage");
        }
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

    private static int countRainExposedTopCorners(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (cargoBox == null) {
            return 0;
        }

        int exposed = 0;
        for (BlockPos corner : topCorners(cargoBox, state)) {
            if (level.isRainingAt(corner)) {
                exposed++;
            }
        }
        return exposed;
    }

    private static BlockPos[] topCorners(CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        int sizeX = Math.max(1, cargoBox.sizeX());
        int sizeY = Math.max(1, cargoBox.sizeY());
        int sizeZ = Math.max(1, cargoBox.sizeZ());

        if (state != null) {
            double halfX = Math.max(0.0D, (sizeX - 1) / 2.0D);
            double halfZ = Math.max(0.0D, (sizeZ - 1) / 2.0D);
            int y = (int) Math.ceil(state.posY() + sizeY / 2.0D);
            return new BlockPos[] {
                BlockPos.containing(state.posX() - halfX, y, state.posZ() - halfZ),
                BlockPos.containing(state.posX() + halfX, y, state.posZ() - halfZ),
                BlockPos.containing(state.posX() - halfX, y, state.posZ() + halfZ),
                BlockPos.containing(state.posX() + halfX, y, state.posZ() + halfZ)
            };
        }

        BlockPos origin = cargoBox.origin() == null ? cargoBox.center() : cargoBox.origin();
        int minX = origin.getX();
        int maxX = origin.getX() + sizeX - 1;
        int y = origin.getY() + sizeY;
        int minZ = origin.getZ();
        int maxZ = origin.getZ() + sizeZ - 1;
        return new BlockPos[] {
            new BlockPos(minX, y, minZ),
            new BlockPos(maxX, y, minZ),
            new BlockPos(minX, y, maxZ),
            new BlockPos(maxX, y, maxZ)
        };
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
