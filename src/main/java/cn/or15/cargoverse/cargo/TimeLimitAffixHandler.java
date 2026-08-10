package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import cn.or15.cargoverse.physics.CargoPhysicsAdapter;

public final class TimeLimitAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.DURATION;
    }

    @Override
    public void tick(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime, CargoPhysicsAdapter.CargoPhysicsState physicsState, int elapsedTicks) {
        long deadline = affixState.contains("deadlineGameTime") ? affixState.getLong("deadlineGameTime") : 0L;
        if (deadline <= 0L) {
            int limitTicks = Math.max(20, definition.paramAsInt("time_limit_ticks", 24000));
            deadline = entry.spawnGameTime() + limitTicks;
            affixState.putLong("deadlineGameTime", deadline);
            runtime.setAffixState(definition.id().toString(), affixState);
        }

        if (level.getGameTime() > deadline) {
            runtime.setInvalid("timeout");
        }
    }
}
