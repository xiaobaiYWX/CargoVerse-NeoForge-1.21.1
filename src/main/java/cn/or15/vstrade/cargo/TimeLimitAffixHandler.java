package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.valkyrienskies.core.api.ships.ServerShip;

public final class TimeLimitAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level, ServerShip ship, ShipTaskRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime) {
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
