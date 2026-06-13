package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

public final class ColdProofAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        CargoPhysicsAdapter.CargoPhysicsState physicsState = cargoBox == null ? null : CargoPhysicsAdapters.current().getState(level, cargoBox).orElse(null);
        BlockPos pos = samplePosition(cargoBox, physicsState);
        boolean cold = isColdEnoughToSnow(level, pos);

        affixState.putInt("lastX", pos.getX());
        affixState.putInt("lastY", pos.getY());
        affixState.putInt("lastZ", pos.getZ());
        affixState.putBoolean("cold", cold);

        if (cold) {
            double damagePerSecond = Math.max(0.0D, definition.paramAsDouble("damage_per_second", 1.0D));
            runtime.damageIntegrity(damagePerSecond, "cold_damage");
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

    private static boolean isColdEnoughToSnow(ServerLevel level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        return biome.coldEnoughToSnow(pos);
    }
}
