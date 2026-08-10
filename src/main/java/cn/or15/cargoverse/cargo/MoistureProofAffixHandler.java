package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;

public final class MoistureProofAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     CargoRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState,
                     int elapsedTicks) {
        BlockPos pos = samplePosition(cargoBox, physicsState);

        if (isInWater(level, pos)) {
            runtime.destroyIntegrity("water_damage");
            return;
        }

        if (isExposedToRain(level, cargoBox, physicsState)) {
            double damagePerSecond = Math.max(0.0D, definition.paramAsDouble("damage_per_second", 1.0D));
            runtime.damageIntegrity(damagePerSecond * elapsedTicks / 20.0D, "rain_damage");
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

    private static boolean isExposedToRain(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (cargoBox == null) {
            return false;
        }

        BlockPos center = samplePosition(cargoBox, state);
        if (level.isRainingAt(center)) {
            return true;
        }

        int exposed = 0;
        for (BlockPos corner : boundingBoxCorners(cargoBox, state)) {
            if (level.isRainingAt(corner)) {
                exposed++;
                if (exposed >= 2) {
                    return true;
                }
            }
        }
        return false;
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
