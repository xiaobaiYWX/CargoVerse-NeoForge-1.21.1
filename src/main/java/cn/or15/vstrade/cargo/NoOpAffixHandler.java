package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.valkyrienskies.core.api.ships.ServerShip;

/**
 * Marker/display-only affix handler.
 * Keeps the affix explicit in the registry without adding runtime behavior.
 */
public final class NoOpAffixHandler implements CargoAffixHandler {
    @Override
    public void tick(ServerLevel level,
                     ServerShip ship,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        if (affixState.contains("displayOnly") && affixState.getBoolean("displayOnly")) {
            return;
        }
        affixState.putBoolean("displayOnly", true);
        runtime.setAffixState(definition.id().toString(), affixState);
    }
}
