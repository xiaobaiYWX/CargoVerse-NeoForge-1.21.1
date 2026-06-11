package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class MaxSpeedAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, ShipTaskRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime) {
        affixState.putBoolean("awaitingPhysicsAdapter", true);
        affixState.putDouble("lastSpeed", 0.0D);
        runtime.setAffixState(definition.id().toString(), affixState);
    }
}
