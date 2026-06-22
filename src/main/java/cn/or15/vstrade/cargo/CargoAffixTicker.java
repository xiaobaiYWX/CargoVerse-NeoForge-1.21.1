package cn.or15.vstrade.cargo;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsSnapshotCache;

public final class CargoAffixTicker {
    public static final int TICK_INTERVAL = 20;

    private CargoAffixTicker() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null || server.getTickCount() % TICK_INTERVAL != 0) {
            return;
        }

        for (ServerLevel level : server.getAllLevels()) {
            tickLevel(level);
        }
    }

    private static void tickLevel(ServerLevel level) {
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        CargoBoxSavedData metadataData = CargoBoxSavedData.get(level);

        for (CargoRuntimeSavedData.Entry originalEntry : runtimeData.allEntries()) {
            if (!originalEntry.isActive()) {
                continue;
            }

            if (originalEntry.affixIdsRaw().isBlank()) {
                continue;
            }

            if (metadataData == null) {
                continue;
            }

            CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData.get(originalEntry.shipId());
            if (cargoBox == null) {
                continue;
            }

            CargoAffixRuntime runtime = new CargoAffixRuntime(originalEntry);
            CargoPhysicsAdapter.CargoPhysicsState physicsState = CargoPhysicsSnapshotCache
                .get(level, originalEntry.shipId(), cargoBox)
                .orElse(null);
            for (String affixId : CargoAffixHelper.parseAffixIds(originalEntry.affixIdsRaw())) {
                CargoAffixDefinition definition = CargoDefinitionReloadListener.INSTANCE.getInlineAffix(originalEntry.cargoDefinitionId(), affixId);
                if (definition == null) {
                    continue;
                }
                CargoAffixHandler handler = CargoAffixHandlers.get(definition.type());
                if (handler == null) {
                    continue;
                }
                handler.tick(level, cargoBox, runtime.entry(), definition, runtime.getAffixState(definition.id().toString()), runtime, physicsState);
                if (runtime.entry().isInvalid()) {
                    break;
                }
            }

            if (runtime.changed()) {
                runtimeData.putEntry(runtime.entry());
                if (metadataData != null) {
                    metadataData.updateRuntimeState(
                        runtime.entry().shipId(),
                        runtime.entry().affixIdsRaw(),
                        runtime.entry().status(),
                        runtime.entry().invalidReason()
                    );
                }
            }
        }
    }
}
