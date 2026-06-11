package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.valkyrienskies.core.api.ships.ServerShip;

public interface CargoAffixHandler {
    void tick(ServerLevel level, ServerShip ship, ShipTaskRuntimeSavedData.Entry entry, CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime);
}
