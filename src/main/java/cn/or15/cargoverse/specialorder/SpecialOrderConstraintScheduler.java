package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.cargo.CargoAffixCategory;
import cn.or15.cargoverse.cargo.CargoAffixDefinition;
import cn.or15.cargoverse.cargo.CargoAffixScheduler;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** Runs physical and environmental task restrictions on accepted SP cargo. */
public final class SpecialOrderConstraintScheduler {
    private static final int ENVIRONMENT_INTERVAL_TICKS = 100;
    private static final int PHYSICS_INTERVAL_TICKS = 20;

    private SpecialOrderConstraintScheduler() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) return;
        int serverTick = server.getTickCount();
        boolean runPhysics = serverTick % PHYSICS_INTERVAL_TICKS == 0;
        boolean runEnvironment = serverTick % ENVIRONMENT_INTERVAL_TICKS == 0;
        if (!runPhysics && !runEnvironment) return;

        for (SpecialOrderSavedData.Assignment assignment
            : SpecialOrderSavedData.get(server.overworld()).active()) {
            ServerLevel level = level(server, assignment.dimensionId());
            if (level == null) continue;
            List<CargoAffixDefinition> definitions = assignment.constraints()
                .stream().map(SpecialOrderConstraintSpec::runtimeDefinition)
                .filter(java.util.Objects::nonNull).toList();
            if (definitions.isEmpty()) continue;
            if (runPhysics) {
                CargoAffixScheduler.runExternalAffixes(level,
                    assignment.containerId(), definitions,
                    CargoAffixCategory.PHYSICS, PHYSICS_INTERVAL_TICKS);
            }
            if (runEnvironment) {
                CargoAffixScheduler.runExternalAffixes(level,
                    assignment.containerId(), definitions,
                    CargoAffixCategory.ENVIRONMENT,
                    ENVIRONMENT_INTERVAL_TICKS);
            }
        }
    }

    private static ServerLevel level(MinecraftServer server,
                                     String dimensionId) {
        ResourceLocation id = ResourceLocation.tryParse(dimensionId);
        return id == null ? null : server.getLevel(ResourceKey.create(
            Registries.DIMENSION, id));
    }
}
