package cn.or15.vstrade.cargo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Map;

public final class CargoProtectionHandler {
    private static final String PHYSICS_ADAPTERS_CLASS = "cn.or15.vstrade.physics.CargoPhysicsAdapters";
    private static final String PHYSICS_ADAPTER_CLASS = "cn.or15.vstrade.physics.CargoPhysicsAdapter";

    private CargoProtectionHandler() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (isCargoBlock(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (isCargoBlock(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    public static boolean isCargoBlock(ServerLevel level, BlockPos pos) {
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        if (metadata == null || pos == null) {
            return false;
        }
        return findCargoBoxAt(level, metadata, pos) != null;
    }

    @SuppressWarnings("unchecked")
    private static Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> findCargoBoxAt(ServerLevel level, CargoBoxSavedData metadata, BlockPos pos) {
        try {
            ClassLoader loader = CargoProtectionHandler.class.getClassLoader();
            Class<?> adaptersClass = Class.forName(PHYSICS_ADAPTERS_CLASS, false, loader);
            Class<?> adapterClass = Class.forName(PHYSICS_ADAPTER_CLASS, false, loader);
            Object adapter = adaptersClass.getMethod("current").invoke(null);
            Object result = adapterClass
                .getMethod("findCargoBoxAt", ServerLevel.class, CargoBoxSavedData.class, BlockPos.class)
                .invoke(adapter, level, metadata, pos);
            if (result instanceof Map.Entry<?, ?> entry) {
                return (Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry>) entry;
            }
        } catch (LinkageError | ReflectiveOperationException ignored) {
            // Keep block-place/break protection from crashing server ticks if the physics bridge is temporarily unavailable.
        }
        return metadata.entryContaining(pos);
    }
}
