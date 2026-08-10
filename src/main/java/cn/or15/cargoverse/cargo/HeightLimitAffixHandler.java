package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class HeightLimitAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState, int elapsedTicks) {
        BlockPos pos = CargoAffixPosition.sample(cargoBox, physicsState);
        if (pos.getY() > definition.paramAsDouble("height_threshold", 256.0D)) {
            double damage = Math.max(0.0D, definition.paramAsDouble("damage_per_second", 1.0D));
            runtime.damageIntegrity(damage * elapsedTicks / 20.0D, "height_limit_damage");
        }
    }
}
