package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

public final class ColdProofAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level,
                     CargoPhysicalState cargoBox,
                     CargoContainerInstance container,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState,
                     int elapsedTicks) {
        BlockPos pos = samplePosition(cargoBox, physicsState);
        boolean cold = isColdEnoughToSnow(level, pos);

        if (cold) {

            runtime.applyLoss(definition, elapsedTicks);
        }
    }

    private static BlockPos samplePosition(CargoPhysicalState cargoBox, CargoPhysicsAdapter.CargoPhysicsState state) {
        if (cargoBox == null) {
            return BlockPos.ZERO;
        }
        if (state != null) {
            return BlockPos.containing(state.posX(), state.posY(), state.posZ());
        }
        return cargoBox.center();
    }

    private static boolean isColdEnoughToSnow(ServerLevel level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        return biome.coldEnoughToSnow(pos);
    }
}
