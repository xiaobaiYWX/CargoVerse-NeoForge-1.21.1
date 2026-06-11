package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

public final class MaxSpeedAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level, ServerShip ship, ShipTaskRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime) {
        double maxSpeed = Math.max(0.01D, definition.paramAsDouble("max_speed", 1.0D));
        int graceTicks = Math.max(20, definition.paramAsInt("grace_ticks", 40));

        Vector3dc velocity = ship.getVelocity();
        double speed = velocity == null ? 0.0D : velocity.length();
        affixState.putDouble("lastSpeed", speed);

        double maxObserved = Math.max(speed, affixState.contains("maxObservedSpeed") ? affixState.getDouble("maxObservedSpeed") : 0.0D);
        affixState.putDouble("maxObservedSpeed", maxObserved);

        int violationTicks = affixState.contains("violationTicks") ? affixState.getInt("violationTicks") : 0;
        if (speed > maxSpeed) {
            violationTicks += 20;
        } else {
            violationTicks = 0;
        }
        affixState.putInt("violationTicks", violationTicks);
        runtime.setAffixState(definition.id().toString(), affixState);

        if (violationTicks >= graceTicks) {
            runtime.setInvalid("overspeed");
        }
    }
}
