package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class UprightDurationAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     CargoBoxSavedData.CargoBoxEntry cargoBox,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        affixState.putBoolean("awaitingPhysicsAdapter", true);
        affixState.putDouble("lastUpDot", 1.0D);
        runtime.setAffixState(definition.id().toString(), affixState);
    }
}
