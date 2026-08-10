package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public interface CargoAffixHandler {
    CargoAffixCategory category();

    void tick(ServerLevel level,
              CargoBoxSavedData.CargoBoxEntry cargoBox,
              CargoRuntimeSavedData.Entry entry,
              CargoAffixDefinition definition,
              CompoundTag affixState,
              CargoAffixRuntime runtime,
              CargoPhysicsAdapter.CargoPhysicsState physicsState,
              int elapsedTicks);
}
