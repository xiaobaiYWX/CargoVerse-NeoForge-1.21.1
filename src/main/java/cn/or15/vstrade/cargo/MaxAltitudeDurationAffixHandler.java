package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

public final class MaxAltitudeDurationAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     ServerShip ship,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        double maxY = definition.paramAsDouble("max_y", 180.0D);
        int maxDurationTicks = Math.max(20, definition.paramAsInt("max_duration_ticks", 200));

        Vector3dc position = ship.getTransform().getPositionInWorld();
        double currentY = position == null ? 0.0D : position.y();
        affixState.putDouble("lastY", currentY);

        int overLimitTicks = affixState.contains("overLimitTicks") ? affixState.getInt("overLimitTicks") : 0;
        if (currentY > maxY) {
            overLimitTicks += CargoAffixTicker.TICK_INTERVAL;
        } else {
            overLimitTicks = 0;
        }
        affixState.putInt("overLimitTicks", overLimitTicks);
        runtime.setAffixState(definition.id().toString(), affixState);

        if (overLimitTicks >= maxDurationTicks) {
            runtime.setInvalid("altitude_violation");
        }
    }
}
