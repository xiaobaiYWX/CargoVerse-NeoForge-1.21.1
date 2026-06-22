package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public interface CargoAffixHandler {
    void tick(ServerLevel level,
              CargoBoxSavedData.CargoBoxEntry cargoBox,
              CargoRuntimeSavedData.Entry entry,
              CargoAffixDefinition definition,
              CompoundTag affixState,
              CargoAffixRuntime runtime,
              CargoPhysicsAdapter.CargoPhysicsState physicsState);
}
