package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class ColdChainAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level, CargoPhysicalState cargoBox, CargoContainerInstance container,
                     CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState, int elapsedTicks) {
        BlockPos pos = CargoAffixPosition.sample(cargoBox, physicsState);
        if (!level.getBiome(pos).value().coldEnoughToSnow(pos)) {

            runtime.applyLoss(definition, elapsedTicks);
        }
    }
}
