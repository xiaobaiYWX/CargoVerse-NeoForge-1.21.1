package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class FragileAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        CargoPhysicsAdapter.CargoPhysicsState physicsState = cargoBox == null ? null : CargoPhysicsAdapters.current().getState(level, cargoBox).orElse(null);
        if (physicsState == null) {
            affixState.putBoolean("awaitingPhysicsAdapter", true);
            runtime.setAffixState(definition.id().toString(), affixState);
            return;
        }

        double velX = physicsState.velX();
        double velY = physicsState.velY();
        double velZ = physicsState.velZ();
        double speed = length(velX, velY, velZ);
        double threshold = Math.max(0.0D, definition.paramAsDouble("speed_delta_threshold", definition.paramAsDouble("delta_threshold", 3.0D)));
        double damageAmount = Math.max(0.0D, definition.paramAsDouble("damage_amount", 5.0D));

        boolean initialized = affixState.getBoolean("initialized");
        double deltaSpeed = 0.0D;
        boolean shocked = false;
        if (initialized) {
            double lastVelX = affixState.getDouble("lastVelX");
            double lastVelY = affixState.getDouble("lastVelY");
            double lastVelZ = affixState.getDouble("lastVelZ");
            deltaSpeed = length(velX - lastVelX, velY - lastVelY, velZ - lastVelZ);
            shocked = deltaSpeed >= threshold;
            if (shocked) {
                runtime.damageIntegrity(damageAmount, "impact_damage");
            }
        }

        affixState.putBoolean("initialized", true);
        affixState.putBoolean("awaitingPhysicsAdapter", false);
        affixState.putDouble("lastVelX", velX);
        affixState.putDouble("lastVelY", velY);
        affixState.putDouble("lastVelZ", velZ);
        affixState.putDouble("lastSpeed", speed);
        affixState.putDouble("deltaSpeed", deltaSpeed);
        affixState.putDouble("speedDeltaThreshold", threshold);
        affixState.putBoolean("shocked", shocked);
        affixState.putDouble("integrity", runtime.entry().integrity());
        affixState.putDouble("maxIntegrity", runtime.entry().maxIntegrity());
        affixState.putDouble("damagePercent", 1.0D - runtime.entry().integrityRatio());
        runtime.setAffixState(definition.id().toString(), affixState);
    }

    private static double length(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }
}
