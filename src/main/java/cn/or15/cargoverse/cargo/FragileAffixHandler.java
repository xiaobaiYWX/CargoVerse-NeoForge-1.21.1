package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class FragileAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.PHYSICS;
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
        if (physicsState == null) {
            return;
        }

        double velX = physicsState.velX();
        double velY = physicsState.velY();
        double velZ = physicsState.velZ();
        double threshold = Math.max(0.0D, definition.paramAsDouble("speed_delta_threshold", definition.paramAsDouble("delta_threshold", 3.0D)));
        double damageAmount = Math.max(0.0D, definition.paramAsDouble("damage_amount", 5.0D));

        long lastSampleGameTime = affixState.getLong("lastSampleGameTime");
        boolean initialized = affixState.getBoolean("initialized")
            && lastSampleGameTime > 0L
            && level.getGameTime() - lastSampleGameTime <= Math.max(1, elapsedTicks) * 2L;
        if (initialized) {
            double lastVelX = affixState.getDouble("lastVelX");
            double lastVelY = affixState.getDouble("lastVelY");
            double lastVelZ = affixState.getDouble("lastVelZ");
            double deltaSpeed = length(velX - lastVelX, velY - lastVelY, velZ - lastVelZ);
            if (deltaSpeed >= threshold) {
                runtime.damageIntegrity(damageAmount, "impact_damage");
            }
        }

        affixState.putBoolean("initialized", true);
        affixState.putDouble("lastVelX", velX);
        affixState.putDouble("lastVelY", velY);
        affixState.putDouble("lastVelZ", velZ);
        affixState.putLong("lastSampleGameTime", level.getGameTime());
        runtime.setAffixState(definition.id().toString(), affixState);
    }

    private static double length(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }
}
