package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class MaxAltitudeDurationAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        double maxY = definition.paramAsDouble("max_y", 180.0D);
        int maxDurationTicks = Math.max(20, definition.paramAsInt("max_duration_ticks", 200));

        double currentY = cargoBox == null ? 0.0D : cargoBox.center().getY() + 0.5D;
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
