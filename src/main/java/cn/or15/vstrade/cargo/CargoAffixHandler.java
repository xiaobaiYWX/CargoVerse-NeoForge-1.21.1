package cn.or15.vstrade.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public interface CargoAffixHandler {
    void tick(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, ShipTaskRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime);
}
