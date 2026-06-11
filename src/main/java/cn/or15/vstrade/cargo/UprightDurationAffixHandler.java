package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;

public final class UprightDurationAffixHandler implements CargoAffixHandler {
    private static final Vector3d LOCAL_UP = new Vector3d(0.0D, 1.0D, 0.0D);
    private static final Vector3d WORLD_UP = new Vector3d(0.0D, 1.0D, 0.0D);

    @Override
    public void tick(ServerLevel level,
                     ServerShip ship,
                     ShipTaskRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition,
                     CompoundTag affixState,
                     CargoAffixRuntime runtime) {
        double minUpDot = Math.max(-1.0D, Math.min(1.0D, definition.paramAsDouble("min_up_dot", 0.35D)));
        int maxDurationTicks = Math.max(20, definition.paramAsInt("max_duration_ticks", 100));

        Quaterniondc rotation = ship.getTransform() == null ? null : ship.getTransform().getRotation();
        Vector3d worldUp = rotation == null ? new Vector3d(WORLD_UP) : rotation.transform(new Vector3d(LOCAL_UP));
        double upDot = worldUp.dot(WORLD_UP);
        affixState.putDouble("lastUpDot", upDot);

        int violationTicks = affixState.contains("violationTicks") ? affixState.getInt("violationTicks") : 0;
        if (upDot < minUpDot) {
            violationTicks += CargoAffixTicker.TICK_INTERVAL;
        } else {
            violationTicks = 0;
        }
        affixState.putInt("violationTicks", violationTicks);
        runtime.setAffixState(definition.id().toString(), affixState);

        if (violationTicks >= maxDurationTicks) {
            runtime.setInvalid("upside_down");
        }
    }
}
