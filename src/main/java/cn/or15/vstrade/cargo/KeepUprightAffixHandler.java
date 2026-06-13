package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class KeepUprightAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        CargoPhysicsAdapter.CargoPhysicsState physicsState = cargoBox == null ? null : CargoPhysicsAdapters.current().getState(level, cargoBox).orElse(null);
        double upDot = physicsState == null ? 1.0D : upDot(physicsState);
        double minUpDot = Math.max(-1.0D, Math.min(1.0D, definition.paramAsDouble("min_up_dot", 0.5D)));
        boolean tipped = upDot < minUpDot;

        affixState.putDouble("upDot", upDot);
        affixState.putDouble("minUpDot", minUpDot);
        affixState.putBoolean("tipped", tipped);

        if (tipped) {
            double damagePerSecond = Math.max(0.0D, definition.paramAsDouble("damage_per_second", 1.0D));
            runtime.damageIntegrity(damagePerSecond, "tipped_damage");
        }

        affixState.putDouble("integrity", runtime.entry().integrity());
        affixState.putDouble("maxIntegrity", runtime.entry().maxIntegrity());
        affixState.putDouble("damagePercent", 1.0D - runtime.entry().integrityRatio());
        runtime.setAffixState(definition.id().toString(), affixState);
    }

    private static double upDot(CargoPhysicsAdapter.CargoPhysicsState state) {
        double x = state.rotX();
        double y = state.rotY();
        double z = state.rotZ();
        double w = state.rotW();
        double length = Math.sqrt(x * x + y * y + z * z + w * w);
        if (length <= 1.0E-6D) {
            return 1.0D;
        }
        x /= length;
        z /= length;
        return Math.max(-1.0D, Math.min(1.0D, 1.0D - 2.0D * (x * x + z * z)));
    }
}
